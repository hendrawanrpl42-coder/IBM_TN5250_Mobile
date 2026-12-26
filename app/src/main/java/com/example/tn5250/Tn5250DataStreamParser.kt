package com.example.tn5250

import android.util.Log

/**
 * Parses incoming IBM 5250 GDS records (RFC 1205 / SA21-9247) and updates [Tn5250ScreenBuffer].
 * Also builds valid 5250 Query Reply packets required by real IBM i hosts (including PUB400.COM).
 */
class Tn5250DataStreamParser(
    private val buffer: Tn5250ScreenBuffer,
    private val codec: EbcdicCodec,
    private val terminalType: String,
    private val onSendRawRecord: (opcode: Int, payload: ByteArray) -> Unit,
    private val onLog: (String) -> Unit
) {
    private val isWideModel: Boolean
        get() = terminalType.contains("3477", ignoreCase = true) ||
            terminalType.contains("3180", ignoreCase = true)

    fun parseRecord(record: ByteArray) {
        if (record.size < 10) {
            onLog("Short 5250 record (${record.size} bytes), ignoring.")
            return
        }

        val length = ((record[0].toInt() and 0xFF) shl 8) or (record[1].toInt() and 0xFF)
        val recordType = ((record[2].toInt() and 0xFF) shl 8) or (record[3].toInt() and 0xFF)
        val varHdrLen = record[6].toInt() and 0xFF
        val opcode = record[9].toInt() and 0xFF

        val dataStart = (6 + varHdrLen).coerceAtMost(record.size)
        val dataEnd = if (length in 10..record.size) length else record.size

        if (recordType != 0x12A0 && recordType != 0x0000) {
            onLog("Record type 0x${recordType.toString(16).uppercase()} opcode=$opcode len=$length")
        }

        when (opcode) {
            0x01 -> { // Invite: unlock keyboard after commands
                if (dataStart < dataEnd) parseCommands(record, dataStart, dataEnd)
                buffer.isInputInhibited = false
            }
            0x02 -> { // Output Only
                if (dataStart < dataEnd) parseCommands(record, dataStart, dataEnd)
            }
            0x03 -> { // Put/Get: parse screen then wait for user AID
                if (dataStart < dataEnd) parseCommands(record, dataStart, dataEnd)
                buffer.isInputInhibited = false
            }
            0x04 -> onLog("Opcode Save Screen (ignored)")
            0x05 -> onLog("Opcode Restore Screen (ignored)")
            0x0A -> { // Cancel Invite
                buffer.isInputInhibited = true
            }
            0x0B -> buffer.messageWaiting = true
            0x0C -> buffer.messageWaiting = false
            else -> {
                if (dataStart < dataEnd) parseCommands(record, dataStart, dataEnd)
            }
        }
    }

    private fun parseCommands(data: ByteArray, start: Int, end: Int) {
        var i = start
        while (i < end) {
            val b = data[i].toInt() and 0xFF
            if (b != 0x04) { // ESC expected before 5250 command
                i++
                continue
            }
            if (i + 1 >= end) break
            val cmd = data[i + 1].toInt() and 0xFF
            i += 2

            when (cmd) {
                0x40, 0xC0 -> { // Clear Unit (24x80)
                    buffer.resizeAndClear(24, 80)
                }
                0x50, 0xD0 -> { // Clear Unit Alternate (27x132 if wide, else 24x80)
                    if (isWideModel) {
                        buffer.resizeAndClear(27, 132)
                    } else {
                        buffer.resizeAndClear(24, 80)
                    }
                }
                0x20, 0xA0 -> { // Clear Format Table
                    buffer.clearFormatTable()
                }
                0x11, 0x91 -> { // Write to Display (WTD)
                    if (i + 2 <= end) {
                        val cc1 = data[i].toInt() and 0xFF
                        val cc2 = data[i + 1].toInt() and 0xFF
                        i += 2
                        if ((cc1 and 0x40) != 0) buffer.clearFormatTable()
                        val unlock = (cc2 and 0x02) != 0
                        if (unlock) buffer.isInputInhibited = false
                    }
                    i = parseWtdOrders(data, i, end)
                    buffer.syncFieldTextsFromBuffer()
                }
                0x12, 0x92 -> { // Write Error Code (WEC)
                    val endIdx = findNextEsc(data, i, end)
                    val errText = extractPrintableText(data, i, endIdx)
                    buffer.messageLine = errText.trim()
                    buffer.isError = errText.isNotBlank()
                    buffer.isInputInhibited = false
                    i = endIdx
                }
                0x13, 0x93 -> { // Write Error Code Window
                    val endIdx = findNextEsc(data, i, end)
                    val errText = extractPrintableText(data, i, endIdx)
                    buffer.messageLine = errText.trim()
                    buffer.isError = errText.isNotBlank()
                    buffer.isInputInhibited = false
                    i = endIdx
                }
                0x42, 0xC2, 0x52, 0xD2 -> { // Read MDT / Read Input Fields
                    if (i + 2 <= end) {
                        i += 2
                    }
                    buffer.isInputInhibited = false
                }
                0xF3 -> { // Write Structured Field (WSF)
                    i = parseStructuredFields(data, i, end)
                }
                else -> {
                    Log.d("Tn5250Parser", "Skipping unknown 5250 command 0x${cmd.toString(16)}")
                }
            }
        }
    }

    private fun parseWtdOrders(data: ByteArray, start: Int, end: Int): Int {
        var i = start
        var icSet = false
        while (i < end) {
            val b = data[i].toInt() and 0xFF
            if (b == 0x04) {
                // Next 5250 command starts
                break
            }
            when (b) {
                0x01 -> { // SOH - Start of Header
                    if (i + 1 >= end) return end
                    val hdrLen = data[i + 1].toInt() and 0xFF
                    if (hdrLen >= 4 && i + 5 < end) {
                        val errRow = data[i + 4].toInt() and 0xFF
                        if (errRow in 1..buffer.rows) buffer.errorRow = errRow - 1
                    }
                    i += (hdrLen + 1).coerceAtLeast(2)
                }
                0x02 -> { // RA - Repeat to Address
                    if (i + 3 >= end) return end
                    val row = data[i + 1].toInt() and 0xFF
                    val col = data[i + 2].toInt() and 0xFF
                    val repByte = data[i + 3].toInt() and 0xFF
                    i += 4
                    val ch = if (repByte in 0x20..0x3F || repByte == 0x00) ' ' else codec.decodeByte(repByte)
                    buffer.repeatToAddress(row, col, ch)
                }
                0x03 -> { // EA - Erase to Address
                    if (i + 3 >= end) return end
                    val row = data[i + 1].toInt() and 0xFF
                    val col = data[i + 2].toInt() and 0xFF
                    val types = data[i + 3].toInt() and 0xFF
                    i += 4
                    buffer.eraseToAddress(row, col, eraseAll = (types and 0x01) == 0)
                }
                0x04 -> return i // Next ESC command
                0x10 -> { // WEA - Write Extended Attribute
                    i += 3
                }
                0x11 -> { // SBA - Set Buffer Address
                    if (i + 2 >= end) return end
                    val row = data[i + 1].toInt() and 0xFF
                    val col = data[i + 2].toInt() and 0xFF
                    buffer.setWriteAddress(row, col)
                    i += 3
                }
                0x12 -> { // WEA
                    i += 3
                }
                0x13 -> { // IC - Insert Cursor
                    if (i + 2 >= end) return end
                    val row = data[i + 1].toInt() and 0xFF
                    val col = data[i + 2].toInt() and 0xFF
                    buffer.setCursorAddress(row, col)
                    icSet = true
                    i += 3
                }
                0x14 -> { // MC - Move Cursor
                    if (i + 2 >= end) return end
                    val row = data[i + 1].toInt() and 0xFF
                    val col = data[i + 2].toInt() and 0xFF
                    buffer.setCursorAddress(row, col)
                    i += 3
                }
                0x15 -> { // WTDSF - Write to Display Structured Field
                    if (i + 2 >= end) return end
                    val sfLen = ((data[i + 1].toInt() and 0xFF) shl 8) or (data[i + 2].toInt() and 0xFF)
                    i += (sfLen + 1).coerceAtLeast(3)
                }
                0x1D -> { // SF - Start of Field
                    i++
                    if (i >= end) break
                    val first = data[i].toInt() and 0xFF
                    // Output-only fields begin directly with attribute byte (0x20..0x3F)
                    if (first in 0x20..0x3F) {
                        buffer.writeAttributeByte(first)
                        i++
                    } else {
                        if (i + 1 >= end) return end
                        val ffw0 = first
                        val ffw1 = data[i + 1].toInt() and 0xFF
                        i += 2
                        // Optional Field Control Word(s) (high bits 10 = 0x80..0xBF)
                        while (i + 1 < end && (data[i].toInt() and 0xC0) == 0x80) {
                            i += 2
                        }
                        if (i + 2 >= end) return end
                        val attrByte = data[i].toInt() and 0xFF
                        val lenHi = data[i + 1].toInt() and 0xFF
                        val lenLo = data[i + 2].toInt() and 0xFF
                        val fieldLen = (lenHi shl 8) or lenLo
                        i += 3
                        buffer.addField(ffw0, ffw1, attrByte, fieldLen)
                    }
                }
                in 0x20..0x3F -> { // Screen display attribute byte
                    buffer.writeAttributeByte(b)
                    i++
                }
                0x00 -> {
                    buffer.writeChar(' ')
                    i++
                }
                else -> {
                    buffer.writeChar(codec.decodeByte(b))
                    i++
                }
            }
        }
        // If no IC was sent, put cursor in the first editable input field if one exists
        if (!icSet) {
            buffer.getFirstInputField()?.let { buffer.setCursorLinear(it.startPos) }
        }
        return i
    }

    private fun parseStructuredFields(data: ByteArray, start: Int, end: Int): Int {
        var i = start
        while (i + 2 <= end) {
            if ((data[i].toInt() and 0xFF) == 0x04) break
            val sfLen = ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            if (sfLen < 4 || i + sfLen > end) {
                i = end
                break
            }
            val sfClass = data[i + 2].toInt() and 0xFF
            val sfType = data[i + 3].toInt() and 0xFF
            if (sfClass == 0xD9 && sfType == 0x70) {
                onLog("Received 5250 Query (0xD9 0x70); sending Query Reply for $terminalType")
                sendQueryReply()
            }
            i += sfLen
        }
        return i
    }

    private fun sendQueryReply() {
        // Standards-compliant 5250 Query Reply (IBM 3179-2 / 3477-FC capabilities)
        val modelBytes = if (isWideModel) {
            byteArrayOf(
                0xF3.toByte(), 0xF4.toByte(), 0xF7.toByte(), 0xF7.toByte(),
                0xC6.toByte(), 0xC3.toByte(), 0x40.toByte() // "3477FC "
            )
        } else {
            byteArrayOf(
                0xF3.toByte(), 0xF1.toByte(), 0xF7.toByte(), 0xF9.toByte(),
                0xF0.toByte(), 0xF0.toByte(), 0xF2.toByte() // "3179002"
            )
        }
        val queryReply = byteArrayOf(
            // Cursor Row/Col (0,0) + AID Query Reply (0x88)
            0x00, 0x00, 0x88.toByte(),
            // SF Length (0x003A = 58 bytes)
            0x00, 0x3A,
            // Class 0xD9, Type 0x80 (Query Reply)
            0xD9.toByte(), 0x80.toByte(),
            // Workstation flags
            0x06, 0x00, 0x01, 0x01, 0x00,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            // Device type: "5250" (0xF5 0xF2 0xF5 0xF0) + model
            0x01, // workstation type = display
            0xF5.toByte(), 0xF2.toByte(), 0xF5.toByte(), 0xF0.toByte(),
            modelBytes[0], modelBytes[1], modelBytes[2], modelBytes[3],
            modelBytes[4], modelBytes[5], modelBytes[6],
            // Keyboard ID (0x02 = standard)
            0x02,
            0x00, 0x00, 0x00, 0x00,
            // Capability flags
            0x01,
            // Code page info
            0x00, 0x00, 0x00, 0x00,
            // Display capabilities (color / wide)
            if (isWideModel) 0x23 else 0x03,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        )
        // Ensure exact length field matches bytes from offset 3 onward
        val sfLen = queryReply.size - 3
        queryReply[3] = ((sfLen shr 8) and 0xFF).toByte()
        queryReply[4] = (sfLen and 0xFF).toByte()
        onSendRawRecord(0x00, queryReply)
    }

    private fun findNextEsc(data: ByteArray, start: Int, end: Int): Int {
        var i = start
        while (i < end) {
            if ((data[i].toInt() and 0xFF) == 0x04) return i
            i++
        }
        return end
    }

    private fun extractPrintableText(data: ByteArray, start: Int, end: Int): String {
        val sb = StringBuilder()
        var i = start
        while (i < end) {
            val b = data[i].toInt() and 0xFF
            when (b) {
                0x11 -> i += 3 // SBA
                0x13 -> i += 3 // IC
                0x1D -> i += 2 // SF
                in 0x20..0x3F -> {
                    sb.append(' ')
                    i++
                }
                0x00 -> {
                    sb.append(' ')
                    i++
                }
                else -> {
                    sb.append(codec.decodeByte(b))
                    i++
                }
            }
        }
        return sb.toString()
    }
}
