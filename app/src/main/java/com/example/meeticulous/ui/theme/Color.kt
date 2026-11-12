package com.example.meeticulous.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

/**
 * Pastel "NewJeans core" palette for the Program Flow, Dashboard and top bar.
 * Each tone is a light -> deep pair; screens use `soft` / `mid` blends so surfaces stay pastel.
 */
class JournalTone(val light: Color, val deep: Color) {
    /** Pastel fill used for large surfaces. */
    val soft: Color get() = lerp(light, deep, 0.28f)

    /** Slightly stronger fill used for selected states and stickers. */
    val mid: Color get() = lerp(light, deep, 0.50f)

    /** Top-to-bottom pastel gradient for cards and folder tabs. */
    val cardBrush: Brush get() = Brush.verticalGradient(listOf(light, soft))
}

object JournalPalette {
    // Reference palette: Back in Black #16131F, Mountain Heather #F0D9E4, Decanting #C1A0AC,
    // Funkie Friday #4A3F4B, Moonscape #806C79.
    val Ink = Color(0xFF16131F)       // Back in Black: main text
    val InkSoft = Color(0xFF4A3F4B)   // Funkie Friday: secondary text, "ongoing" / "added" fills
    val Accent = Color(0xFF806C79)    // Moonscape: clash warnings, remove icon
    val Cream = Color(0xFFFBF1F5)     // Mountain Heather lightened: paper (the palette has no white)

    /** My Program, actions. */
    val Rose = JournalTone(light = Color(0xFFF0D9E4), deep = Color(0xFFC1A0AC))

    /** Full Program, upcoming, announcements. */
    val Plum = JournalTone(light = Color(0xFFF0D9E4), deep = Color(0xFF806C79))

    /** Ongoing, "happening now". */
    val Mauve = JournalTone(light = Color(0xFFC1A0AC), deep = Color(0xFF806C79))

    /** Neutral: completed, dates, notices, event card. */
    val Blush = JournalTone(light = Cream, deep = Color(0xFFC1A0AC))
}