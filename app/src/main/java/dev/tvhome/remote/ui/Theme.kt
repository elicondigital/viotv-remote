package dev.tvhome.remote.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Night = Color(0xFF07090F)
val Panel = Color(0xFF101624)
val PanelAlt = Color(0xFF172033)
val Line = Color(0xFF2A3A55)
val Ice = Color(0xFF3DDCFF)
val Mint = Color(0xFF7CFFCB)
val TextPrimary = Color(0xFFE8F7FF)
val TextMuted = Color(0xFF93A4BD)
val Danger = Color(0xFFFF6B81)
val Warn = Color(0xFFFFC857)

private val scheme = darkColorScheme(
    primary = Ice,
    secondary = Mint,
    background = Night,
    surface = Panel,
    onPrimary = Night,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    error = Danger,
)

@Composable
fun VioTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
