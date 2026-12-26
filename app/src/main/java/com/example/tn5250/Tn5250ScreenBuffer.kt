package com.example.tn5250

data class Tn5250Field(
    val id: Int,
    val startPos: Int, // 0-based linear cell index of first character in field
    val length: Int,
    val row: Int,      // 0-based row
    val col: Int,      // 0-based col
    val ffw0: Int,
    val ffw1: Int,
    val attribute: Int,
    val text: String,
    val modified: Boolean = false
) {
    val isBypass: Boolean get() = (ffw0 and 0x20) != 0
    val isModifiedDataTag: Boolean get() = (ffw1 and 0x08) != 0 || modified
    val isNonDisplay: Boolean get() = (attribute and 0x07) == 0x07
    val isNumericOnly: Boolean get() = (ffw0 and 0x07) in 2..3
    val isMonocase: Boolean get() = (ffw1 and 0x20) != 0
    val hasUnderline: Boolean get() = (attribute and 0x04) != 0
}

data class ScreenSnapshot(
    val rows: Int = 24,
    val cols: Int = 80,
    val lines: List<String> = List(24) { " ".repeat(80) },
    val lineAttrs: List<IntArray> = List(24) { IntArray(80) { 0x20 } },
    val fields: List<Tn5250Field> = emptyList(),
    val cursorRow: Int = 0,
    val cursorCol: Int = 0,
    val activeFieldId: Int? = null,
    val activeCaretOffset: Int = 0,
    val messageLine: String = "",
    val isError: Boolean = false,
    val isInputInhibited: Boolean = false,
    val messageWaiting: Boolean = false,
    val revision: Long = 0L
) {
    val inputFields: List<Tn5250Field> get() = fields.filter { !it.isBypass }
}

class Tn5250ScreenBuffer(
    initialRows: Int = 24,
    initialCols: Int = 80
) {
    var rows: Int = initialRows
        private set
    var cols: Int = initialCols
        private set

    private var chars = CharArray(rows * cols) { ' ' }
    private var attrs = IntArray(rows * cols) { 0x20 }
    private var fields = mutableListOf<Tn5250Field>()
    private var nextFieldId = 1

    var cursorPos: Int = 0
        private set
    var writePos: Int = 0
        private set
    var currentAttr: Int = 0x20
        private set
    var errorRow: Int = rows - 1
    var messageLine: String = ""
    var isError: Boolean = false
    var isInputInhibited: Boolean = false
    var messageWaiting: Boolean = false
    private var revision: Long = 0L

    fun resizeAndClear(newRows: Int, newCols: Int) {
        rows = newRows
        cols = newCols
        chars = CharArray(rows * cols) { ' ' }
        attrs = IntArray(rows * cols) { 0x20 }
        fields.clear()
        cursorPos = 0
        writePos = 0
        currentAttr = 0x20
        errorRow = rows - 1
        messageLine = ""
        isError = false
    }

    fun clearFormatTable() {
        fields.clear()
    }

    fun setWriteAddress(row1Based: Int, col1Based: Int) {
        val r = (row1Based - 1).coerceIn(0, rows - 1)
        val c = (col1Based - 1).coerceIn(0, cols - 1)
        writePos = r * cols + c
    }

    fun setCursorAddress(row1Based: Int, col1Based: Int) {
        val r = (row1Based - 1).coerceIn(0, rows - 1)
        val c = (col1Based - 1).coerceIn(0, cols - 1)
        cursorPos = r * cols + c
    }

    fun setCursorLinear(pos: Int) {
        val total = rows * cols
        cursorPos = ((pos % total) + total) % total
    }

    fun writeChar(ch: Char, attr: Int = currentAttr) {
        if (chars.isEmpty()) return
        val idx = wrapPos(writePos)
        chars[idx] = ch
        attrs[idx] = attr
        writePos = wrapPos(idx + 1)
    }

    fun writeAttributeByte(attrByte: Int) {
        currentAttr = attrByte
        val idx = wrapPos(writePos)
        // Attribute byte occupies 1 display column as a blank separator cell
        chars[idx] = ' '
        attrs[idx] = attrByte
        writePos = wrapPos(idx + 1)
    }

    fun repeatToAddress(targetRow1Based: Int, targetCol1Based: Int, ch: Char) {
        val r = (targetRow1Based - 1).coerceIn(0, rows - 1)
        val c = (targetCol1Based - 1).coerceIn(0, cols - 1)
        val target = r * cols + c
        val total = rows * cols
        var guard = 0
        while (guard++ <= total) {
            val cur = wrapPos(writePos)
            chars[cur] = ch
            attrs[cur] = currentAttr
            writePos = wrapPos(cur + 1)
            if (cur == target) break
        }
    }

    fun eraseToAddress(targetRow1Based: Int, targetCol1Based: Int, eraseAll: Boolean) {
        val r = (targetRow1Based - 1).coerceIn(0, rows - 1)
        val c = (targetCol1Based - 1).coerceIn(0, cols - 1)
        val target = r * cols + c
        val total = rows * cols
        var guard = 0
        while (guard++ <= total) {
            val cur = wrapPos(writePos)
            if (eraseAll) {
                chars[cur] = ' '
                attrs[cur] = 0x20
            }
            writePos = wrapPos(cur + 1)
            if (cur == target) break
        }
    }

    fun addField(ffw0: Int, ffw1: Int, attrByte: Int, length: Int) {
        // SF attribute occupies current writePos; field data starts at writePos + 1
        val attrPos = wrapPos(writePos)
        chars[attrPos] = ' '
        attrs[attrPos] = attrByte
        val fieldStart = wrapPos(attrPos + 1)
        val safeLen = length.coerceIn(1, rows * cols)
        val r = fieldStart / cols
        val c = fieldStart % cols

        val field = Tn5250Field(
            id = nextFieldId++,
            startPos = fieldStart,
            length = safeLen,
            row = r,
            col = c,
            ffw0 = ffw0,
            ffw1 = ffw1,
            attribute = attrByte,
            text = "",
            modified = (ffw1 and 0x08) != 0
        )
        // Replace any overlapping field starting at same address
        fields.removeAll { it.startPos == fieldStart }
        fields.add(field)

        writePos = fieldStart
        currentAttr = attrByte
    }

    /**
     * After a WTD completes, extract each input field's initial text from the screen chars buffer
     * and trim trailing blanks/nulls so Android TextFields edit cleanly.
     */
    fun syncFieldTextsFromBuffer() {
        for (i in fields.indices) {
            val f = fields[i]
            val sb = StringBuilder(f.length)
            for (k in 0 until f.length) {
                val p = wrapPos(f.startPos + k)
                sb.append(chars[p])
            }
            val initialText = sb.toString().trimEnd(' ', '\u0000')
            fields[i] = f.copy(text = initialText)
        }
        // Sort fields in screen reading order (top-left to bottom-right)
        fields.sortBy { it.startPos }
    }

    fun offsetInField(field: Tn5250Field, pos: Int = cursorPos): Int {
        val total = rows * cols
        val normPos = ((pos % total) + total) % total
        val normStart = ((field.startPos % total) + total) % total
        val diff = (normPos - normStart + total) % total
        return diff.coerceIn(0, (field.length - 1).coerceAtLeast(0))
    }

    /**
     * Pads the field's text with spaces up to [targetOffset] so typing starts at that exact
     * column without forcing the user to press Space manually. Does NOT flip `modified` until
     * the user actually changes a character.
     */
    fun padFieldForCaret(fieldId: Int, targetOffset: Int) {
        val idx = fields.indexOfFirst { it.id == fieldId }
        if (idx < 0) return
        val field = fields[idx]
        if (field.isBypass) return
        val safeOffset = targetOffset.coerceIn(0, field.length)
        if (field.text.length < safeOffset) {
            val padded = field.text.padEnd(safeOffset, ' ')
            fields[idx] = field.copy(text = padded)
        }
    }

    fun updateFieldText(fieldId: Int, newText: String, caretOffset: Int? = null): Boolean {
        val idx = fields.indexOfFirst { it.id == fieldId }
        if (idx < 0) return false
        val field = fields[idx]
        if (field.isBypass) return false
        val clamped = newText.take(field.length)
        val updated = field.copy(text = clamped, modified = true)
        fields[idx] = updated
        // Mirror into raw screen buffer as well
        for (k in 0 until field.length) {
            val p = wrapPos(field.startPos + k)
            chars[p] = if (k < clamped.length) clamped[k] else ' '
        }
        if (caretOffset != null) {
            val safeCaret = caretOffset.coerceIn(0, (field.length - 1).coerceAtLeast(0))
            cursorPos = wrapPos(field.startPos + safeCaret)
        }
        return true
    }

    fun setCursorInField(fieldId: Int, caretOffset: Int): Boolean {
        val field = fields.firstOrNull { it.id == fieldId && !it.isBypass } ?: return false
        val safeCaret = caretOffset.coerceIn(0, (field.length - 1).coerceAtLeast(0))
        cursorPos = wrapPos(field.startPos + safeCaret)
        return true
    }

    fun getFields(): List<Tn5250Field> = fields.toList()

    fun fieldAtLinearPos(pos: Int): Tn5250Field? {
        val total = rows * cols
        val target = ((pos % total) + total) % total
        return fields.firstOrNull { f ->
            if (f.isBypass) return@firstOrNull false
            val end = f.startPos + f.length
            if (end <= total) {
                target >= f.startPos && target < end
            } else {
                // Handle fields that wrap past end of screen buffer
                target >= f.startPos || target < (end % total)
            }
        }
    }

    fun getFieldAtCursor(): Tn5250Field? = fieldAtLinearPos(cursorPos)

    fun setCursorAtCell(row0Based: Int, col0Based: Int): Tn5250Field? {
        val r = row0Based.coerceIn(0, rows - 1)
        val c = col0Based.coerceIn(0, cols - 1)
        cursorPos = r * cols + c
        return fieldAtLinearPos(cursorPos)
    }

    fun getFirstInputField(): Tn5250Field? = fields.firstOrNull { !it.isBypass }

    fun getInputFieldByDelta(currentFieldId: Int?, delta: Int): Tn5250Field? {
        val inputs = fields.filter { !it.isBypass }
        if (inputs.isEmpty()) return null
        val curIdx = if (currentFieldId != null) {
            inputs.indexOfFirst { it.id == currentFieldId }
        } else {
            inputs.indexOfFirst { cursorPos >= it.startPos && cursorPos < it.startPos + it.length }
        }
        val nextIdx = if (curIdx < 0) 0 else (curIdx + delta + inputs.size) % inputs.size
        val target = inputs[nextIdx]
        cursorPos = target.startPos
        return target
    }

    fun setActiveField(fieldId: Int): Tn5250Field? {
        val target = fields.firstOrNull { it.id == fieldId && !it.isBypass } ?: return null
        cursorPos = target.startPos
        return target
    }

    fun resetError() {
        isError = false
        messageLine = ""
        isInputInhibited = false
    }

    fun snapshot(activeFieldId: Int? = getFieldAtCursor()?.id): ScreenSnapshot {
        revision++
        val lineList = ArrayList<String>(rows)
        val attrList = ArrayList<IntArray>(rows)
        for (r in 0 until rows) {
            val start = r * cols
            lineList.add(String(chars, start, cols))
            attrList.add(attrs.copyOfRange(start, start + cols))
        }
        val active = activeFieldId?.let { id -> fields.firstOrNull { it.id == id && !it.isBypass } }
        val caretOffset = if (active != null) offsetInField(active, cursorPos) else 0
        return ScreenSnapshot(
            rows = rows,
            cols = cols,
            lines = lineList,
            lineAttrs = attrList,
            fields = fields.toList(),
            cursorRow = cursorPos / cols,
            cursorCol = cursorPos % cols,
            activeFieldId = activeFieldId,
            activeCaretOffset = caretOffset,
            messageLine = messageLine,
            isError = isError,
            isInputInhibited = isInputInhibited,
            messageWaiting = messageWaiting,
            revision = revision
        )
    }

    private fun wrapPos(pos: Int): Int {
        val total = rows * cols
        return ((pos % total) + total) % total
    }
}
