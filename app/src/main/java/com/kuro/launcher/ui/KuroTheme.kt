package com.kuro.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object KuroPalette {
    val ObsidianBlack = Color(0xFF000000)
    val WashiWhite = Color(0xFFF4F0E8)
    val AshMuted = Color(0xFF8A8780)
    val AshDim = Color(0xFF55534E)
    val InkHairline = Color(0xFF1F1E1C)
    val DialogSurface = Color(0xFF0E0E0D)
}

private val KuroDarkScheme = darkColorScheme(
    primary = KuroPalette.WashiWhite,
    onPrimary = KuroPalette.ObsidianBlack,
    background = KuroPalette.ObsidianBlack,
    onBackground = KuroPalette.WashiWhite,
    surface = KuroPalette.DialogSurface,
    onSurface = KuroPalette.WashiWhite
)

@Composable
fun KuroTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KuroDarkScheme,
        content = content
    )
}
