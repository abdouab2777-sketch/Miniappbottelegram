package com.yakoub.smartengine.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF0A0D12)
val Panel = Color(0xFF121821)
val PanelRaised = Color(0xFF1A2430)
val Lime = Color(0xFFB7F36B)
val Mint = Color(0xFF66E3C4)
val Muted = Color(0xFF94A2B1)
val Coral = Color(0xFFFF806E)

private val DarkColors = darkColorScheme(
    primary = Lime, secondary = Mint, background = Ink, surface = Panel,
    surfaceVariant = PanelRaised, onPrimary = Ink, onBackground = Color(0xFFF3F6F8),
    onSurface = Color(0xFFF3F6F8), onSurfaceVariant = Muted, error = Coral
)
private val LightColors = lightColorScheme(primary = Color(0xFF3F6900), secondary = Color(0xFF006C58))

@Composable
fun YakoubTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else DarkColors, content = content)
}
