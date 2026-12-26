package com.example.ui.terminal

import androidx.compose.ui.graphics.Color

enum class SeuRole { OPEN, BRANCH, CLOSE }

enum class SeuFamily { IF, LOOP, SELECT, MONITOR, SUBR, PROC, GENERIC }

data class SeuDirective(
    val keyword: String,
    val role: SeuRole,
    val family: SeuFamily
)

data class SeuBlockGroup(
    val id: Int,
    val family: SeuFamily,
    val keyword: String,
    val level: Int,
    val openKey: String,
    val branchKeys: List<Pair<String, String>> = emptyList(), // (seqKey, keyword)
    val closeKey: String? = null,
    val closeKeyword: String? = null,
    val openVisibleRow: Int? = null,
    val closeVisibleRow: Int? = null
) {
    val color: Color
        get() = SeuGuideColors[level % SeuGuideColors.size]
}

data class SeuRailSegment(
    val level: Int,
    val color: Color,
    val isOpen: Boolean = false,
    val isBranch: Boolean = false,
    val isClose: Boolean = false,
    val groupId: Int
)

data class SeuRowGuide(
    val rowIndex: Int,
    val seqKey: String?,
    val rails: List<SeuRailSegment>,
    val primaryGroupId: Int?,
    val hasUnclosedHint: Boolean = false,
    val offscreenMatchLabel: String? = null
)

data class SeuGuideAnalysis(
    val isSeuScreen: Boolean,
    val totalCachedLines: Int,
    val visibleBlockCount: Int,
    val groupsById: Map<Int, SeuBlockGroup>,
    val rowsByIndex: Map<Int, SeuRowGuide>
) {
    fun summaryForRow(rowIndex: Int): Pair<SeuBlockGroup, String>? {
        val rowGuide = rowsByIndex[rowIndex] ?: return null
        val groupId = rowGuide.primaryGroupId ?: return null
        val group = groupsById[groupId] ?: return null
        val parts = mutableListOf<String>()
        parts += "${group.keyword} ${group.openKey}"
        for ((bKey, bKw) in group.branchKeys.take(2)) {
            parts += "$bKw $bKey"
        }
        if (group.branchKeys.size > 2) {
            parts += "+${group.branchKeys.size - 2}"
        }
        if (group.closeKey != null) {
            val closeKw = group.closeKeyword ?: "END"
            val offscreen = if (group.closeVisibleRow == null) " ↓" else ""
            parts += "$closeKw ${group.closeKey}$offscreen"
        } else {
            parts += "BELUM TERTUTUP (scroll ↓)"
        }
        return group to parts.joinToString(" ↔ ")
    }
}

val SeuGuideColors = listOf(
    Color(0xFF4DE8FF), // Cyan
    Color(0xFFFFD54F), // Amber
    Color(0xFFFF77E9), // Magenta
    Color(0xFF9CFF57), // Lime
    Color(0xFFFF9E64)  // Coral
)

private val SEU_SEQ_REGEX = Regex("""^\s*(\d{4}\.\d{2})\s(.*)$""")
private val NON_WORD_SPLIT_REGEX = Regex("""[\s();,]+""")

private val RPG_FIXED_OPEN_IF = setOf("IFEQ", "IFNE", "IFGT", "IFLT", "IFGE", "IFLE")
private val RPG_FIXED_OPEN_LOOP = setOf(
    "DOWEQ", "DOWNE", "DOWGT", "DOWLT", "DOWGE", "DOWLE",
    "DOUEQ", "DOUNE", "DOUGT", "DOULT", "DOUGE", "DOULE"
)
private val RPG_FIXED_WHEN = setOf("WHENEQ", "WHENNE", "WHENGT", "WHENLT", "WHENGE", "WHENLE")

/**
 * Per-session cache of SEU source lines keyed by 6-digit sequence number (e.g. "0003.00")
 * so IF/ELSE/ENDIF pairs remain linked even after PgUp/PgDn scrolling.
 */
class SeuPageCache {
    private var currentHeaderKey: String? = null
    private val linesBySeq = sortedMapOf<String, String>()

    fun clear() {
        currentHeaderKey = null
        linesBySeq.clear()
    }

    fun analyze(screenLines: List<String>): SeuGuideAnalysis {
        if (screenLines.isEmpty()) {
            return SeuGuideAnalysis(false, 0, 0, emptyMap(), emptyMap())
        }

        val detectedHeader = extractSeuHeaderKey(screenLines)
        val visibleSeqEntries = mutableListOf<Pair<Int, Pair<String, String>>>()

        screenLines.forEachIndexed { rowIdx, raw ->
            val match = SEU_SEQ_REGEX.matchEntire(raw)
            if (match != null) {
                val seq = match.groupValues[1]
                val code = match.groupValues[2]
                visibleSeqEntries += rowIdx to (seq to code)
            }
        }

        val isSeuScreen = detectedHeader != null || visibleSeqEntries.size >= 2

        if (isSeuScreen) {
            if (detectedHeader != null && detectedHeader != currentHeaderKey) {
                linesBySeq.clear()
                currentHeaderKey = detectedHeader
            }
            for ((_, pair) in visibleSeqEntries) {
                linesBySeq[pair.first] = pair.second
            }
        }

        // Build ordered source list: use cached sequence lines on SEU screens,
        // or fallback to visible screen rows if user turned SEU Guide ON manually elsewhere.
        data class SourceLine(
            val key: String,
            val code: String,
            val visibleRow: Int?
        )

        val visibleRowBySeq = visibleSeqEntries.associate { (row, pair) -> pair.first to row }

        val orderedLines: List<SourceLine> = if (isSeuScreen && linesBySeq.isNotEmpty()) {
            linesBySeq.map { (seq, code) ->
                SourceLine(key = seq, code = code, visibleRow = visibleRowBySeq[seq])
            }
        } else {
            screenLines.mapIndexed { rowIdx, raw ->
                SourceLine(key = "R%02d".format(rowIdx + 1), code = raw, visibleRow = rowIdx)
            }
        }

        // Stack-based block matching across RPGLE (free & fixed), CL/CLLE, and COBOL/SQL
        data class OpenFrame(
            val groupId: Int,
            val family: SeuFamily,
            val keyword: String,
            val level: Int,
            val openKey: String,
            val openVisibleRow: Int?,
            val branches: MutableList<Pair<String, String>> = mutableListOf(),
            val startIndex: Int
        )

        val stack = mutableListOf<OpenFrame>()
        val completedGroups = mutableListOf<Pair<OpenFrame, Pair<String, String>?>>() // frame to (closeKey, closeKw)
        val groupById = mutableMapOf<Int, SeuBlockGroup>()
        val startIndexByGroup = mutableMapOf<Int, Int>()
        val endIndexByGroup = mutableMapOf<Int, Int>()
        val branchIndicesByGroup = mutableMapOf<Int, MutableSet<Int>>()
        val visibleRowByKey = mutableMapOf<String, Int>()
        val seqKeyByRow = mutableMapOf<Int, String>()
        var nextGroupId = 1

        orderedLines.forEachIndexed { idx, line ->
            line.visibleRow?.let {
                visibleRowByKey[line.key] = it
                seqKeyByRow[it] = line.key
            }

            val dir = detectSeuDirective(line.code, isSeuLine = isSeuScreen) ?: return@forEachIndexed
            when (dir.role) {
                SeuRole.OPEN -> {
                    val id = nextGroupId++
                    val frame = OpenFrame(
                        groupId = id,
                        family = dir.family,
                        keyword = dir.keyword,
                        level = stack.size,
                        openKey = line.key,
                        openVisibleRow = line.visibleRow,
                        startIndex = idx
                    )
                    stack.add(frame)
                    startIndexByGroup[id] = idx
                    branchIndicesByGroup[id] = mutableSetOf()
                }

                SeuRole.BRANCH -> {
                    val matchIdx = stack.indexOfLast {
                        it.family == dir.family ||
                            (dir.family == SeuFamily.IF && it.family == SeuFamily.IF) ||
                            (dir.family == SeuFamily.SELECT && it.family == SeuFamily.SELECT) ||
                            (dir.family == SeuFamily.MONITOR && it.family == SeuFamily.MONITOR)
                    }
                    if (matchIdx >= 0) {
                        val frame = stack[matchIdx]
                        frame.branches.add(line.key to dir.keyword)
                        branchIndicesByGroup[frame.groupId]?.add(idx)
                    }
                }

                SeuRole.CLOSE -> {
                    val matchIdx = if (dir.family == SeuFamily.GENERIC) {
                        stack.lastIndex
                    } else {
                        stack.indexOfLast { it.family == dir.family }.takeIf { it >= 0 }
                            ?: if (dir.keyword == "ENDDO") stack.indexOfLast { it.family == SeuFamily.IF || it.family == SeuFamily.LOOP } else -1
                    }
                    if (matchIdx >= 0) {
                        // Pop any unclosed inner frames cleanly
                        while (stack.lastIndex > matchIdx) {
                            val orphan = stack.removeAt(stack.lastIndex)
                            completedGroups += orphan to null
                            endIndexByGroup[orphan.groupId] = idx - 1
                        }
                        val frame = stack.removeAt(stack.lastIndex)
                        completedGroups += frame to (line.key to dir.keyword)
                        endIndexByGroup[frame.groupId] = idx
                    }
                }
            }
        }

        // Remaining unclosed blocks extend to end of known buffer
        val lastIdx = (orderedLines.size - 1).coerceAtLeast(0)
        for (frame in stack) {
            completedGroups += frame to null
            endIndexByGroup[frame.groupId] = lastIdx
        }

        for ((frame, closePair) in completedGroups) {
            groupById[frame.groupId] = SeuBlockGroup(
                id = frame.groupId,
                family = frame.family,
                keyword = frame.keyword,
                level = frame.level,
                openKey = frame.openKey,
                branchKeys = frame.branches.toList(),
                closeKey = closePair?.first,
                closeKeyword = closePair?.second,
                openVisibleRow = frame.openVisibleRow,
                closeVisibleRow = closePair?.first?.let { visibleRowByKey[it] }
            )
        }

        // Map each visible row to active vertical rails and primary group
        val rowsByIndex = mutableMapOf<Int, SeuRowGuide>()
        var visibleBlockCount = 0

        orderedLines.forEachIndexed { idx, line ->
            val r = line.visibleRow ?: return@forEachIndexed
            val rails = mutableListOf<SeuRailSegment>()
            var primaryGroupId: Int? = null
            var unclosedHint = false
            var offscreenLabel: String? = null

            for ((_, group) in groupById) {
                val startIdx = startIndexByGroup[group.id] ?: continue
                val endIdx = endIndexByGroup[group.id] ?: continue
                if (idx !in startIdx..endIdx) continue

                val isOpen = idx == startIdx
                val isBranch = branchIndicesByGroup[group.id]?.contains(idx) == true
                val isClose = idx == endIdx && group.closeKey != null

                rails += SeuRailSegment(
                    level = group.level,
                    color = group.color,
                    isOpen = isOpen,
                    isBranch = isBranch,
                    isClose = isClose,
                    groupId = group.id
                )

                if (isOpen || isBranch || isClose) {
                    if (primaryGroupId == null || group.level >= (groupById[primaryGroupId]?.level ?: -1)) {
                        primaryGroupId = group.id
                    }
                    if (isOpen) {
                        visibleBlockCount++
                        if (group.closeKey == null) {
                            unclosedHint = true
                        } else if (group.closeVisibleRow == null) {
                            offscreenLabel = "↳ ${group.closeKeyword ?: "END"} ${group.closeKey}"
                        }
                    } else if (isClose && group.openVisibleRow == null) {
                        offscreenLabel = "↰ ${group.keyword} ${group.openKey}"
                    }
                }
            }

            // Fallback primary group: innermost rail covering this line
            if (primaryGroupId == null && rails.isNotEmpty()) {
                primaryGroupId = rails.maxByOrNull { it.level }?.groupId
            }

            if (rails.isNotEmpty() || line.key.isNotEmpty()) {
                rowsByIndex[r] = SeuRowGuide(
                    rowIndex = r,
                    seqKey = seqKeyByRow[r],
                    rails = rails.sortedBy { it.level },
                    primaryGroupId = primaryGroupId,
                    hasUnclosedHint = unclosedHint,
                    offscreenMatchLabel = offscreenLabel
                )
            }
        }

        return SeuGuideAnalysis(
            isSeuScreen = isSeuScreen,
            totalCachedLines = if (isSeuScreen) linesBySeq.size else orderedLines.size,
            visibleBlockCount = visibleBlockCount,
            groupsById = groupById,
            rowsByIndex = rowsByIndex
        )
    }
}

private fun extractSeuHeaderKey(lines: List<String>): String? {
    val firstTwo = lines.take(2).joinToString(" ").trim()
    val looksLikeSeu = firstTwo.contains("Columns", ignoreCase = true) &&
        (firstTwo.contains("Edit", ignoreCase = true) ||
            firstTwo.contains("Browse", ignoreCase = true) ||
            firstTwo.contains("SEU", ignoreCase = true))
    if (!looksLikeSeu) return null
    // Strip cursor/column counters so scrolling horizontally doesn't reset the cache
    return firstTwo.replace(Regex("""\d+"""), "#")
}

internal fun detectSeuDirective(rawCode: String, isSeuLine: Boolean): SeuDirective? {
    // Strip trailing inline // comments for RPGLE free-format
    val withoutSlashComment = rawCode.substringBefore("//")
    val trimmed = withoutSlashComment.trim()
    if (trimmed.isEmpty()) return null

    // Ignore pure comment lines: /*...*/, *, --
    if (trimmed.startsWith("/*") || trimmed.startsWith("*") || trimmed.startsWith("--")) {
        return null
    }
    // RPG fixed-format comment marker at column 7 (rough heuristic when sequence was stripped)
    if (isSeuLine && rawCode.length >= 7 && rawCode[6] == '*') {
        return null
    }

    val upper = trimmed.uppercase()
    val tokens = upper.split(NON_WORD_SPLIT_REGEX).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return null

    // Skip SEU prompt / header noise lines
    if (tokens[0].startsWith("SEU==>") || tokens[0] == "FMT" || tokens[0] == "COLUMNS" ||
        tokens[0] == "F3=EXIT" || tokens[0] == "BOTTOM" || tokens[0] == "TOP"
    ) {
        return null
    }

    // 1. Free-format / CL / COBOL primary leading keyword (possibly preceded by a CL label like "LOOP:")
    val firstIdx = if (tokens[0].endsWith(":") && tokens.size > 1) 1 else 0
    val lead = tokens[firstIdx]

    when (lead) {
        // CL / CLLE special forms: "IF COND(...) THEN(DO)" opens a DO block; single-line IF doesn't
        "IF" -> {
            val isClSingleLine = upper.contains("COND(") && !upper.contains("THEN(DO") && !upper.endsWith("DO")
            if (!isClSingleLine) return SeuDirective("IF", SeuRole.OPEN, SeuFamily.IF)
        }
        "ELSEIF", "ELSE-IF" -> return SeuDirective("ELSEIF", SeuRole.BRANCH, SeuFamily.IF)
        "ELSE" -> {
            // In CL: "ELSE CMD(DO)" is a branch inside an IF/DO block
            return SeuDirective("ELSE", SeuRole.BRANCH, SeuFamily.IF)
        }
        "ENDIF", "END-IF" -> return SeuDirective(lead, SeuRole.CLOSE, SeuFamily.IF)

        "DOW", "DOU", "FOR", "DOFOR", "DOWHILE", "DOUNTIL" ->
            return SeuDirective(lead, SeuRole.OPEN, SeuFamily.LOOP)
        "ENDDO", "ENDFOR", "END-DO", "END-FOR" ->
            return SeuDirective(lead, SeuRole.CLOSE, SeuFamily.LOOP)

        "SELECT", "EVALUATE" -> return SeuDirective(lead, SeuRole.OPEN, SeuFamily.SELECT)
        "WHEN" -> return SeuDirective("WHEN", SeuRole.BRANCH, SeuFamily.SELECT)
        "OTHER", "OTHERWISE" -> return SeuDirective(lead, SeuRole.BRANCH, SeuFamily.SELECT)
        "ENDSL", "ENDSELECT", "END-SELECT", "END-EVALUATE" ->
            return SeuDirective(lead, SeuRole.CLOSE, SeuFamily.SELECT)

        "MONITOR" -> return SeuDirective("MONITOR", SeuRole.OPEN, SeuFamily.MONITOR)
        "ON-ERROR" -> return SeuDirective("ON-ERROR", SeuRole.BRANCH, SeuFamily.MONITOR)
        "ENDMON" -> return SeuDirective("ENDMON", SeuRole.CLOSE, SeuFamily.MONITOR)

        "BEGSR" -> return SeuDirective("BEGSR", SeuRole.OPEN, SeuFamily.SUBR)
        "ENDSR" -> return SeuDirective("ENDSR", SeuRole.CLOSE, SeuFamily.SUBR)

        "DCL-PROC" -> return SeuDirective("DCL-PROC", SeuRole.OPEN, SeuFamily.PROC)
        "END-PROC" -> return SeuDirective("END-PROC", SeuRole.CLOSE, SeuFamily.PROC)
    }

    // 2. RPG fixed-format C-spec check (lines starting with 'C' after sequence number)
    val isCSpec = lead == "C" || lead.startsWith("C") && lead.length == 1
    if (isCSpec && tokens.size >= 2) {
        for (tok in tokens.drop(1)) {
            when {
                tok in RPG_FIXED_OPEN_IF || tok == "IF" ->
                    return SeuDirective(tok, SeuRole.OPEN, SeuFamily.IF)
                tok == "ELSEIF" || tok == "ELSE" ->
                    return SeuDirective(tok, SeuRole.BRANCH, SeuFamily.IF)
                tok == "ENDIF" ->
                    return SeuDirective("ENDIF", SeuRole.CLOSE, SeuFamily.IF)
                tok in RPG_FIXED_OPEN_LOOP || tok == "DO" || tok == "DOW" || tok == "DOU" || tok == "FOR" ->
                    return SeuDirective(tok, SeuRole.OPEN, SeuFamily.LOOP)
                tok == "ENDDO" || tok == "ENDFOR" ->
                    return SeuDirective(tok, SeuRole.CLOSE, SeuFamily.LOOP)
                tok == "SELECT" ->
                    return SeuDirective("SELECT", SeuRole.OPEN, SeuFamily.SELECT)
                tok in RPG_FIXED_WHEN || tok == "WHEN" || tok == "OTHER" ->
                    return SeuDirective(tok, SeuRole.BRANCH, SeuFamily.SELECT)
                tok == "ENDSL" ->
                    return SeuDirective("ENDSL", SeuRole.CLOSE, SeuFamily.SELECT)
                tok == "BEGSR" ->
                    return SeuDirective("BEGSR", SeuRole.OPEN, SeuFamily.SUBR)
                tok == "ENDSR" ->
                    return SeuDirective("ENDSR", SeuRole.CLOSE, SeuFamily.SUBR)
                tok == "END" ->
                    return SeuDirective("END", SeuRole.CLOSE, SeuFamily.GENERIC)
            }
        }
    }

    return null
}
