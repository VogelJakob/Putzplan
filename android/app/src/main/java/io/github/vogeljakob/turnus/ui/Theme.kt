package io.github.vogeljakob.turnus.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Farbpalette der App. Muss zu res/values/colors.xml passen, damit das
// Homescreen-Widget dieselben Ampelfarben zeigt wie die Liste.
val AppBg = Color(0xFF14161A)
val CardBg = Color(0xFF1C1F25)
val CardBgAlt = Color(0xFF232730)
val BorderTint = Color(0xFF2A2E37)
val TextMain = Color(0xFFE8E6E1)
val TextDim = Color(0xFF8B8F98)
val StatusGreen = Color(0xFF4CAF7D)
val StatusYellow = Color(0xFFE0A93E)
val StatusRed = Color(0xFFE0574B)
val Accent = Color(0xFF6C93C7)
val OnAccent = Color(0xFF0F1216)

private val TurnusColors = darkColorScheme(
    primary = Accent,
    onPrimary = OnAccent,
    secondary = CardBgAlt,
    onSecondary = TextMain,
    background = AppBg,
    onBackground = TextMain,
    surface = CardBg,
    onSurface = TextMain,
    surfaceVariant = CardBgAlt,
    onSurfaceVariant = TextDim,
    outline = BorderTint,
    error = StatusRed,
    onError = OnAccent,
)

@Composable
fun TurnusTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TurnusColors, content = content)
}
