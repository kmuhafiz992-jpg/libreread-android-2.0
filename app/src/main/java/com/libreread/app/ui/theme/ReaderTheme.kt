package com.libreread.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.libreread.app.data.ReaderThemeMode

data class ReaderPalette(
    val background: Color,
    val surface: Color,
    val text: Color,
    val secondaryText: Color,
    val accent: Color,
    val ttsHighlight: Color
)

fun paletteFor(mode: ReaderThemeMode): ReaderPalette = when (mode) {
    ReaderThemeMode.DAY -> ReaderPalette(
        background = Color(0xFFFFFFFF),
        surface = Color(0xFFF3F4F6),
        text = Color(0xFF1A1A1A),
        secondaryText = Color(0xFF5F6368),
        accent = Color(0xFF1E4E79),
        ttsHighlight = Color(0xFFFFF176)
    )
    ReaderThemeMode.NIGHT -> ReaderPalette(
        background = Color(0xFF121212),
        surface = Color(0xFF1E1E1E),
        text = Color(0xFFDADADA),
        secondaryText = Color(0xFF9E9E9E),
        accent = Color(0xFF8AB4F8),
        ttsHighlight = Color(0xFF3E4C59)
    )
    ReaderThemeMode.SEPIA -> ReaderPalette(
        background = Color(0xFFF5ECD7),
        surface = Color(0xFFEADDC0),
        text = Color(0xFF3E2F1C),
        secondaryText = Color(0xFF6D5841),
        accent = Color(0xFF8D4925),
        ttsHighlight = Color(0xFFE6C88C)
    )
    ReaderThemeMode.TWILIGHT -> ReaderPalette(
        background = Color(0xFF1B2332),
        surface = Color(0xFF253045),
        text = Color(0xFFCED8E8),
        secondaryText = Color(0xFF8B9BB4),
        accent = Color(0xFFE09F3E),
        ttsHighlight = Color(0xFF334766)
    )
    ReaderThemeMode.CONSOLE -> ReaderPalette(
        background = Color(0xFF0A0F0A),
        surface = Color(0xFF121C12),
        text = Color(0xFF5AF78E),
        secondaryText = Color(0xFF39A85E),
        accent = Color(0xFF5AF78E),
        ttsHighlight = Color(0xFF1E3A24)
    )
}
