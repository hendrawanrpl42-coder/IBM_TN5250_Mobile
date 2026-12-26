package com.example.ui.terminal

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.example.tn5250.ScreenSnapshot
import com.example.tn5250.Tn5250Client

/**
 * Pure key-event mapper for external Bluetooth/USB keyboards connected to IBM TN5250 Mobile.
 * Returns `true` when the key event has been consumed by the 5250 terminal layer.
 */
internal fun handleTn5250HardwareKey(
    event: KeyEvent,
    client: Tn5250Client,
    screen: ScreenSnapshot,
    hasActiveField: Boolean,
    copyModeEnabled: Boolean,
    onRequestInputFocus: () -> Unit,
    onGridCursorTappedField: () -> Unit,
    onToggleSeuGuide: () -> Unit,
    onToggleCopyMode: () -> Unit,
    onToggleKeypad: () -> Unit,
    onCopyWholeScreen: () -> Unit,
    onPasteIntoField: () -> Unit = {},
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onToggleInsertMode: () -> Unit = {}
): Boolean {
    // Only act on KeyDown so hardware presses never fire twice
    if (event.type != KeyEventType.KeyDown) return false

    val shift = event.isShiftPressed
    val ctrl = event.isCtrlPressed
    val alt = event.isAltPressed
    val key = event.key

    // Power shortcuts (Alt + key)
    if (alt && !ctrl) {
        when (key) {
            Key.S -> {
                onToggleSeuGuide()
                return true
            }
            Key.C -> {
                onToggleCopyMode()
                return true
            }
            Key.K -> {
                onToggleKeypad()
                return true
            }
            Key.V -> {
                onPasteIntoField()
                return true
            }
        }
    }

    // Ctrl shortcuts
    if (ctrl) {
        when (key) {
            Key.R -> {
                client.resetError()
                return true
            }
            Key.Z -> {
                if (shift) onRedo() else onUndo()
                return true
            }
            Key.Y -> {
                onRedo()
                return true
            }
            Key.C -> {
                if (shift) {
                    onCopyWholeScreen()
                    return true
                }
                // Let native Ctrl+C pass through to SelectionContainer or active BasicTextField
                return false
            }
            // Let Ctrl+A, Ctrl+V, Ctrl+X pass through natively
            else -> return false
        }
    }

    // When Copy/Select mode is ON, let arrows/selection keys pass through cleanly
    if (copyModeEnabled && key != Key.Escape) {
        return false
    }

    // Function keys: F1–F12, and Shift + F1–F12 => F13–F24
    val fnAid = mapFunctionKeyToAid(key, shift)
    if (fnAid != null) {
        client.sendAid(fnAid)
        return true
    }

    return when (key) {
        Key.Enter, Key.NumPadEnter -> {
            client.sendAid(Tn5250Client.AID_ENTER)
            true
        }

        Key.Insert -> {
            onToggleInsertMode()
            true
        }

        Key.PageUp -> {
            client.sendAid(Tn5250Client.AID_PAGE_UP)
            true
        }

        Key.PageDown -> {
            client.sendAid(Tn5250Client.AID_PAGE_DOWN)
            true
        }

        Key.Tab -> {
            client.tabField(if (shift) -1 else 1)
            onRequestInputFocus()
            true
        }

        Key.Escape -> {
            when {
                copyModeEnabled -> onToggleCopyMode()
                shift -> client.sendAid(0x00, isSysReq = true)
                screen.isInputInhibited || screen.isError -> client.resetError()
                else -> client.sendAid(0x00, isAttn = true)
            }
            true
        }

        Key.DirectionUp -> {
            if (hasActiveField) {
                client.tabField(-1)
                onRequestInputFocus()
            } else {
                val targetRow = (screen.cursorRow - 1).coerceIn(0, (screen.rows - 1).coerceAtLeast(0))
                val hit = client.tapCell(targetRow, screen.cursorCol)
                if (hit != null) {
                    onGridCursorTappedField()
                    onRequestInputFocus()
                }
            }
            true
        }

        Key.DirectionDown -> {
            if (hasActiveField) {
                client.tabField(1)
                onRequestInputFocus()
            } else {
                val targetRow = (screen.cursorRow + 1).coerceIn(0, (screen.rows - 1).coerceAtLeast(0))
                val hit = client.tapCell(targetRow, screen.cursorCol)
                if (hit != null) {
                    onGridCursorTappedField()
                    onRequestInputFocus()
                }
            }
            true
        }

        Key.DirectionLeft -> {
            // Preserve native caret movement when typing inside active input field
            if (hasActiveField) return false
            val targetCol = (screen.cursorCol - 1).coerceIn(0, (screen.cols - 1).coerceAtLeast(0))
            val hit = client.tapCell(screen.cursorRow, targetCol)
            if (hit != null) {
                onGridCursorTappedField()
                onRequestInputFocus()
            }
            true
        }

        Key.DirectionRight -> {
            // Preserve native caret movement when typing inside active input field
            if (hasActiveField) return false
            val targetCol = (screen.cursorCol + 1).coerceIn(0, (screen.cols - 1).coerceAtLeast(0))
            val hit = client.tapCell(screen.cursorRow, targetCol)
            if (hit != null) {
                onGridCursorTappedField()
                onRequestInputFocus()
            }
            true
        }

        else -> false
    }
}

private fun mapFunctionKeyToAid(key: Key, shift: Boolean): Int? {
    return when (key) {
        Key.F1 -> if (shift) Tn5250Client.AID_F13 else Tn5250Client.AID_F1
        Key.F2 -> if (shift) Tn5250Client.AID_F14 else Tn5250Client.AID_F2
        Key.F3 -> if (shift) Tn5250Client.AID_F15 else Tn5250Client.AID_F3
        Key.F4 -> if (shift) Tn5250Client.AID_F16 else Tn5250Client.AID_F4
        Key.F5 -> if (shift) Tn5250Client.AID_F17 else Tn5250Client.AID_F5
        Key.F6 -> if (shift) Tn5250Client.AID_F18 else Tn5250Client.AID_F6
        Key.F7 -> if (shift) Tn5250Client.AID_F19 else Tn5250Client.AID_F7
        Key.F8 -> if (shift) Tn5250Client.AID_F20 else Tn5250Client.AID_F8
        Key.F9 -> if (shift) Tn5250Client.AID_F21 else Tn5250Client.AID_F9
        Key.F10 -> if (shift) Tn5250Client.AID_F22 else Tn5250Client.AID_F10
        Key.F11 -> if (shift) Tn5250Client.AID_F23 else Tn5250Client.AID_F11
        Key.F12 -> if (shift) Tn5250Client.AID_F24 else Tn5250Client.AID_F12
        else -> null
    }
}

/**
 * Extracts copy-safe plain text from the current 5250 screen buffer.
 * Masks any non-display attributes or password input fields so secrets are never copied.
 */
internal fun extractCopyableScreenText(screen: ScreenSnapshot): String {
    if (screen.lines.isEmpty()) return ""
    val slicesByRow = computeFieldSlicesByRow(screen.inputFields, screen.rows, screen.cols)
    val resultLines = mutableListOf<String>()
    for (r in 0 until screen.rows) {
        val raw = screen.lines.getOrNull(r).orEmpty()
        val attrs = screen.lineAttrs.getOrNull(r)
        val chars = raw.toCharArray()
        for (c in chars.indices) {
            val attr = attrs?.getOrNull(c) ?: 0x20
            val isNonDisplay = (attr and 0x07) == 0x07
            if (isNonDisplay) chars[c] = ' '
        }
        slicesByRow[r].orEmpty().forEach { slice ->
            if (slice.field.isNonDisplay) {
                for (c in slice.startCol until slice.endCol.coerceAtMost(chars.size)) {
                    chars[c] = ' '
                }
            }
        }
        resultLines += String(chars).trimEnd()
    }
    while (resultLines.isNotEmpty() && resultLines.last().isEmpty()) {
        resultLines.removeAt(resultLines.lastIndex)
    }
    return resultLines.joinToString("\n")
}
