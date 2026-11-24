package com.example.meeticulous.ui.user

/**
 * Text-editing helpers for the announcement composer: bold, bullets and numbering.
 *
 * Announcements are stored as plain text with three light conventions:
 *   **bold**        bold
 *   • item / - item bulleted line  (a "- " or "* " typed by hand counts too)
 *   1. item         numbered line
 * These helpers are plain Kotlin (no Compose) so they are easy to unit test.
 */

/** Text plus selection. [start] and [end] are cursor offsets and are equal when nothing is selected. */
data class EditState(val text: String, val start: Int, val end: Int = start)

private val BULLET = Regex("^[ \\t]*[•\\-*]\\s+")
private val NUMBERED = Regex("^[ \\t]*\\d+[.)]\\s+")
private val LIST_PREFIX = Regex("^[ \\t]*(?:[•\\-*]\\s+|\\d+[.)]\\s+)")
private val BOLD = Regex("\\*\\*(.+?)\\*\\*")
private val WHOLE_BOLD = Regex("^\\*\\*(.+)\\*\\*$")

// ── Bold ────────────────────────────────────────────────────────────────────────────────────

/** Bold on/off for the selection. With no selection, toggles the word the cursor is in or opens an empty pair. */
fun toggleBold(s: EditState): EditState {
    val t = s.text
    val lo = minOf(s.start, s.end)
    val hi = maxOf(s.start, s.end)

    if (lo == hi) {
        // Cursor inside bold text: take the markers off.
        BOLD.findAll(t).firstOrNull { lo >= it.range.first && lo <= it.range.last + 1 }?.let { m ->
            val inner = m.groupValues[1]
            val newText = t.substring(0, m.range.first) + inner + t.substring(m.range.last + 1)
            val cursor = (lo - 2).coerceIn(m.range.first, m.range.first + inner.length)
            return EditState(newText, cursor)
        }
        // Otherwise open an empty pair and put the cursor between the markers.
        return EditState(t.substring(0, lo) + "****" + t.substring(lo), lo + 2)
    }

    // The markers sit just outside the selection: remove them.
    if (lo >= 2 && t.startsWith("**", lo - 2) && t.startsWith("**", hi)) {
        return EditState(t.substring(0, lo - 2) + t.substring(lo, hi) + t.substring(hi + 2), lo - 2, hi - 2)
    }

    val lines = t.substring(lo, hi).split("\n")
    val filled = lines.filter { it.isNotBlank() }
    if (filled.isEmpty()) return s
    val allBold = filled.all { boldInner(it) != null }
    val result = lines.joinToString("\n") { line ->
        when {
            line.isBlank() -> line
            allBold -> unwrapLine(line)
            boldInner(line) != null -> line
            else -> wrapLine(line)
        }
    }
    return EditState(t.substring(0, lo) + result + t.substring(hi), lo, lo + result.length)
}

/** The text inside a line that is one whole bold span (ignoring a list marker), else null. */
private fun boldInner(line: String): String? {
    val body = line.trim().replaceFirst(LIST_PREFIX, "").trim()
    val inner = WHOLE_BOLD.matchEntire(body)?.groupValues?.get(1) ?: return null
    return inner.takeIf { !it.contains("**") }
}

private fun wrapLine(line: String): String {
    val lead = line.takeWhile { it.isWhitespace() }
    val rest = line.substring(lead.length)
    val prefix = LIST_PREFIX.find(rest)?.value ?: ""
    val body = rest.substring(prefix.length)
    if (body.isBlank()) return line
    val core = body.trimEnd()
    return lead + prefix + "**" + core + "**" + body.substring(core.length)
}

private fun unwrapLine(line: String): String {
    val lead = line.takeWhile { it.isWhitespace() }
    val rest = line.substring(lead.length)
    val prefix = LIST_PREFIX.find(rest)?.value ?: ""
    val body = rest.substring(prefix.length)
    val core = body.trimEnd()
    val inner = WHOLE_BOLD.matchEntire(core)?.groupValues?.get(1) ?: return line
    return lead + prefix + inner + body.substring(core.length)
}

// ── Lists ───────────────────────────────────────────────────────────────────────────────────

fun toggleBullets(s: EditState): EditState = toggleList(s, numbered = false)

fun toggleNumbers(s: EditState): EditState = toggleList(s, numbered = true)

enum class ListKind { NONE, BULLET, NUMBERED }

/** What the selected line(s) currently are: all bulleted, all numbered, or plain. */
fun listKindAt(s: EditState): ListKind {
    val (_, lines) = selectedLines(s)
    val single = lines.size == 1
    val targets = lines.filter { single || it.isNotBlank() }
    return when {
        targets.isEmpty() -> ListKind.NONE
        targets.all { BULLET.containsMatchIn(it) } -> ListKind.BULLET
        targets.all { NUMBERED.containsMatchIn(it) } -> ListKind.NUMBERED
        else -> ListKind.NONE
    }
}

/** One list button: plain -> bullets -> numbers -> plain again. */
fun cycleList(s: EditState): EditState = when (listKindAt(s)) {
    ListKind.NONE -> toggleBullets(s)
    ListKind.BULLET -> toggleNumbers(s)
    ListKind.NUMBERED -> toggleNumbers(s)
}

/** Start offset of the first selected line, and the selected lines (a trailing newline in the selection is ignored). */
private fun selectedLines(s: EditState): Pair<Int, List<String>> {
    val t = s.text
    val lo = minOf(s.start, s.end)
    val hi = maxOf(s.start, s.end)
    val h = if (hi > lo && t[hi - 1] == '\n') hi - 1 else hi
    val blockStart = t.lastIndexOf('\n', lo - 1) + 1
    val blockEnd = t.indexOf('\n', h).let { if (it == -1) t.length else it }
    return blockStart to t.substring(blockStart, blockEnd).split("\n")
}

/** Turns the selected lines into a list, or back into plain lines if they already are that list. */
private fun toggleList(s: EditState, numbered: Boolean): EditState {
    val t = s.text
    val lo = minOf(s.start, s.end)
    val hi = maxOf(s.start, s.end)
    // A selection that ends right after a newline does not include the next line.
    val (blockStart, lines) = selectedLines(s)
    val blockEnd = blockStart + lines.sumOf { it.length } + lines.size - 1
    val single = lines.size == 1
    val marker = if (numbered) NUMBERED else BULLET
    val targets = lines.filter { single || it.isNotBlank() }
    val allOn = targets.isNotEmpty() && targets.all { marker.containsMatchIn(it) }

    var n = 0
    val out = lines.map { line ->
        if (!single && line.isBlank()) line
        else {
            val body = line.replaceFirst(LIST_PREFIX, "")
            if (allOn) body else { n++; (if (numbered) "$n. " else "• ") + body }
        }
    }
    val joined = out.joinToString("\n")
    val newText = t.substring(0, blockStart) + joined + t.substring(blockEnd)

    // Just a cursor on one line: keep it at the same spot in the text. Otherwise select the changed lines.
    if (single && lo == hi) {
        val delta = joined.length - lines[0].length
        return EditState(newText, (lo + delta).coerceIn(blockStart, blockStart + joined.length))
    }
    return EditState(newText, blockStart, blockStart + joined.length)
}

/**
 * Enter pressed with the cursor in a list line. [s] is the text and cursor as they were *before* the
 * new line is added. Returns the text with the new line already in it: a new "• " or next number, or,
 * on an empty list line, the marker removed so the list ends. Returns null when the cursor is not in a
 * list line (let the keyboard add a plain new line).
 */
fun enterInList(s: EditState): EditState? {
    if (s.start != s.end) return null
    val t = s.text
    val c = s.start
    if (c < 0 || c > t.length) return null
    val lineStart = t.lastIndexOf('\n', c - 1) + 1
    val lineEnd = t.indexOf('\n', c).let { if (it == -1) t.length else it }
    val line = t.substring(lineStart, lineEnd)

    val bullet = BULLET.find(line)
    val number = NUMBERED.find(line)
    val marker = bullet ?: number ?: return null
    if (c < lineStart + marker.value.length) return null          // cursor is inside the marker itself
    val content = line.substring(marker.value.length)

    if (content.isBlank()) {
        // Enter on an empty list line ends the list.
        return EditState(t.substring(0, lineStart) + t.substring(lineEnd), lineStart)
    }
    val next = if (bullet != null) "• "
    else "${marker.value.filter { it.isDigit() }.toInt() + 1}. "
    val insert = "\n" + next
    return EditState(t.substring(0, c) + insert + t.substring(c), c + insert.length)
}

/**
 * For keyboards that deliver Enter as a plain text change: if [new] is [oldText] with a newline just
 * typed at the cursor, continue the list as [enterInList] does. Returns null when nothing special applies.
 * (A few characters of difference are allowed because a keyboard may autocorrect the last word as it
 * sends Enter.)
 */
fun continueList(oldText: String, new: EditState): EditState? {
    val c = new.start
    if (new.start != new.end || c < 1 || new.text[c - 1] != '\n') return null
    if (new.text.length - oldText.length !in 1..3) return null
    return enterInList(EditState(new.text.removeRange(c - 1, c), c - 1))
}