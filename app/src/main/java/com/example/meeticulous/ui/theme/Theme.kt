package com.example.meeticulous.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = BlushPetal,
    onPrimary = MidnightLagoon,
    secondary = SageLeaf,
    onSecondary = MidnightLagoon,
    tertiary = MistySky,
    onTertiary = MidnightLagoon,
    background = MidnightLagoon,
    onBackground = VanillaCream,
    surface = MidnightLagoon,
    onSurface = VanillaCream
)

private val LightColorScheme = lightColorScheme(
    primary = Rosewood,
    onPrimary = VanillaCream,
    primaryContainer = BlushPetal,
    onPrimaryContainer = MidnightLagoon,
    secondary = SageLeaf,
    onSecondary = MidnightLagoon,
    tertiary = MistySky,
    onTertiary = MidnightLagoon,
    background = VanillaBlush,
    onBackground = MidnightLagoon,
    surface = VanillaBlush,
    onSurface = MidnightLagoon,
    surfaceVariant = BlushPetal,
    onSurfaceVariant = MidnightLagoon,
    outline = Rosewood
)

@Composable
fun MeeticulousTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Dynamic color removed so the palette shows on every device.
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}