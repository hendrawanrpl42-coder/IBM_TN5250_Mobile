package com.example.ui.terminal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ConnectionProfile
import com.example.tn5250.ConnectionState
import com.example.tn5250.ScreenSnapshot
import com.example.tn5250.Tn5250Client
import com.example.tn5250.Tn5250Field

private val PhosphorGreen = Color(0xFF00FF66)
private val DimGreen = Color(0xFF00A844)
private val TerminalCyan = Color(0xFF4DE8FF)
private val TerminalYellow = Color(0xFFFFD54F)
private val TerminalError = Color(0xFFFF5555)
private val TerminalWhite = Color(0xFFF2FFF5)
private val TerminalBg = Color(0xFF000000)
private val TerminalBarBg = Color(0xFF0E1410)
private val TerminalKeyBg = Color(0xFF1A261E)
private val ActiveFieldBg = Color(0xFF0C3018)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    profile: ConnectionProfile,
    onBack: () -> Unit
) {
    val viewModel = remember(profile.id, profile.host, profile.port, profile.ssl, profile.trustAllCerts, profile.deviceName, profile.terminalType, profile.codePage) {
        TerminalViewModel(profile)
    }

    DisposableEffect(viewModel) {
        onDispose {
            viewModel.disconnect()
        }
    }

    BackHandler {
        viewModel.disconnect()
        onBack()
    }

    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()

    var showLogs by remember { mutableStateOf(false) }
    var showExtendedFn by remember { mutableStateOf(false) }
    var revealPassword by remember { mutableStateOf(false) }
    val activeInputFocus = remember { FocusRequester() }
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()

    val activeField: Tn5250Field? = remember(screen) {
        val inputs = screen.inputFields
        inputs.firstOrNull { it.id == screen.activeFieldId } ?: inputs.firstOrNull()
    }

    // Reset revealPassword toggle when moving away from a password field
    LaunchedEffect(activeField?.id) {
        if (activeField?.isNonDisplay != true) {
            revealPassword = false
        }
    }

    Scaffold(
        containerColor = TerminalBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = profile.name,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 15.sp,
                            maxLines = 1
                        )
                        val subtitle = when (val st = connectionState) {
                            is ConnectionState.Connecting -> "Connecting ${st.host}:${st.port}..."
                            is ConnectionState.Negotiating -> "Negotiating TN5250..."
                            is ConnectionState.Connected -> "${profile.host}:${profile.port} • ${if (profile.ssl) "TLS" else "TCP"} • LIVE"
                            is ConnectionState.Error -> "Connection Error"
                            ConnectionState.Disconnected -> "Disconnected"
                        }
                        Text(
                            text = subtitle,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = when (connectionState) {
                                is ConnectionState.Connected -> PhosphorGreen
                                is ConnectionState.Error -> TerminalError
                                else -> TerminalYellow
                            },
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            viewModel.disconnect()
                            onBack()
                        },
                        modifier = Modifier.testTag("terminal_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Daftar Host",
                            tint = PhosphorGreen
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showLogs = true },
                        modifier = Modifier.testTag("terminal_logs_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "Log Koneksi",
                            tint = TerminalCyan
                        )
                    }
                    IconButton(
                        onClick = { viewModel.reconnect() },
                        modifier = Modifier.testTag("terminal_reconnect_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sambungkan Ulang",
                            tint = PhosphorGreen
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TerminalBarBg,
                    titleContentColor = PhosphorGreen
                )
            )
        },
        bottomBar = {
            if (connectionState is ConnectionState.Connected) {
                Surface(
                    color = TerminalBarBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // OIA Status row (authentic 5250 bottom indicators)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val r = (activeField?.row ?: screen.cursorRow) + 1
                            val c = (activeField?.col ?: screen.cursorCol) + 1
                            val lockLabel = if (screen.isInputInhibited) "X WAIT" else "II READY"
                            Text(
                                text = "$lockLabel  ${"%02d".format(r)}/${"%03d".format(c)}  ${screen.rows}x${screen.cols}",
                                color = if (screen.isInputInhibited) TerminalYellow else TerminalCyan,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                            val mw = if (screen.messageWaiting) "MW  " else ""
                            val idxLabel = if (activeField != null) {
                                val idx = screen.inputFields.indexOfFirst { it.id == activeField.id } + 1
                                "FLD $idx/${screen.inputFields.size}"
                            } else {
                                "NO FLD"
                            }
                            Text(
                                text = "$mw$idxLabel",
                                color = if (screen.messageWaiting) TerminalYellow else DimGreen,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }

                        // Error / status line from server WEC
                        if (screen.messageLine.isNotBlank()) {
                            Text(
                                text = screen.messageLine,
                                color = if (screen.isError) TerminalError else TerminalYellow,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                maxLines = 2
                            )
                        }

                        // Active 5250 Field Quick-Input Bar (always visible & cursor-ready on mobile!)
                        if (activeField != null) {
                            val fieldLabel = remember(screen, activeField.id) {
                                extractFieldLabel(screen, activeField)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BasicTextField(
                                    value = activeField.text,
                                    onValueChange = { next ->
                                        val processed = if (activeField.isMonocase) next.uppercase() else next
                                        viewModel.updateField(activeField.id, processed)
                                    },
                                    singleLine = true,
                                    enabled = !screen.isInputInhibited,
                                    visualTransformation = if (activeField.isNonDisplay && !revealPassword) {
                                        PasswordVisualTransformation()
                                    } else {
                                        VisualTransformation.None
                                    },
                                    textStyle = TextStyle(
                                        color = TerminalWhite,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 14.sp
                                    ),
                                    cursorBrush = SolidColor(PhosphorGreen),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = if (activeField.isNonDisplay) {
                                            KeyboardCapitalization.None
                                        } else {
                                            KeyboardCapitalization.Characters
                                        },
                                        keyboardType = when {
                                            activeField.isNonDisplay -> KeyboardType.Password
                                            activeField.isNumericOnly -> KeyboardType.Number
                                            else -> KeyboardType.Ascii
                                        },
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { viewModel.sendAid(Tn5250Client.AID_ENTER) }
                                    ),
                                    decorationBox = { inner ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .background(ActiveFieldBg, RoundedCornerShape(6.dp))
                                                .border(1.5.dp, PhosphorGreen, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (activeField.text.isEmpty()) {
                                                Text(
                                                    text = if (activeField.isNonDisplay) {
                                                        "$fieldLabel (hidden, max ${activeField.length})"
                                                    } else {
                                                        "$fieldLabel (max ${activeField.length})"
                                                    },
                                                    color = DimGreen,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 12.sp,
                                                    maxLines = 1
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(activeInputFocus)
                                        .testTag("active_5250_input")
                                )

                                if (activeField.isNonDisplay) {
                                    IconButton(
                                        onClick = { revealPassword = !revealPassword },
                                        modifier = Modifier.testTag("toggle_password_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (revealPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "Tampilkan Password",
                                            tint = PhosphorGreen
                                        )
                                    }
                                }
                            }
                        }

                        // Fixed Enter button + horizontally scrollable cursor & function keys strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                KeyChip("Tab", "key_tab") {
                                    viewModel.tabNext()
                                    runCatching { activeInputFocus.requestFocus() }
                                }
                                KeyChip("▲", "key_prev") {
                                    viewModel.tabPrev()
                                    runCatching { activeInputFocus.requestFocus() }
                                }
                                KeyChip("▼", "key_next") {
                                    viewModel.tabNext()
                                    runCatching { activeInputFocus.requestFocus() }
                                }
                                KeyChip("Clear", "key_clear_fld") {
                                    viewModel.clearActiveField()
                                }
                                KeyChip("Reset", "key_reset") {
                                    viewModel.resetError()
                                }
                                KeyChip(
                                    label = if (showExtendedFn) "F1-12" else "F13-24",
                                    tag = "key_fn_toggle"
                                ) { showExtendedFn = !showExtendedFn }

                                if (!showExtendedFn) {
                                    val fKeys = listOf(
                                        "F1" to Tn5250Client.AID_F1,
                                        "F2" to Tn5250Client.AID_F2,
                                        "F3" to Tn5250Client.AID_F3,
                                        "F4" to Tn5250Client.AID_F4,
                                        "F5" to Tn5250Client.AID_F5,
                                        "F6" to Tn5250Client.AID_F6,
                                        "F7" to Tn5250Client.AID_F7,
                                        "F8" to Tn5250Client.AID_F8,
                                        "F9" to Tn5250Client.AID_F9,
                                        "F10" to Tn5250Client.AID_F10,
                                        "F11" to Tn5250Client.AID_F11,
                                        "F12" to Tn5250Client.AID_F12
                                    )
                                    fKeys.forEach { (label, aid) ->
                                        KeyChip(label, "aid_$label") { viewModel.sendAid(aid) }
                                    }
                                } else {
                                    val fKeys = listOf(
                                        "F13" to Tn5250Client.AID_F13,
                                        "F14" to Tn5250Client.AID_F14,
                                        "F15" to Tn5250Client.AID_F15,
                                        "F16" to Tn5250Client.AID_F16,
                                        "F17" to Tn5250Client.AID_F17,
                                        "F18" to Tn5250Client.AID_F18,
                                        "F19" to Tn5250Client.AID_F19,
                                        "F20" to Tn5250Client.AID_F20,
                                        "F21" to Tn5250Client.AID_F21,
                                        "F22" to Tn5250Client.AID_F22,
                                        "F23" to Tn5250Client.AID_F23,
                                        "F24" to Tn5250Client.AID_F24
                                    )
                                    fKeys.forEach { (label, aid) ->
                                        KeyChip(label, "aid_$label") { viewModel.sendAid(aid) }
                                    }
                                }
                                KeyChip("PgUp", "aid_pgup") { viewModel.sendAid(Tn5250Client.AID_PAGE_UP) }
                                KeyChip("PgDn", "aid_pgdn") { viewModel.sendAid(Tn5250Client.AID_PAGE_DOWN) }
                                KeyChip("Help", "aid_help") { viewModel.sendAid(Tn5250Client.AID_HELP) }
                                KeyChip("ClrScr", "aid_clrscr") { viewModel.sendAid(Tn5250Client.AID_CLEAR) }
                                KeyChip("SysReq", "aid_sysreq") { viewModel.sendAid(0x00, isSysReq = true) }
                                KeyChip("Attn", "aid_attn") { viewModel.sendAid(0x00, isAttn = true) }
                            }

                            // Permanently pinned Enter button — visible even when activeField == null
                            KeyChip(
                                label = "Enter",
                                tag = "aid_btn_enter",
                                highlighted = true
                            ) {
                                viewModel.sendAid(Tn5250Client.AID_ENTER)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TerminalBg)
                .padding(innerPadding)
        ) {
            when (val st = connectionState) {
                is ConnectionState.Connecting, is ConnectionState.Negotiating -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = PhosphorGreen)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (st is ConnectionState.Connecting) {
                                "Menghubungkan ke ${st.host}:${st.port}\n(${if (st.ssl) "TLS/SSL" else "Plain TCP"})..."
                            } else {
                                "Negosiasi protokol TN5250...\n${profile.terminalType}"
                            },
                            color = PhosphorGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TextButton(onClick = { showLogs = true }) {
                            Text("Lihat Log Protokol", color = TerminalCyan, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                is ConnectionState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Gagal Konek ke IBM i",
                            color = TerminalError,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = st.message,
                            color = TerminalWhite,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { viewModel.reconnect() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PhosphorGreen,
                                    contentColor = Color.Black
                                )
                            ) {
                                Text("Coba Lagi", fontFamily = FontFamily.Monospace)
                            }
                            OutlinedButton(onClick = { showLogs = true }) {
                                Text("Lihat Log", color = TerminalCyan, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }

                ConnectionState.Disconnected -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Sesi terputus dari ${profile.host}:${profile.port}",
                            color = TerminalYellow,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { viewModel.reconnect() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PhosphorGreen,
                                contentColor = Color.Black
                            )
                        ) {
                            Text("Sambungkan Lagi", fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                is ConnectionState.Connected -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(vScroll)
                            .horizontalScroll(hScroll)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        val fieldsByRow = remember(screen.revision) {
                            screen.inputFields.groupBy { it.row }
                        }

                        for (r in 0 until screen.rows) {
                            val rowText = screen.lines.getOrNull(r).orEmpty()
                            val rowAttrs = screen.lineAttrs.getOrNull(r)
                            val rowFields = fieldsByRow[r].orEmpty()
                            val annotated = remember(screen.revision, r, activeField?.id) {
                                build5250RowString(rowText, rowAttrs, rowFields, activeField?.id)
                            }
                            Row(
                                modifier = Modifier
                                    .clickable(enabled = rowFields.isNotEmpty()) {
                                        rowFields.firstOrNull()?.let { f ->
                                            viewModel.selectField(f.id)
                                            runCatching { activeInputFocus.requestFocus() }
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = annotated,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    softWrap = false,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogs) {
        AlertDialog(
            onDismissRequest = { showLogs = false },
            containerColor = TerminalBarBg,
            titleContentColor = PhosphorGreen,
            textContentColor = TerminalWhite,
            title = { Text("TN5250 Protocol Log", fontFamily = FontFamily.Monospace, fontSize = 15.sp) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (logs.isEmpty()) {
                        item {
                            Text("Belum ada log.", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = DimGreen)
                        }
                    } else {
                        items(logs) { line ->
                            Text(line, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = TerminalCyan)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLogs = false }) {
                    Text("Tutup", color = PhosphorGreen, fontFamily = FontFamily.Monospace)
                }
            }
        )
    }
}

private fun build5250RowString(
    rowText: String,
    rowAttrs: IntArray?,
    rowFields: List<Tn5250Field>,
    activeFieldId: Int?
): AnnotatedString = buildAnnotatedString {
    val len = rowText.length
    val chars = rowText.toCharArray()

    // Mask non-display (password) field characters in display grid
    rowFields.forEach { f ->
        if (f.isNonDisplay) {
            for (k in 0 until f.length) {
                val cIdx = f.col + k
                if (cIdx in 0 until len) {
                    chars[cIdx] = if (k < f.text.length) '*' else ' '
                }
            }
        }
    }

    append(String(chars))

    // Apply authentic 5250 color & highlight styles
    for (c in 0 until len) {
        val attr = rowAttrs?.getOrNull(c) ?: 0x20
        val color = colorFrom5250Attr(attr)
        val isReverse = (attr and 0x01) != 0
        val isUnderline = (attr and 0x04) != 0
        val isNonDisplay = (attr and 0x07) == 0x07
        if (isNonDisplay || isReverse || isUnderline || color != PhosphorGreen) {
            addStyle(
                style = SpanStyle(
                    color = if (isReverse) Color.Black else color,
                    background = if (isReverse) color else Color.Transparent,
                    textDecoration = if (isUnderline) TextDecoration.Underline else TextDecoration.None
                ),
                start = c,
                end = c + 1
            )
        }
    }

    // Highlight every real input field slot; active cursor field gets bright highlight
    rowFields.forEach { f ->
        val start = f.col.coerceIn(0, len)
        val end = (f.col + f.length).coerceIn(start, len)
        if (end > start) {
            val isActive = f.id == activeFieldId
            addStyle(
                style = SpanStyle(
                    color = if (isActive) Color.Black else TerminalWhite,
                    background = if (isActive) PhosphorGreen else ActiveFieldBg,
                    textDecoration = TextDecoration.Underline
                ),
                start = start,
                end = end
            )
        }
    }
}

private fun colorFrom5250Attr(attr: Int): Color {
    // IBM 5250 basic attribute bytes (0x20..0x3F)
    return when (attr and 0x3F) {
        0x20, 0x21, 0x24, 0x25 -> PhosphorGreen
        0x22, 0x23, 0x26 -> TerminalWhite // High intensity
        0x28, 0x29, 0x2C, 0x2D -> TerminalError // Red
        0x30, 0x31, 0x34, 0x35 -> TerminalCyan  // Turquoise
        0x32, 0x33, 0x36 -> TerminalYellow      // Yellow
        0x38, 0x39, 0x3C, 0x3D -> Color(0xFFFF80AB) // Pink
        0x3A, 0x3B, 0x3E -> Color(0xFF82B1FF)   // Blue
        else -> PhosphorGreen
    }
}

private fun extractFieldLabel(screen: ScreenSnapshot, field: Tn5250Field): String {
    val line = screen.lines.getOrNull(field.row) ?: return "Field"
    val end = (field.col - 1).coerceIn(0, line.length)
    val prefix = line.substring(0, end)
        .replace(Regex("[.:_\\-]+"), " ")
        .trim()
    val candidate = prefix.split(Regex("\\s{2,}")).lastOrNull()?.trim().orEmpty()
    return candidate.ifBlank { "Row ${field.row + 1}" }.take(20)
}

@Composable
private fun KeyChip(
    label: String,
    tag: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (highlighted) PhosphorGreen else TerminalKeyBg,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 50.dp)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                color = if (highlighted) Color.Black else PhosphorGreen,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp
            )
        }
    }
}
