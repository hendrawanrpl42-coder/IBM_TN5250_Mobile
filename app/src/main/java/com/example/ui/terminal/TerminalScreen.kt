package com.example.ui.terminal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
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
private val ActiveTabBg = Color(0xFF153420)
private val InactiveTabBg = Color(0xFF101914)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    sessions: List<TerminalSessionEntry>,
    activeSession: TerminalSessionEntry,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onMinimize: () -> Unit
) {
    // Hardware Back minimizes back to Hosts WITHOUT closing or disconnecting live sessions
    BackHandler {
        onMinimize()
    }

    val client = activeSession.client
    val profile = activeSession.profile

    val connectionState by client.connectionState.collectAsStateWithLifecycle()
    val screen by client.screen.collectAsStateWithLifecycle()
    val logs by client.logs.collectAsStateWithLifecycle()

    var showLogs by remember { mutableStateOf(false) }
    var showExtendedFn by remember { mutableStateOf(false) }
    var revealPassword by remember(activeSession.sessionId) { mutableStateOf(false) }
    var gridTapNonce by remember(activeSession.sessionId) { mutableIntStateOf(0) }
    var seuGuideEnabled by remember(activeSession.sessionId) { mutableStateOf(false) }
    var selectedSeuRow by remember(activeSession.sessionId) { mutableStateOf<Int?>(null) }
    var copyModeEnabled by remember(activeSession.sessionId) { mutableStateOf(false) }
    var keypadVisible by remember(activeSession.sessionId) { mutableStateOf(true) }
    var insertMode by remember(activeSession.sessionId) { mutableStateOf(true) }
    var toastMessage by remember(activeSession.sessionId) { mutableStateOf<String?>(null) }
    val seuPageCache = remember(activeSession.sessionId) { SeuPageCache() }
    val activeInputFocus = remember { FocusRequester() }
    val screenRootFocus = remember { FocusRequester() }
    val clipboardManager = LocalClipboardManager.current
    val hScroll = remember(activeSession.sessionId) { androidx.compose.foundation.ScrollState(0) }
    val vScroll = remember(activeSession.sessionId) { androidx.compose.foundation.ScrollState(0) }

    val seuAnalysis: SeuGuideAnalysis? = remember(seuGuideEnabled, screen.lines) {
        if (!seuGuideEnabled) {
            null
        } else {
            seuPageCache.analyze(screen.lines)
        }
    }
    val selectedGroupId: Int? = remember(seuAnalysis, selectedSeuRow) {
        val row = selectedSeuRow ?: return@remember null
        seuAnalysis?.rowsByIndex?.get(row)?.primaryGroupId
    }
    val currentSeuAnalysis by rememberUpdatedState(seuAnalysis)

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2000)
            toastMessage = null
        }
    }

    fun copyWholeScreen() {
        val safeText = extractCopyableScreenText(screen)
        clipboardManager.setText(AnnotatedString(safeText))
        toastMessage = "✓ Teks layar berhasil disalin ke clipboard!"
    }

    // Only bind activeField when the 5250 cursor is actually inside an editable field.
    // Tapping a non-field coordinate keeps focus there instead of hijacking to another field.
    val activeField: Tn5250Field? = remember(screen.activeFieldId, screen.fields) {
        val id = screen.activeFieldId ?: return@remember null
        screen.inputFields.firstOrNull { it.id == id }
    }

    var textFieldValue by remember(activeSession.sessionId, activeField?.id) {
        val initText = activeField?.text.orEmpty()
        val initCaret = screen.activeCaretOffset.coerceIn(0, initText.length)
        mutableStateOf(TextFieldValue(text = initText, selection = TextRange(initCaret)))
    }
    val undoStack = remember(activeSession.sessionId, activeField?.id) { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember(activeSession.sessionId, activeField?.id) { mutableStateListOf<TextFieldValue>() }

    // Sync caret & padded spaces whenever user taps a specific coordinate on the 5250 grid,
    // or when the server/Clear button updates the field text externally.
    LaunchedEffect(activeField?.id, gridTapNonce, activeField?.text) {
        val f = activeField ?: return@LaunchedEffect
        val targetCaret = screen.activeCaretOffset.coerceIn(0, f.text.length)
        if (textFieldValue.text != f.text || textFieldValue.selection.start != targetCaret) {
            textFieldValue = TextFieldValue(
                text = f.text,
                selection = TextRange(targetCaret)
            )
        }
    }

    LaunchedEffect(activeSession.sessionId, activeField?.id) {
        if (activeField?.isNonDisplay != true) {
            revealPassword = false
        }
    }

    fun pushUndoSnapshot(snapshot: TextFieldValue) {
        if (undoStack.lastOrNull()?.text == snapshot.text && undoStack.lastOrNull()?.selection == snapshot.selection) return
        if (undoStack.size >= 50) undoStack.removeAt(0)
        undoStack.add(snapshot)
        redoStack.clear()
    }

    fun applyFieldValueChange(next: TextFieldValue, field: Tn5250Field) {
        val oldVal = textFieldValue
        val oldText = oldVal.text
        val oldSelStart = oldVal.selection.min.coerceIn(0, oldText.length)
        val oldSelEnd = oldVal.selection.max.coerceIn(oldSelStart, oldText.length)
        val rawMerged = if (
            !insertMode &&
            oldSelStart == oldSelEnd &&
            next.text.length > oldText.length &&
            next.selection.start > oldSelStart
        ) {
            val insertedCount = next.text.length - oldText.length
            val insertEnd = (oldSelStart + insertedCount).coerceAtMost(next.text.length)
            val insertedChars = next.text.substring(oldSelStart, insertEnd)
            val tailStart = (oldSelStart + insertedCount).coerceAtMost(oldText.length)
            oldText.substring(0, oldSelStart) + insertedChars + oldText.substring(tailStart)
        } else {
            next.text
        }
        val processedText = (if (field.isMonocase) rawMerged.uppercase() else rawMerged)
            .take(field.length)
        val clampedCaret = next.selection.start.coerceIn(0, processedText.length)
        val nextVal = next.copy(
            text = processedText,
            selection = TextRange(
                clampedCaret,
                next.selection.end.coerceIn(0, processedText.length)
            )
        )
        val textChanged = processedText != oldText
        if (textChanged) {
            pushUndoSnapshot(oldVal)
            textFieldValue = nextVal
            client.updateField(field.id, processedText, clampedCaret)
        } else {
            textFieldValue = nextVal
            client.updateFieldCaret(field.id, clampedCaret)
        }
    }

    fun copyActiveOrToggleBlock() {
        val f = activeField
        if (f != null && f.text.isNotEmpty() && !f.isNonDisplay) {
            val selStart = textFieldValue.selection.min.coerceIn(0, f.text.length)
            val selEnd = textFieldValue.selection.max.coerceIn(selStart, f.text.length)
            val toCopy = if (selEnd > selStart) f.text.substring(selStart, selEnd) else f.text.trimEnd()
            if (toCopy.isNotEmpty()) {
                clipboardManager.setText(AnnotatedString(toCopy))
                toastMessage = "✓ Disalin (${toCopy.length} kar)"
                return
            }
        }
        copyModeEnabled = !copyModeEnabled
    }

    fun cutActiveField() {
        val f = activeField ?: run {
            toastMessage = "Ketuk kolom input dulu untuk Cut"
            return
        }
        if (f.isNonDisplay) {
            toastMessage = "Cut dinonaktifkan pada kolom password"
            return
        }
        val cur = textFieldValue.text
        if (cur.isEmpty()) return
        val selStart = textFieldValue.selection.min.coerceIn(0, cur.length)
        val selEnd = textFieldValue.selection.max.coerceIn(selStart, cur.length)
        val cutStart = if (selEnd > selStart) selStart else 0
        val cutEnd = if (selEnd > selStart) selEnd else cur.length
        val cutText = cur.substring(cutStart, cutEnd)
        clipboardManager.setText(AnnotatedString(cutText))
        pushUndoSnapshot(textFieldValue)
        val remaining = cur.substring(0, cutStart) + cur.substring(cutEnd)
        val nextCaret = cutStart.coerceIn(0, remaining.length)
        textFieldValue = TextFieldValue(text = remaining, selection = TextRange(nextCaret))
        client.updateField(f.id, remaining, nextCaret)
        toastMessage = "✓ Cut (${cutText.length} kar)"
    }

    fun pasteIntoActiveField() {
        val f = activeField ?: run {
            toastMessage = "Ketuk kolom input dulu sebelum paste"
            return
        }
        val rawClip = clipboardManager.getText()?.text.orEmpty()
        if (rawClip.isEmpty()) {
            toastMessage = "Clipboard kosong"
            return
        }
        val sanitized = rawClip
            .replace("\r\n", " ")
            .replace('\n', ' ')
            .replace('\r', ' ')
            .let { if (f.isMonocase) it.uppercase() else it }
        val currentText = textFieldValue.text
        val start = textFieldValue.selection.min.coerceIn(0, currentText.length)
        val end = textFieldValue.selection.max.coerceIn(start, currentText.length)
        val merged = if (!insertMode && start == end) {
            val tailStart = (start + sanitized.length).coerceAtMost(currentText.length)
            currentText.substring(0, start) + sanitized + currentText.substring(tailStart)
        } else {
            currentText.substring(0, start) + sanitized + currentText.substring(end)
        }.take(f.length)
        val nextCaret = (start + sanitized.length).coerceIn(0, merged.length)
        pushUndoSnapshot(textFieldValue)
        textFieldValue = TextFieldValue(text = merged, selection = TextRange(nextCaret))
        client.updateField(f.id, merged, nextCaret)
        runCatching { activeInputFocus.requestFocus() }
        toastMessage = "✓ Paste (${if (insertMode) "INS" else "OVR"}) di K${start + 1}"
    }

    fun undoActiveField() {
        val f = activeField ?: return
        if (undoStack.isEmpty()) {
            toastMessage = "Tidak ada riwayat Undo"
            return
        }
        redoStack.add(textFieldValue)
        val restored = undoStack.removeAt(undoStack.lastIndex)
        val clampedText = restored.text.take(f.length)
        val clampedCaret = restored.selection.start.coerceIn(0, clampedText.length)
        textFieldValue = TextFieldValue(clampedText, TextRange(clampedCaret))
        client.updateField(f.id, clampedText, clampedCaret)
        toastMessage = "↺ Undo"
    }

    fun redoActiveField() {
        val f = activeField ?: return
        if (redoStack.isEmpty()) {
            toastMessage = "Tidak ada riwayat Redo"
            return
        }
        undoStack.add(textFieldValue)
        val restored = redoStack.removeAt(redoStack.lastIndex)
        val clampedText = restored.text.take(f.length)
        val clampedCaret = restored.selection.start.coerceIn(0, clampedText.length)
        textFieldValue = TextFieldValue(clampedText, TextRange(clampedCaret))
        client.updateField(f.id, clampedText, clampedCaret)
        toastMessage = "↻ Redo"
    }

    // Keep root focusable so external hardware keys (F1-F12, Enter, PgUp/PgDn, arrows)
    // work immediately even when cursor is outside an editable input field.
    var pendingInputFocusNonce by remember(activeSession.sessionId) { mutableIntStateOf(0) }
    LaunchedEffect(connectionState, activeField?.id, copyModeEnabled) {
        if (connectionState is ConnectionState.Connected && activeField == null && !copyModeEnabled) {
            runCatching { screenRootFocus.requestFocus() }
        }
    }
    LaunchedEffect(pendingInputFocusNonce, activeField?.id) {
        if (pendingInputFocusNonce > 0 && activeField != null) {
            runCatching { activeInputFocus.requestFocus() }
        }
    }

    val latestScreen by rememberUpdatedState(screen)
    val latestHasActiveField by rememberUpdatedState(activeField != null)
    val latestCopyMode by rememberUpdatedState(copyModeEnabled)
    val latestSeuEnabled by rememberUpdatedState(seuGuideEnabled)
    val latestKeypadVisible by rememberUpdatedState(keypadVisible)

    Scaffold(
        containerColor = TerminalBg,
        modifier = Modifier
            .focusRequester(screenRootFocus)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (connectionState !is ConnectionState.Connected) return@onPreviewKeyEvent false
                handleTn5250HardwareKey(
                    event = keyEvent,
                    client = client,
                    screen = latestScreen,
                    hasActiveField = latestHasActiveField,
                    copyModeEnabled = latestCopyMode,
                    onRequestInputFocus = { pendingInputFocusNonce++ },
                    onGridCursorTappedField = { gridTapNonce++ },
                    onToggleSeuGuide = {
                        val next = !latestSeuEnabled
                        seuGuideEnabled = next
                        selectedSeuRow = null
                        if (!next) seuPageCache.clear()
                    },
                    onToggleCopyMode = { copyModeEnabled = !latestCopyMode },
                    onToggleKeypad = { keypadVisible = !latestKeypadVisible },
                    onCopyWholeScreen = { copyWholeScreen() },
                    onPasteIntoField = { pasteIntoActiveField() },
                    onUndo = { undoActiveField() },
                    onRedo = { redoActiveField() },
                    onToggleInsertMode = {
                        insertMode = !insertMode
                        toastMessage = if (insertMode) "Mode: INSERT" else "Mode: OVERWRITE (OVR)"
                    }
                )
            },
        topBar = {
            Column(modifier = Modifier.background(TerminalBarBg)) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = profile.name,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier.testTag("terminal_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali ke Menu (Sesi Tetap Hidup)",
                                tint = PhosphorGreen
                            )
                        }
                    },
                    actions = {
                        // Optional SEU Block Guide Toggle (defaults to OFF)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 2.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (seuGuideEnabled) TerminalCyan.copy(alpha = 0.22f) else Color.Transparent
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (seuGuideEnabled) TerminalCyan else DimGreen.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    val next = !seuGuideEnabled
                                    seuGuideEnabled = next
                                    selectedSeuRow = null
                                    if (!next) seuPageCache.clear()
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("seu_guide_toggle")
                        ) {
                            Text(
                                text = if (seuGuideEnabled) "SEU: ON" else "SEU",
                                color = if (seuGuideEnabled) TerminalCyan else DimGreen,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (seuGuideEnabled) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp
                            )
                        }
                        // Hide / View entire bottom panel toggle (moved to top bar for clean full-screen mode)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 2.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (!keypadVisible) TerminalYellow.copy(alpha = 0.22f) else Color.Transparent
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (!keypadVisible) TerminalYellow else DimGreen.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { keypadVisible = !keypadVisible }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("toggle_keypad_btn")
                        ) {
                            Text(
                                text = if (keypadVisible) "HIDE" else "VIEW",
                                color = if (keypadVisible) DimGreen else TerminalYellow,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (!keypadVisible) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp
                            )
                        }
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
                            onClick = { client.connect() },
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

                // Multi-Tab Session Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TerminalBarBg)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sessions.forEach { entry ->
                        val entryState by entry.client.connectionState.collectAsStateWithLifecycle()
                        val isSelected = entry.sessionId == activeSession.sessionId
                        val dotColor = when (entryState) {
                            is ConnectionState.Connected -> PhosphorGreen
                            is ConnectionState.Error -> TerminalError
                            is ConnectionState.Connecting, is ConnectionState.Negotiating -> TerminalYellow
                            ConnectionState.Disconnected -> Color.Gray
                        }

                        Surface(
                            color = if (isSelected) ActiveTabBg else InactiveTabBg,
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) PhosphorGreen else DimGreen.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { onSelectTab(entry.sessionId) }
                                .testTag("session_tab_${entry.sessionId}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = entry.tabTitle,
                                    color = if (isSelected) TerminalWhite else DimGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                                IconButton(
                                    onClick = { onCloseTab(entry.sessionId) },
                                    modifier = Modifier.testTag("close_tab_${entry.sessionId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Tutup Sesi ${entry.tabTitle}",
                                        tint = if (isSelected) TerminalWhite else DimGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // + New Tab button (returns to Hosts while keeping all live tabs connected)
                    Surface(
                        onClick = onNewTab,
                        color = TerminalKeyBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .widthIn(min = 48.dp)
                            .testTag("new_session_tab_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Tambah Tab Sesi Baru",
                                tint = PhosphorGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            // Hide EVERYTHING at the bottom (status line, coordinates, input bar, edit bar, keypad)
            // when user taps HIDE in the top bar for pure full-screen terminal + external keyboard use.
            if (connectionState is ConnectionState.Connected && keypadVisible) {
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
                        // Optional SEU Block Guide match summary bar (only shown when toggled ON)
                        if (seuGuideEnabled && seuAnalysis != null) {
                            val summary = selectedSeuRow?.let { seuAnalysis.summaryForRow(it) }
                            val accent = summary?.first?.color ?: TerminalCyan
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (summary != null) {
                                        "SEU: ${summary.second}"
                                    } else {
                                        val modeNote = if (seuAnalysis.isSeuScreen) {
                                            "SEU (${seuAnalysis.totalCachedLines} baris di-cache)"
                                        } else {
                                            "SEU Mode"
                                        }
                                        "$modeNote • Ketuk baris IF / DOW / SELECT untuk sorot pasangan"
                                    },
                                    color = accent,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                if (summary != null) {
                                    Text(
                                        text = "×",
                                        color = accent,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { selectedSeuRow = null }
                                            .padding(horizontal = 6.dp)
                                    )
                                }
                            }
                        }

                        // Copy/Select mode banner or transient action notice
                        if (copyModeEnabled || toastMessage != null) {
                            val activeToast = toastMessage
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(TerminalYellow.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                    .border(1.dp, TerminalYellow.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = activeToast ?: "Mode Blok/Copy ON • Tahan & seret teks di layar",
                                    color = if (activeToast != null) PhosphorGreen else TerminalYellow,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (copyModeEnabled) {
                                    Text(
                                        text = "Salin Layar",
                                        color = Color.Black,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(TerminalYellow)
                                            .clickable { copyWholeScreen() }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                            .testTag("copy_all_screen_btn")
                                    )
                                    Text(
                                        text = "×",
                                        color = TerminalYellow,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { copyModeEnabled = false }
                                            .padding(horizontal = 6.dp)
                                    )
                                }
                            }
                        }

                        // OIA Status row + Edit actions bar (Copy / Cut / Paste / Undo / Redo / Ins / Blok)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val r = screen.cursorRow + 1
                            val c = screen.cursorCol + 1
                            val lockLabel = if (screen.isInputInhibited) "X WAIT" else "II READY"
                            Text(
                                text = "$lockLabel  ${"%02d".format(r)}/${"%03d".format(c)}  ${screen.rows}x${screen.cols}",
                                color = if (screen.isInputInhibited) TerminalYellow else TerminalCyan,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                            val mw = if (screen.messageWaiting) "MW  " else ""
                            val modeTag = if (insertMode) "INS" else "OVR"
                            val idxLabel = if (activeField != null) {
                                val idx = screen.inputFields.indexOfFirst { it.id == activeField.id } + 1
                                "FLD $idx/${screen.inputFields.size}  K${screen.activeCaretOffset + 1}/${activeField.length}  $modeTag"
                            } else {
                                "POS  $modeTag"
                            }
                            Text(
                                text = "$mw$idxLabel",
                                color = if (!insertMode || screen.messageWaiting) TerminalYellow else DimGreen,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }

                        // Compact Edit Actions row: Copy, Cut, Paste, Undo, Redo, Ins/Ovr, Blok
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            KeyChip(
                                label = "Copy",
                                tag = "edit_copy_btn",
                                accentColor = if (copyModeEnabled) TerminalYellow else null,
                                modifier = Modifier.weight(1f)
                            ) { copyActiveOrToggleBlock() }
                            KeyChip(
                                label = "Cut",
                                tag = "edit_cut_btn",
                                modifier = Modifier.weight(0.9f)
                            ) { cutActiveField() }
                            KeyChip(
                                label = "Paste",
                                tag = "edit_paste_btn",
                                accentColor = TerminalCyan,
                                modifier = Modifier.weight(1.05f)
                            ) { pasteIntoActiveField() }
                            KeyChip(
                                label = "Undo",
                                tag = "edit_undo_btn",
                                modifier = Modifier.weight(1f)
                            ) { undoActiveField() }
                            KeyChip(
                                label = "Redo",
                                tag = "edit_redo_btn",
                                modifier = Modifier.weight(1f)
                            ) { redoActiveField() }
                            KeyChip(
                                label = if (insertMode) "INS" else "OVR",
                                tag = "edit_insert_toggle",
                                accentColor = if (insertMode) null else TerminalYellow,
                                modifier = Modifier.weight(0.95f)
                            ) {
                                insertMode = !insertMode
                                toastMessage = if (insertMode) "Mode: INSERT" else "Mode: OVERWRITE (OVR)"
                            }
                            KeyChip(
                                label = if (copyModeEnabled) "Blok✓" else "Blok",
                                tag = "copy_mode_toggle",
                                accentColor = if (copyModeEnabled) TerminalYellow else null,
                                modifier = Modifier.weight(1f)
                            ) { copyModeEnabled = !copyModeEnabled }
                        }

                        if (screen.messageLine.isNotBlank()) {
                            Text(
                                text = screen.messageLine,
                                color = if (screen.isError) TerminalError else TerminalYellow,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                maxLines = 2
                            )
                        }

                        // Active 5250 Field Quick-Input Bar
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
                                    value = textFieldValue,
                                    onValueChange = { next ->
                                        applyFieldValueChange(next, activeField)
                                    },
                                    singleLine = true,
                                    enabled = true,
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
                                        onDone = { client.sendAid(Tn5250Client.AID_ENTER) }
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

                                IconButton(
                                    onClick = { pasteIntoActiveField() },
                                    modifier = Modifier.testTag("paste_active_field_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentPaste,
                                        contentDescription = "Paste dari Clipboard",
                                        tint = TerminalCyan
                                    )
                                }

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
                        } else {
                            // Cursor is placed on an exact screen coordinate outside input fields
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .background(InactiveTabBg, RoundedCornerShape(6.dp))
                                    .border(1.dp, TerminalCyan.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Kursor di Baris ${screen.cursorRow + 1}, Kolom ${screen.cursorCol + 1}",
                                    color = TerminalCyan,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                                if (screen.inputFields.isNotEmpty()) {
                                    TextButton(
                                        onClick = {
                                            client.tabField(1)
                                            runCatching { activeInputFocus.requestFocus() }
                                        }
                                    ) {
                                        Text(
                                            text = "Ke Input",
                                            color = PhosphorGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        // Multi-row keypad — collapsible via top-bar HIDE / VIEW or Alt+K
                        val activeFKeys = remember(showExtendedFn) {
                            if (!showExtendedFn) {
                                listOf(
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
                            } else {
                                listOf(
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
                            }
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val isWideTablet = maxWidth >= 680.dp
                            val fnToggleLabel = if (showExtendedFn) "F13-24 ⇄" else "F1-12 ⇄"
                            val fnToggleAccent = if (showExtendedFn) TerminalCyan else TerminalYellow

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                // Function keys bank (toggleable F1-12 / F13-24)
                                if (isWideTablet) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        KeyChip(
                                            label = fnToggleLabel,
                                            tag = "key_fn_toggle",
                                            accentColor = fnToggleAccent,
                                            modifier = Modifier.weight(1.45f)
                                        ) { showExtendedFn = !showExtendedFn }

                                        activeFKeys.forEach { (label, aid) ->
                                            KeyChip(
                                                label = label,
                                                tag = "aid_$label",
                                                accentColor = if (showExtendedFn) TerminalCyan else null,
                                                modifier = Modifier.weight(1f)
                                            ) { client.sendAid(aid) }
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        KeyChip(
                                            label = fnToggleLabel,
                                            tag = "key_fn_toggle",
                                            accentColor = fnToggleAccent,
                                            modifier = Modifier.weight(1.45f)
                                        ) { showExtendedFn = !showExtendedFn }

                                        activeFKeys.take(6).forEach { (label, aid) ->
                                            KeyChip(
                                                label = label,
                                                tag = "aid_$label",
                                                accentColor = if (showExtendedFn) TerminalCyan else null,
                                                modifier = Modifier.weight(1f)
                                            ) { client.sendAid(aid) }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        activeFKeys.drop(6).forEach { (label, aid) ->
                                            KeyChip(
                                                label = label,
                                                tag = "aid_$label",
                                                accentColor = if (showExtendedFn) TerminalCyan else null,
                                                modifier = Modifier.weight(1f)
                                            ) { client.sendAid(aid) }
                                        }
                                    }
                                }

                                // Navigation, editing, system keys + permanently pinned Enter on right
                                if (isWideTablet) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        KeyChip("Tab", "key_tab", modifier = Modifier.weight(1f)) {
                                            client.tabField(1)
                                            runCatching { activeInputFocus.requestFocus() }
                                        }
                                        KeyChip("▲", "key_prev", modifier = Modifier.weight(0.75f)) {
                                            client.tabField(-1)
                                            runCatching { activeInputFocus.requestFocus() }
                                        }
                                        KeyChip("▼", "key_next", modifier = Modifier.weight(0.75f)) {
                                            client.tabField(1)
                                            runCatching { activeInputFocus.requestFocus() }
                                        }
                                        KeyChip("PgUp", "aid_pgup", modifier = Modifier.weight(1f)) {
                                            client.sendAid(Tn5250Client.AID_PAGE_UP)
                                        }
                                        KeyChip("PgDn", "aid_pgdn", modifier = Modifier.weight(1f)) {
                                            client.sendAid(Tn5250Client.AID_PAGE_DOWN)
                                        }
                                        KeyChip("Clear", "key_clear_fld", modifier = Modifier.weight(1f)) {
                                            client.clearActiveField()
                                        }
                                        KeyChip("Reset", "key_reset", modifier = Modifier.weight(1f)) {
                                            client.resetError()
                                        }
                                        KeyChip("Help", "aid_help", modifier = Modifier.weight(1f)) {
                                            client.sendAid(Tn5250Client.AID_HELP)
                                        }
                                        KeyChip("ClrScr", "aid_clrscr", modifier = Modifier.weight(1.1f)) {
                                            client.sendAid(Tn5250Client.AID_CLEAR)
                                        }
                                        KeyChip("SysRq", "aid_sysreq", modifier = Modifier.weight(1.05f)) {
                                            client.sendAid(0x00, isSysReq = true)
                                        }
                                        KeyChip("Attn", "aid_attn", modifier = Modifier.weight(0.95f)) {
                                            client.sendAid(0x00, isAttn = true)
                                        }
                                        KeyChip(
                                            label = "Enter",
                                            tag = "aid_btn_enter",
                                            highlighted = true,
                                            modifier = Modifier.weight(1.45f)
                                        ) {
                                            client.sendAid(Tn5250Client.AID_ENTER)
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        KeyChip("Tab", "key_tab", modifier = Modifier.weight(1f)) {
                                            client.tabField(1)
                                            runCatching { activeInputFocus.requestFocus() }
                                        }
                                        KeyChip("▲", "key_prev", modifier = Modifier.weight(0.8f)) {
                                            client.tabField(-1)
                                            runCatching { activeInputFocus.requestFocus() }
                                        }
                                        KeyChip("▼", "key_next", modifier = Modifier.weight(0.8f)) {
                                            client.tabField(1)
                                            runCatching { activeInputFocus.requestFocus() }
                                        }
                                        KeyChip("PgUp", "aid_pgup", modifier = Modifier.weight(1f)) {
                                            client.sendAid(Tn5250Client.AID_PAGE_UP)
                                        }
                                        KeyChip("PgDn", "aid_pgdn", modifier = Modifier.weight(1f)) {
                                            client.sendAid(Tn5250Client.AID_PAGE_DOWN)
                                        }
                                        KeyChip("Clear", "key_clear_fld", modifier = Modifier.weight(1f)) {
                                            client.clearActiveField()
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        KeyChip("Reset", "key_reset", modifier = Modifier.weight(1f)) {
                                            client.resetError()
                                        }
                                        KeyChip("Help", "aid_help", modifier = Modifier.weight(0.95f)) {
                                            client.sendAid(Tn5250Client.AID_HELP)
                                        }
                                        KeyChip("ClrScr", "aid_clrscr", modifier = Modifier.weight(1.05f)) {
                                            client.sendAid(Tn5250Client.AID_CLEAR)
                                        }
                                        KeyChip("SysRq", "aid_sysreq", modifier = Modifier.weight(1.05f)) {
                                            client.sendAid(0x00, isSysReq = true)
                                        }
                                        KeyChip("Attn", "aid_attn", modifier = Modifier.weight(0.9f)) {
                                            client.sendAid(0x00, isAttn = true)
                                        }
                                        KeyChip(
                                            label = "Enter",
                                            tag = "aid_btn_enter",
                                            highlighted = true,
                                            modifier = Modifier.weight(1.45f)
                                        ) {
                                            client.sendAid(Tn5250Client.AID_ENTER)
                                        }
                                    }
                                }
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
                                onClick = { client.connect() },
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
                            onClick = { client.connect() },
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
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Invisible 1dp input sink when HIDE mode collapses the entire bottom panel,
                        // keeping native external Bluetooth/USB keyboard typing 100% functional
                        // with zero visible UI below the terminal screen.
                        if (!keypadVisible && activeField != null && !copyModeEnabled) {
                            BasicTextField(
                                value = textFieldValue,
                                onValueChange = { next -> applyFieldValueChange(next, activeField) },
                                singleLine = true,
                                modifier = Modifier
                                    .size(1.dp)
                                    .alpha(0f)
                                    .focusRequester(activeInputFocus)
                                    .testTag("hidden_hardware_input")
                            )
                        }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(vScroll)
                            .horizontalScroll(hScroll)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        val rowSlicesByRow = remember(screen.fields, screen.rows, screen.cols) {
                            computeFieldSlicesByRow(screen.inputFields, screen.rows, screen.cols)
                        }

                        if (copyModeEnabled) {
                            // Full drag-to-select & native Android copy mode (passwords masked)
                            val copyableText = remember(screen.lines, screen.lineAttrs, screen.fields, screen.rows, screen.cols) {
                                extractCopyableScreenText(screen)
                            }
                            SelectionContainer {
                                Text(
                                    text = copyableText.ifEmpty { " " },
                                    color = PhosphorGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    softWrap = false,
                                    modifier = Modifier.testTag("copyable_terminal_text")
                                )
                            }
                        } else {
                        val maxRailLevel = remember(seuAnalysis) {
                            seuAnalysis?.rowsByIndex?.values
                                ?.maxOfOrNull { rg -> rg.rails.maxOfOrNull { it.level } ?: -1 }
                                ?: -1
                        }
                        val railGutterDp = if (seuGuideEnabled && maxRailLevel >= 0) {
                            ((maxRailLevel.coerceAtMost(4) + 1) * 7 + 6).dp
                        } else {
                            0.dp
                        }

                        for (r in 0 until screen.rows) {
                            val rowText = screen.lines.getOrNull(r).orEmpty()
                            val rowAttrs = screen.lineAttrs.getOrNull(r)
                            val rowSlices = rowSlicesByRow[r].orEmpty()
                            val cursorColOnRow = if (screen.cursorRow == r) screen.cursorCol else -1
                            var layoutResult by remember(r) { mutableStateOf<TextLayoutResult?>(null) }

                            val rowGuide = if (seuGuideEnabled) seuAnalysis?.rowsByIndex?.get(r) else null
                            val selectedGroup = selectedGroupId?.let { seuAnalysis?.groupsById?.get(it) }
                            val isSelectedEndpoint = rowGuide != null && selectedGroup != null &&
                                rowGuide.rails.any {
                                    it.groupId == selectedGroup.id && (it.isOpen || it.isBranch || it.isClose)
                                }
                            val isInsideSelectedBlock = rowGuide != null && selectedGroup != null &&
                                rowGuide.rails.any { it.groupId == selectedGroup.id }

                            val annotated = remember(rowText, rowAttrs, rowSlices, activeField?.id, cursorColOnRow) {
                                build5250RowString(rowText, rowAttrs, rowSlices, activeField?.id, cursorColOnRow)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.drawBehind {
                                    if (isSelectedEndpoint && selectedGroup != null) {
                                        drawRect(color = selectedGroup.color.copy(alpha = 0.20f))
                                    } else if (isInsideSelectedBlock && selectedGroup != null) {
                                        drawRect(color = selectedGroup.color.copy(alpha = 0.07f))
                                    }
                                    if (rowGuide != null && rowGuide.rails.isNotEmpty()) {
                                        val stepPx = 7.dp.toPx()
                                        val railBaseX = 3.dp.toPx()
                                        val centerY = size.height / 2f
                                        for (seg in rowGuide.rails) {
                                            val clampedLvl = seg.level.coerceAtMost(4)
                                            val x = railBaseX + clampedLvl * stepPx
                                            val isSelectedRail = seg.groupId == selectedGroupId
                                            val stroke = if (isSelectedRail) 2.5.dp.toPx() else 1.5.dp.toPx()
                                            val lineColor = if (isSelectedRail) seg.color else seg.color.copy(alpha = 0.72f)
                                            when {
                                                seg.isOpen && seg.isClose -> {
                                                    drawLine(lineColor, Offset(x, centerY - 3.dp.toPx()), Offset(x, centerY + 3.dp.toPx()), stroke)
                                                }
                                                seg.isOpen -> {
                                                    drawLine(lineColor, Offset(x, centerY), Offset(x, size.height), stroke)
                                                    drawLine(lineColor, Offset(x, centerY), Offset(x + 4.dp.toPx(), centerY), stroke)
                                                }
                                                seg.isClose -> {
                                                    drawLine(lineColor, Offset(x, 0f), Offset(x, centerY), stroke)
                                                    drawLine(lineColor, Offset(x, centerY), Offset(x + 4.dp.toPx(), centerY), stroke)
                                                }
                                                seg.isBranch -> {
                                                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), stroke)
                                                    drawLine(lineColor, Offset(x, centerY), Offset(x + 4.dp.toPx(), centerY), stroke)
                                                }
                                                else -> {
                                                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), stroke)
                                                }
                                            }
                                        }
                                    }
                                }
                            ) {
                                if (railGutterDp > 0.dp) {
                                    Spacer(modifier = Modifier.width(railGutterDp))
                                }
                                Text(
                                    text = annotated,
                                    color = PhosphorGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    softWrap = false,
                                    maxLines = 1,
                                    onTextLayout = { layoutResult = it },
                                    modifier = Modifier.pointerInput(screen.cols, r, seuGuideEnabled) {
                                        detectTapGestures { offset ->
                                            val layout = layoutResult
                                            val col = if (layout != null && rowText.isNotEmpty()) {
                                                layout.getOffsetForPosition(offset).coerceIn(0, (screen.cols - 1).coerceAtLeast(0))
                                            } else {
                                                0
                                            }
                                            if (seuGuideEnabled) {
                                                val clickedGuide = currentSeuAnalysis?.rowsByIndex?.get(r)
                                                selectedSeuRow = if (clickedGuide?.primaryGroupId != null) r else null
                                            }
                                            val hitField = client.tapCell(r, col)
                                            if (hitField != null) {
                                                gridTapNonce++
                                                runCatching { activeInputFocus.requestFocus() }
                                            }
                                        }
                                    }
                                )
                                val badgeText = when {
                                    rowGuide?.offscreenMatchLabel != null -> rowGuide.offscreenMatchLabel
                                    rowGuide?.hasUnclosedHint == true -> "↳ terbuka"
                                    else -> null
                                }
                                if (badgeText != null && rowGuide != null) {
                                    val badgeColor = rowGuide.primaryGroupId?.let { seuAnalysis?.groupsById?.get(it)?.color }
                                        ?: TerminalYellow
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = badgeText,
                                        color = badgeColor,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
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
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "IBM TN5250 Mobile • © 2027 Hendrawan",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = DimGreen
                        )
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

internal data class RowFieldSlice(
    val field: Tn5250Field,
    val startCol: Int,
    val endCol: Int,
    val offsetInField: Int
)

internal fun computeFieldSlicesByRow(
    inputFields: List<Tn5250Field>,
    rows: Int,
    cols: Int
): Map<Int, List<RowFieldSlice>> {
    if (inputFields.isEmpty() || rows <= 0 || cols <= 0) return emptyMap()
    val total = rows * cols
    val map = HashMap<Int, MutableList<RowFieldSlice>>()
    for (f in inputFields) {
        var remaining = f.length
        var curPos = ((f.startPos % total) + total) % total
        var offsetInField = 0
        while (remaining > 0) {
            val r = curPos / cols
            val c = curPos % cols
            val take = minOf(remaining, cols - c)
            map.getOrPut(r) { mutableListOf() }.add(
                RowFieldSlice(
                    field = f,
                    startCol = c,
                    endCol = c + take,
                    offsetInField = offsetInField
                )
            )
            remaining -= take
            offsetInField += take
            curPos = (curPos + take) % total
        }
    }
    return map
}

private fun build5250RowString(
    rowText: String,
    rowAttrs: IntArray?,
    rowSlices: List<RowFieldSlice>,
    activeFieldId: Int?,
    cursorColOnRow: Int
): AnnotatedString = buildAnnotatedString {
    val len = rowText.length
    val chars = rowText.toCharArray()

    rowSlices.forEach { slice ->
        val f = slice.field
        if (f.isNonDisplay) {
            for (cIdx in slice.startCol until slice.endCol.coerceAtMost(len)) {
                val charIdxInField = slice.offsetInField + (cIdx - slice.startCol)
                chars[cIdx] = if (charIdxInField < f.text.length) '*' else ' '
            }
        }
    }

    append(String(chars))

    for (c in 0 until len) {
        val attr = rowAttrs?.getOrNull(c) ?: 0x20
        val color = colorFrom5250Attr(attr)
        val isReverse = (attr and 0x01) != 0
        val isUnderline = (attr and 0x04) != 0
        val isNonDisplay = (attr and 0x07) == 0x07
        if (isNonDisplay) {
            addStyle(
                style = SpanStyle(
                    color = Color.Transparent,
                    background = Color.Transparent
                ),
                start = c,
                end = c + 1
            )
        } else if (isReverse || isUnderline || color != PhosphorGreen) {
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

    rowSlices.forEach { slice ->
        val start = slice.startCol.coerceIn(0, len)
        val end = slice.endCol.coerceIn(start, len)
        if (end > start) {
            val isActive = slice.field.id == activeFieldId
            addStyle(
                style = SpanStyle(
                    color = if (isActive) TerminalWhite else TerminalWhite,
                    background = if (isActive) Color(0xFF155C2D) else ActiveFieldBg,
                    textDecoration = TextDecoration.Underline
                ),
                start = start,
                end = end
            )
        }
    }

    // Draw unmistakable block cursor at the exact (cursorRow, cursorCol) cell
    if (cursorColOnRow in 0 until len) {
        val insideActiveField = rowSlices.any { slice ->
            slice.field.id == activeFieldId && cursorColOnRow in slice.startCol until slice.endCol
        }
        addStyle(
            style = SpanStyle(
                color = Color.Black,
                background = if (insideActiveField) PhosphorGreen else TerminalCyan,
                fontWeight = FontWeight.Bold
            ),
            start = cursorColOnRow,
            end = cursorColOnRow + 1
        )
    }
}

private fun colorFrom5250Attr(attr: Int): Color {
    return when (attr and 0x3F) {
        0x20, 0x21, 0x24, 0x25 -> PhosphorGreen
        0x22, 0x23, 0x26 -> TerminalWhite
        0x28, 0x29, 0x2C, 0x2D -> TerminalError
        0x30, 0x31, 0x34, 0x35 -> TerminalCyan
        0x32, 0x33, 0x36 -> TerminalYellow
        0x38, 0x39, 0x3C, 0x3D -> Color(0xFFFF80AB)
        0x3A, 0x3B, 0x3E -> Color(0xFF82B1FF)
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
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentColor: Color? = null,
    onClick: () -> Unit
) {
    val bgColor = when {
        highlighted -> PhosphorGreen
        accentColor != null -> accentColor.copy(alpha = 0.16f)
        else -> TerminalKeyBg
    }
    val fgColor = when {
        highlighted -> Color.Black
        accentColor != null -> accentColor
        else -> PhosphorGreen
    }
    val borderStroke = when {
        highlighted -> null
        accentColor != null -> androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
        else -> androidx.compose.foundation.BorderStroke(0.5.dp, DimGreen.copy(alpha = 0.25f))
    }

    Surface(
        onClick = onClick,
        color = bgColor,
        shape = RoundedCornerShape(6.dp),
        border = borderStroke,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                color = fgColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (highlighted || accentColor != null) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
