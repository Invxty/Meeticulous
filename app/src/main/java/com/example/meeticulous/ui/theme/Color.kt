package com.example.meeticulous.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp

// Reference palette
val VanillaCream = Color(0xFFFFF7E6)
val BlushPetal = Color(0xFFF7C8D3)
val Rosewood = Color(0xFFB46A72)
val SageLeaf = Color(0xFFA8B58A)
val MistySky = Color(0xFFA9B7C6)
val MidnightLagoon = Color(0xFF2D3A47)

// Derived shades
val VanillaBlush = lerp(VanillaCream, BlushPetal, 0.15f) // screen background: vanilla with a hint of blush
val SageDeep = lerp(SageLeaf, MidnightLagoon, 0.5f)       // readable sage for secondary text
val SageTint = Color(0xFFE5E3CA)                          // folder fill (sage)
val MistyTint = Color(0xFFD0D7E0)                         // folder fill (misty sky)
val BlushTint = Color(0xFFF9D6D9)                         // folder fill / buttons (blush)

/** Flat tone: one solid fill for surfaces, one accent for borders and icons. */
class JournalTone(val fill: Color, val accent: Color) {
    val light: Color get() = fill
    val soft: Color get() = fill
    val mid: Color get() = fill
    val deep: Color get() = accent
    val cardBrush: Brush get() = SolidColor(fill)
}

object JournalPalette {
    val Ink = MidnightLagoon        // body text
    val InkSoft = SageDeep          // dates, venues, secondary text
    val Title = Rosewood            // headings and titles
    val Accent = Rosewood           // warnings, badges, pushpin
    val Cream = VanillaBlush        // screen background
    val Card = VanillaCream         // cards inside folders

    /** My Program, actions. */
    val Rose = JournalTone(fill = BlushTint, accent = Rosewood)

    /** Up next, announcements. */
    val Plum = JournalTone(fill = MistyTint, accent = MistySky)

    /** Your events, ongoing. */
    val Mauve = JournalTone(fill = SageTint, accent = SageLeaf)

    /** Neutral: completed, dates, notices. */
    val Blush = JournalTone(fill = VanillaCream, accent = Rosewood)
}