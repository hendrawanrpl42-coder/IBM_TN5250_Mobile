package com.example.tn5250

import android.annotation.SuppressLint
import com.example.data.ConnectionProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val host: String, val port: Int, val ssl: Boolean) : ConnectionState
    data class Negotiating(val host: String) : ConnectionState
    data object Connected : ConnectionState
    data class Error(val message: String, val isSslError: Boolean = false) : ConnectionState
}

/**
 * Real TN5250 / Telnet 5250 TCP & TLS socket client (RFC 1205 / RFC 2877).
 * Connects directly to IBM i (AS/400) hosts such as pub400.com or internal enterprise servers.
 */
class Tn5250Client(private val profile: ConnectionProfile) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var readerJob: Job? = null
    private var keepAliveJob: Job? = null
    private var waitWatchdogJob: Job? = null
    private var socket: Socket? = null
    private var output: OutputStream? = null
    private val sendLock = Any()

    private val codec = EbcdicCodec(profile.codePage)
    private val buffer = Tn5250ScreenBuffer(
        initialRows = 24,
        initialCols = 80
    )
    private val parser = Tn5250DataStreamParser(
        buffer = buffer,
        codec = codec,
        terminalType = profile.terminalType,
        onSendRawRecord = { opcode, payload ->
            sendGdsRecord(flags = 0x00, opcode = opcode, payload = payload)
        },
        onLog = { msg -> appendLog(msg) }
    )

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _screen = MutableStateFlow(buffer.snapshot())
    val screen: StateFlow<ScreenSnapshot> = _screen.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    @Volatile
    private var activeFieldId: Int? = null
    private var receivedAnyScreen = false

    fun connect() {
        disconnect(resetState = false)
        receivedAnyScreen = false
        _logs.value = emptyList()
        _connectionState.value = ConnectionState.Connecting(profile.host, profile.port, profile.ssl)
        appendLog("Opening ${if (profile.ssl) "TLS/SSL" else "TCP"} socket to ${profile.host}:${profile.port}...")

        readerJob = scope.launch {
            try {
                val createdSocket = createSocket(profile)
                socket = createdSocket
                output = java.io.BufferedOutputStream(createdSocket.getOutputStream(), 4096)
                val input = createdSocket.getInputStream()

                appendLog("TCP connected. Starting TN5250 Telnet negotiation (${profile.terminalType})...")
                _connectionState.value = ConnectionState.Negotiating(profile.host)

                startKeepAlive()
                readLoop(input)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val isSsl = e is javax.net.ssl.SSLException ||
                    (e.message?.contains("ssl", ignoreCase = true) == true) ||
                    (e.message?.contains("certificate", ignoreCase = true) == true) ||
                    (e.message?.contains("trust anchor", ignoreCase = true) == true)
                val friendly = buildErrorMessage(e, isSsl)
                appendLog("ERROR: $friendly")
                _connectionState.value = ConnectionState.Error(friendly, isSslError = isSsl)
            } finally {
                stopTimers()
                closeSocketQuietly()
            }
        }
    }

    private fun startKeepAlive() {
        keepAliveJob?.cancel()
        keepAliveJob = scope.launch {
            while (isActive) {
                kotlinx.coroutines.delay(KEEP_ALIVE_INTERVAL_MS)
                try {
                    if (_connectionState.value is ConnectionState.Connected ||
                        _connectionState.value is ConnectionState.Negotiating
                    ) {
                        // RFC 854 Telnet NOP keeps NAT/firewall mappings alive without affecting 5250 screen
                        writeRawBytes(byteArrayOf(IAC.toByte(), NOP.toByte()))
                    }
                } catch (_: Exception) {
                    // Reader loop will report any real disconnect cleanly
                    break
                }
            }
        }
    }

    private fun armWaitWatchdog() {
        waitWatchdogJob?.cancel()
        waitWatchdogJob = scope.launch {
            kotlinx.coroutines.delay(WAIT_WATCHDOG_MS)
            if (buffer.isInputInhibited && _connectionState.value is ConnectionState.Connected) {
                // Auto-unlock local input so slow responses never leave the keyboard permanently frozen
                buffer.isInputInhibited = false
                if (buffer.messageLine.isBlank()) {
                    buffer.messageLine = "Host lambat merespons — ketuk Reset atau kirim ulang jika perlu."
                    buffer.isError = false
                }
                _screen.value = buffer.snapshot(activeFieldId)
                appendLog("Watchdog: unlocked X WAIT after ${WAIT_WATCHDOG_MS / 1000}s.")
            }
        }
    }

    private fun stopTimers() {
        keepAliveJob?.cancel()
        keepAliveJob = null
        waitWatchdogJob?.cancel()
        waitWatchdogJob = null
    }

    private fun createSocket(p: ConnectionProfile): Socket {
        val rawSocket = Socket()
        rawSocket.tcpNoDelay = true
        rawSocket.keepAlive = true
        rawSocket.connect(InetSocketAddress(p.host.trim(), p.port), CONNECT_TIMEOUT_MS)
        if (!p.ssl) {
            rawSocket.soTimeout = 0
            return rawSocket
        }

        val factory: SSLSocketFactory = if (p.trustAllCerts) {
            appendLog("TLS: Trust self-signed certificates enabled.")
            buildTrustAllSslFactory()
        } else {
            SSLSocketFactory.getDefault() as SSLSocketFactory
        }
        val sslSocket = factory.createSocket(rawSocket, p.host.trim(), p.port, true) as SSLSocket
        sslSocket.tcpNoDelay = true
        sslSocket.keepAlive = true
        sslSocket.soTimeout = HANDSHAKE_TIMEOUT_MS
        sslSocket.startHandshake()
        sslSocket.soTimeout = 0
        appendLog("TLS handshake succeeded (${sslSocket.session.protocol} / ${sslSocket.session.cipherSuite}).")
        return sslSocket
    }

    @SuppressLint("TrustAllX509TrustManager", "CustomX509TrustManager")
    private fun buildTrustAllSslFactory(): SSLSocketFactory {
        val trustManagers = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(null, trustManagers, SecureRandom())
        return ctx.socketFactory
    }

    private fun readLoop(input: InputStream) {
        val readBuf = ByteArray(8192)
        val recordBuf = ByteArrayOutputStream(4096)

        var state = ReadState.DATA
        var pendingCmd = 0
        val subnegBuf = ByteArrayOutputStream(256)

        while (scope.isActive) {
            val n = input.read(readBuf)
            if (n < 0) {
                appendLog("Connection closed by remote host.")
                if (_connectionState.value !is ConnectionState.Error) {
                    _connectionState.value = ConnectionState.Disconnected
                }
                break
            }
            for (idx in 0 until n) {
                val b = readBuf[idx].toInt() and 0xFF
                when (state) {
                    ReadState.DATA -> {
                        if (b == IAC) {
                            state = ReadState.IAC
                        } else {
                            recordBuf.write(b)
                        }
                    }
                    ReadState.IAC -> {
                        when (b) {
                            IAC -> { // Escaped 0xFF data byte
                                recordBuf.write(0xFF)
                                state = ReadState.DATA
                            }
                            EOR -> { // End of 5250 GDS record
                                val rec = recordBuf.toByteArray()
                                recordBuf.reset()
                                state = ReadState.DATA
                                if (rec.isNotEmpty()) {
                                    handle5250Record(rec)
                                }
                            }
                            DO, DONT, WILL, WONT -> {
                                pendingCmd = b
                                state = ReadState.OPTION
                            }
                            SB -> {
                                subnegBuf.reset()
                                state = ReadState.SUBNEG
                            }
                            NOP, DM, BRK, GA -> {
                                state = ReadState.DATA
                            }
                            else -> {
                                state = ReadState.DATA
                            }
                        }
                    }
                    ReadState.OPTION -> {
                        handleTelnetOption(pendingCmd, b)
                        state = ReadState.DATA
                    }
                    ReadState.SUBNEG -> {
                        if (b == IAC) {
                            state = ReadState.SUBNEG_IAC
                        } else {
                            subnegBuf.write(b)
                        }
                    }
                    ReadState.SUBNEG_IAC -> {
                        when (b) {
                            SE -> {
                                handleSubnegotiation(subnegBuf.toByteArray())
                                subnegBuf.reset()
                                state = ReadState.DATA
                            }
                            IAC -> {
                                subnegBuf.write(0xFF)
                                state = ReadState.SUBNEG
                            }
                            else -> {
                                state = ReadState.DATA
                            }
                        }
                    }
                }
            }
        }
    }

    private fun handleTelnetOption(cmd: Int, opt: Int) {
        when (cmd) {
            DO -> {
                when (opt) {
                    OPT_BINARY, OPT_EOR, OPT_TERMINAL_TYPE, OPT_NEW_ENVIRON, OPT_TIMING_MARK -> {
                        sendTelnet(WILL, opt)
                        appendLog("Telnet: <- DO ${optName(opt)} | -> WILL ${optName(opt)}")
                    }
                    else -> {
                        sendTelnet(WONT, opt)
                    }
                }
            }
            WILL -> {
                when (opt) {
                    OPT_BINARY, OPT_EOR, OPT_SGA -> {
                        sendTelnet(DO, opt)
                        appendLog("Telnet: <- WILL ${optName(opt)} | -> DO ${optName(opt)}")
                    }
                    OPT_ECHO -> {
                        sendTelnet(DO, opt)
                    }
                    else -> {
                        sendTelnet(DONT, opt)
                    }
                }
            }
            DONT -> {
                sendTelnet(WONT, opt)
            }
            WONT -> {
                sendTelnet(DONT, opt)
            }
        }
    }

    private fun handleSubnegotiation(data: ByteArray) {
        if (data.isEmpty()) return
        val opt = data[0].toInt() and 0xFF
        when (opt) {
            OPT_TERMINAL_TYPE -> {
                if (data.size >= 2 && (data[1].toInt() and 0xFF) == SUB_SEND) {
                    val termBytes = profile.terminalType.trim().ifBlank { "IBM-3179-2" }
                        .uppercase()
                        .toByteArray(Charsets.US_ASCII)
                    val resp = ByteArrayOutputStream()
                    resp.write(IAC)
                    resp.write(SB)
                    resp.write(OPT_TERMINAL_TYPE)
                    resp.write(SUB_IS)
                    resp.write(termBytes)
                    resp.write(IAC)
                    resp.write(SE)
                    writeRawBytes(resp.toByteArray())
                    appendLog("Telnet: -> TERMINAL-TYPE IS ${String(termBytes, Charsets.US_ASCII)}")
                }
            }
            OPT_NEW_ENVIRON -> {
                if (data.size >= 2 && (data[1].toInt() and 0xFF) == SUB_SEND) {
                    val resp = ByteArrayOutputStream()
                    resp.write(IAC)
                    resp.write(SB)
                    resp.write(OPT_NEW_ENVIRON)
                    resp.write(SUB_IS)

                    val devName = profile.deviceName.trim().uppercase()
                    if (devName.isNotEmpty()) {
                        resp.write(ENV_VAR)
                        resp.write("DEVNAME".toByteArray(Charsets.US_ASCII))
                        resp.write(ENV_VALUE)
                        resp.write(devName.toByteArray(Charsets.US_ASCII))
                        appendLog("Telnet: -> NEW-ENVIRON DEVNAME=$devName")
                    }

                    val user = profile.user.trim().uppercase()
                    if (user.isNotEmpty()) {
                        resp.write(ENV_USERVAR)
                        resp.write("USER".toByteArray(Charsets.US_ASCII))
                        resp.write(ENV_VALUE)
                        resp.write(user.toByteArray(Charsets.US_ASCII))
                    }

                    resp.write(IAC)
                    resp.write(SE)
                    writeRawBytes(resp.toByteArray())
                    appendLog("Telnet: -> NEW-ENVIRON IS sent.")
                }
            }
        }
    }

    private fun handle5250Record(record: ByteArray) {
        waitWatchdogJob?.cancel()
        parser.parseRecord(record)
        val cursorField = buffer.getFieldAtCursor()
        // Keep cursor exactly where server placed it (IC); only bind activeFieldId if cursor is inside a field
        activeFieldId = cursorField?.id
        if (!receivedAnyScreen) {
            receivedAnyScreen = true
            appendLog("Received initial 5250 screen (${buffer.rows}x${buffer.cols}, ${buffer.getFields().count { !it.isBypass }} input fields).")
            _connectionState.value = ConnectionState.Connected
        } else if (_connectionState.value !is ConnectionState.Connected) {
            _connectionState.value = ConnectionState.Connected
        }
        _screen.value = buffer.snapshot(activeFieldId)
    }

    /**
     * Moves the 5250 cursor to the exact tapped (row, col) coordinate.
     * Selects an input field ONLY when the tapped coordinate lies inside that field;
     * otherwise leaves activeFieldId = null so focus is NOT hijacked away to another field.
     */
    fun tapCell(row0Based: Int, col0Based: Int): Tn5250Field? {
        val hitField = buffer.setCursorAtCell(row0Based, col0Based)
        activeFieldId = hitField?.id
        if (hitField != null) {
            val offset = buffer.offsetInField(hitField)
            buffer.padFieldForCaret(hitField.id, offset)
        }
        _screen.value = buffer.snapshot(activeFieldId)
        return hitField
    }

    fun updateField(fieldId: Int, text: String, caretOffset: Int? = null) {
        if (buffer.updateFieldText(fieldId, text, caretOffset)) {
            activeFieldId = fieldId
            _screen.value = buffer.snapshot(activeFieldId)
        }
    }

    fun updateFieldCaret(fieldId: Int, caretOffset: Int) {
        if (buffer.setCursorInField(fieldId, caretOffset)) {
            activeFieldId = fieldId
            _screen.value = buffer.snapshot(activeFieldId)
        }
    }

    fun selectField(fieldId: Int) {
        val target = buffer.setActiveField(fieldId)
        if (target != null) {
            activeFieldId = target.id
            _screen.value = buffer.snapshot(activeFieldId)
        }
    }

    fun tabField(delta: Int) {
        val target = buffer.getInputFieldByDelta(activeFieldId, delta)
        activeFieldId = target?.id
        _screen.value = buffer.snapshot(activeFieldId)
    }

    fun clearActiveField() {
        val id = activeFieldId ?: buffer.getFieldAtCursor()?.id ?: return
        if (buffer.updateFieldText(id, "")) {
            _screen.value = buffer.snapshot(id)
        }
    }

    fun resetError() {
        buffer.resetError()
        _screen.value = buffer.snapshot(activeFieldId)
    }

    fun sendAid(aidCode: Int, isSysReq: Boolean = false, isAttn: Boolean = false) {
        if (_connectionState.value !is ConnectionState.Connected) return

        val flags = when {
            isSysReq -> 0x04
            isAttn -> 0x40
            else -> 0x00
        }

        val finalPayload: ByteArray = if (isSysReq || isAttn) {
            // RFC 1205 / IBM i TN5250: SRQ (0x04) and ATN (0x40) MUST be sent as a 10-byte GDS
            // record with an EMPTY payload (00 0A 12 A0 00 00 04 [04|40] 00 00 + IAC EOR).
            appendLog(if (isSysReq) "→ Sending SYSREQ (SRQ 0x04, 10B)" else "→ Sending ATTN (ATN 0x40, 10B)")
            ByteArray(0)
        } else {
            val payload = ByteArrayOutputStream(256)
            val curRow1 = (buffer.cursorPos / buffer.cols) + 1
            val curCol1 = (buffer.cursorPos % buffer.cols) + 1
            payload.write(curRow1 and 0xFF)
            payload.write(curCol1 and 0xFF)
            payload.write(aidCode and 0xFF)

            if (aidCode != AID_CLEAR) {
                val fields = buffer.getFields()
                for (f in fields) {
                    if (!f.isBypass && f.isModifiedDataTag) {
                        payload.write(0x11) // SBA
                        payload.write((f.row + 1) and 0xFF)
                        payload.write((f.col + 1) and 0xFF)
                        val trimmed = f.text.trimEnd(' ', '\u0000')
                        val encoded = codec.encodeString(trimmed)
                        payload.write(encoded)
                    }
                }
            }
            payload.toByteArray()
        }

        buffer.isInputInhibited = true
        _screen.value = buffer.snapshot(activeFieldId)
        armWaitWatchdog()

        scope.launch {
            try {
                sendGdsRecord(flags = flags, opcode = 0x00, payload = finalPayload)
            } catch (e: Exception) {
                waitWatchdogJob?.cancel()
                val msg = "Send failed: ${e.message ?: e::class.java.simpleName}"
                appendLog(msg)
                _connectionState.value = ConnectionState.Error(msg)
            }
        }
    }

    private fun sendGdsRecord(flags: Int, opcode: Int, payload: ByteArray) {
        val totalLen = 10 + payload.size
        val gds = ByteArray(totalLen)
        gds[0] = ((totalLen shr 8) and 0xFF).toByte()
        gds[1] = (totalLen and 0xFF).toByte()
        gds[2] = 0x12.toByte()
        gds[3] = 0xA0.toByte()
        gds[4] = 0x00
        gds[5] = 0x00
        gds[6] = 0x04 // variable header length
        gds[7] = (flags and 0xFF).toByte()
        gds[8] = 0x00
        gds[9] = (opcode and 0xFF).toByte()
        System.arraycopy(payload, 0, gds, 10, payload.size)

        val framed = ByteArrayOutputStream(totalLen + 16)
        for (byte in gds) {
            val v = byte.toInt() and 0xFF
            framed.write(v)
            if (v == IAC) framed.write(IAC) // Escape 0xFF inside Telnet stream
        }
        framed.write(IAC)
        framed.write(EOR)
        writeRawBytes(framed.toByteArray())
    }

    private fun sendTelnet(cmd: Int, opt: Int) {
        writeRawBytes(byteArrayOf(IAC.toByte(), cmd.toByte(), opt.toByte()))
    }

    private fun writeRawBytes(bytes: ByteArray) {
        synchronized(sendLock) {
            val out = output ?: return
            out.write(bytes)
            out.flush()
        }
    }

    private fun appendLog(msg: String) {
        val current = _logs.value
        val trimmed = if (current.size >= 80) current.drop(1) else current
        _logs.value = trimmed + msg
    }

    private fun buildErrorMessage(e: Exception, isSsl: Boolean): String {
        val raw = e.message?.takeIf { it.isNotBlank() } ?: e::class.java.simpleName
        return when {
            e is java.net.UnknownHostException -> "Host tidak ditemukan: ${profile.host}"
            e is java.net.ConnectException -> "Gagal terhubung ke ${profile.host}:${profile.port} ($raw)"
            e is java.net.SocketTimeoutException -> "Koneksi timeout ke ${profile.host}:${profile.port}"
            isSsl -> "TLS/SSL error: $raw. Coba aktifkan 'Trust Self-Signed Cert' atau cek port (992=TLS, 23=Plain)."
            else -> raw
        }
    }

    fun disconnect(resetState: Boolean = true) {
        stopTimers()
        readerJob?.cancel()
        readerJob = null
        closeSocketQuietly()
        if (resetState) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    fun release() {
        disconnect(resetState = true)
        scope.cancel()
    }

    private fun closeSocketQuietly() {
        try {
            output?.close()
        } catch (_: Exception) {
        }
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        output = null
        socket = null
    }

    private enum class ReadState {
        DATA, IAC, OPTION, SUBNEG, SUBNEG_IAC
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val HANDSHAKE_TIMEOUT_MS = 20_000
        private const val KEEP_ALIVE_INTERVAL_MS = 25_000L
        private const val WAIT_WATCHDOG_MS = 8_000L

        // Telnet commands
        private const val IAC = 0xFF
        private const val DONT = 0xFE
        private const val DO = 0xFD
        private const val WONT = 0xFC
        private const val WILL = 0xFB
        private const val SB = 0xFA
        private const val GA = 0xF9
        private const val NOP = 0xF1
        private const val DM = 0xF2
        private const val BRK = 0xF3
        private const val SE = 0xF0
        private const val EOR = 0xEF

        // Telnet options
        private const val OPT_BINARY = 0
        private const val OPT_ECHO = 1
        private const val OPT_SGA = 3
        private const val OPT_TIMING_MARK = 6
        private const val OPT_TERMINAL_TYPE = 24
        private const val OPT_EOR = 25
        private const val OPT_NEW_ENVIRON = 39

        // Subnegotiation bytes
        private const val SUB_IS = 0
        private const val SUB_SEND = 1
        private const val ENV_VAR = 0
        private const val ENV_VALUE = 1
        private const val ENV_USERVAR = 3

        // 5250 AID (Attention Identifier) bytes
        const val AID_ENTER = 0xF1
        const val AID_F1 = 0x31
        const val AID_F2 = 0x32
        const val AID_F3 = 0x33
        const val AID_F4 = 0x34
        const val AID_F5 = 0x35
        const val AID_F6 = 0x36
        const val AID_F7 = 0x37
        const val AID_F8 = 0x38
        const val AID_F9 = 0x39
        const val AID_F10 = 0x3A
        const val AID_F11 = 0x3B
        const val AID_F12 = 0x3C
        const val AID_F13 = 0xB1
        const val AID_F14 = 0xB2
        const val AID_F15 = 0xB3
        const val AID_F16 = 0xB4
        const val AID_F17 = 0xB5
        const val AID_F18 = 0xB6
        const val AID_F19 = 0xB7
        const val AID_F20 = 0xB8
        const val AID_F21 = 0xB9
        const val AID_F22 = 0xBA
        const val AID_F23 = 0xBB
        const val AID_F24 = 0xBC
        const val AID_CLEAR = 0xBD
        const val AID_HELP = 0xF3
        const val AID_PAGE_UP = 0xF4
        const val AID_PAGE_DOWN = 0xF5
        const val AID_PRINT = 0xF6

        private fun optName(opt: Int): String = when (opt) {
            OPT_BINARY -> "BINARY"
            OPT_ECHO -> "ECHO"
            OPT_SGA -> "SGA"
            OPT_TIMING_MARK -> "TIMING-MARK"
            OPT_TERMINAL_TYPE -> "TERMINAL-TYPE"
            OPT_EOR -> "EOR"
            OPT_NEW_ENVIRON -> "NEW-ENVIRON"
            else -> "OPT($opt)"
        }
    }
}
