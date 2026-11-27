package com.salon.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme as M3Theme
import androidx.compose.material3.darkColorScheme as m3Dark

/** Tek tema: derin siyah zemin, Netflix kırmızısı vurgu. */
object Palette {
    val bg = Color(0xFF080808)
    val panel = Color(0xFF0D0D0E)
    val card = Color(0xFF17171A)
    val cardHi = Color(0xFF242428)
    val line = Color(0xFF26201F)
    val text = Color(0xFFF5F5F5)
    val dim = Color(0xFF9A9AA0)
    val red = Color(0xFFE50914)
    val accent = red
    val up = Color(0xFF5FD38D)
    val down = Color(0xFFFF6B6B)
}

@Composable
fun SalonTheme(content: @Composable () -> Unit) {
    // TextField için Material 3, geri kalan her şey için TV Material
    M3Theme(colorScheme = m3Dark(primary = Palette.red, surface = Palette.card, background = Palette.bg)) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Palette.red,
                onPrimary = Color.White,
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
