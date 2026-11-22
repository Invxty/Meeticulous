package com.example.meeticulous.ui.user

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.example.meeticulous.ui.theme.JournalPalette

private val BOLD_SPAN = Regex("\\*\\*(.+?)\\*\\*")
private val BULLET_LINE = Regex("[ \\t]*[•\\-*]\\s+(.*)")
private val NUMBER_LINE = Regex("[ \\t]*(\\d+)[.)]\\s+(.*)")

/**
 * Turns a stored announcement message into styled text: **bold** becomes bold (markers hidden) and
 * bullet / numbered lines get a hanging indent so wrapped lines line up under the text.
 *
 * Use this anywhere an announcement message is shown, e.g. `Text(formatAnnouncement(a.message))`,
 * including the attendee alerts screen.
 */
fun formatAnnouncement(text: String): AnnotatedString = buildAnnotatedString {
    val plain = mutableListOf<String>()

    fun flushPlain() {
        if (plain.isEmpty()) return
        val joined = plain.joinToString("\n")
        plain.clear()
        withStyle(ParagraphStyle()) { appendInline(joined) }
    }

    text.lines().forEach { line ->
        val bullet = BULLET_LINE.matchEntire(line)
        val number = NUMBER_LINE.matchEntire(line)
        when {
            bullet != null -> {
                flushPlain()
                withStyle(ParagraphStyle(textIndent = TextIndent(firstLine = 0.sp, restLine = 10.sp))) {
                    append("• ")
                    appendInline(bullet.groupValues[1])
                }
            }
            number != null -> {
                flushPlain()
                withStyle(ParagraphStyle(textIndent = TextIndent(firstLine = 0.sp, restLine = 15.sp))) {
                    append(number.groupValues[1] + ". ")
                    appendInline(number.groupValues[2])
                }
            }
            else -> plain += line
        }
    }
    flushPlain()
}

private fun AnnotatedString.Builder.appendInline(s: String) {
    var last = 0
    BOLD_SPAN.findAll(s).forEach { m ->
        append(s.substring(last, m.range.first))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[1]) }
        last = m.range.last + 1
    }
    append(s.substring(last))
}

/**
 * Live preview inside the composer's text field: the text between ** ** shows bold and the markers
 * fade to [markerColor]. The text itself is unchanged, so cursor positions map one to one.
 */
class AnnouncementVisualTransformation(private val markerColor: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val styled = buildAnnotatedString {
            append(raw)
            BOLD_SPAN.findAll(raw).forEach { m ->
                val first = m.range.first
                val last = m.range.last
                addStyle(SpanStyle(color = markerColor), first, first + 2)
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), first + 2, last - 1)
                addStyle(SpanStyle(color = markerColor), last - 1, last + 1)
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

/**
 * The announcement title is stored as "Event · Program". Shows the event name and the program name in
 * two different colors so they read as two things. A title without " · " is just the event color.
 * Change the defaults here to recolor the titles everywhere.
 */
fun announcementTitle(
    title: String,
    eventColor: Color = JournalPalette.Title,
    programColor: Color = Color(0xFF2D3A47)
): AnnotatedString = buildAnnotatedString {
    val parts = title.split(" · ", limit = 2)
    withStyle(SpanStyle(color = eventColor)) { append(parts[0]) }
    if (parts.size == 2) {
        withStyle(SpanStyle(color = programColor)) { append(" · " + parts[1]) }
    }
}