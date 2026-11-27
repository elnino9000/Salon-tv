package com.salon.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme as M3Theme
import androidx.compose.material3.darkColorScheme as m3Dark

object Palette {
    val bg = Color(0xFF0B1016)
    val card = Color(0xFF16202B)
    val cardHi = Color(0xFF223040)
    val text = Color(0xFFF1F4F7)
    val dim = Color(0xFF8A98A8)
    val accent = Color(0xFFFFC46E)
    val up = Color(0xFF39C07F)
    val down = Color(0xFFEF5D5D)
}

@Composable
fun SalonTheme(content: @Composable () -> Unit) {
    // TextField için Material 3, geri kalan her şey için TV Material
    M3Theme(colorScheme = m3Dark(primary = Palette.accent, surface = Palette.card, background = Palette.bg)) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Palette.accent,
                onPrimary = Color.Black,
                surface = Palette.card,
                onSurface = Palette.text,
                background = Palette.bg,
                onBackground = Palette.text,
                surfaceVariant = Palette.cardHi,
                onSurfaceVariant = Palette.dim,
                border = Color.White,
            ),
            content = content,
        )
    }
}
