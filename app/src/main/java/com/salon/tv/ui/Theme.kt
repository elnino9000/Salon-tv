package com.salon.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.salon.tv.data.ThemeName
import androidx.compose.material3.MaterialTheme as M3Theme
import androidx.compose.material3.darkColorScheme as m3Dark

class SalonColors(
    val bg: Color,
    val glow: Color,     // arka plandaki dekoratif daire
    val card: Color,
    val cardHi: Color,
    val text: Color,
    val dim: Color,
    val accent: Color,   // saat, vurgular
    val up: Color,
    val down: Color,
)

private val Koyu = SalonColors(
    bg = Color(0xFF0A0A0B), glow = Color(0xFF131316), card = Color(0xFF17171A), cardHi = Color(0xFF26262B),
    text = Color(0xFFF4F4F5), dim = Color(0xFF8E8E96), accent = Color(0xFFE6C17A),
    up = Color(0xFF6FCF97), down = Color(0xFFFF7A7A),
)
private val Bordo = SalonColors(
    bg = Color(0xFF3A0F0E), glow = Color(0xFF52181A), card = Color(0xFF4D1A19), cardHi = Color(0xFF65241F),
    text = Color(0xFFFBF0E6), dim = Color(0xFFCDB2A6), accent = Color(0xFFF8C670),
    up = Color(0xFFB4E08C), down = Color(0xFFFFA19A),
)
private val Gece = SalonColors(
    bg = Color(0xFF0C1219), glow = Color(0xFF15212E), card = Color(0xFF17222E), cardHi = Color(0xFF223243),
    text = Color(0xFFF1F4F7), dim = Color(0xFF93A2B2), accent = Color(0xFFFFC46E),
    up = Color(0xFF5FD39A), down = Color(0xFFFF7D7D),
)
private val Orman = SalonColors(
    bg = Color(0xFF0F2A20), glow = Color(0xFF16382B), card = Color(0xFF1A3A2D), cardHi = Color(0xFF24503E),
    text = Color(0xFFF0F5EE), dim = Color(0xFFA8C2B4), accent = Color(0xFFF2D27A),
    up = Color(0xFFB4E59A), down = Color(0xFFFFA49A),
)

fun colorsFor(t: ThemeName) = when (t) {
    ThemeName.KOYU -> Koyu
    ThemeName.BORDO -> Bordo
    ThemeName.GECE -> Gece
    ThemeName.ORMAN -> Orman
}

val LocalSalonColors = staticCompositionLocalOf { Koyu }

/** Bileşenler renkleri buradan okur; tema değişince hepsi birlikte değişir. */
object Palette {
    val bg: Color @Composable @ReadOnlyComposable get() = LocalSalonColors.current.bg
    val glow: Color @Composable @ReadOnlyComposable get() = LocalSalonColors.current.glow
    val card: Color @Composable @ReadOnlyComposable get() = LocalSalonColors.current.card
    val cardHi: Color @Composable @ReadOnlyComposable get() = LocalSalonColors.current.cardHi
    val text: Color @Composable @ReadOnlyComposable get() = LocalSalonColors.current.text
    val dim: Color @Composable @ReadOnlyComposable get() = LocalSalonColors.current.dim
    val accent: Color @Composable @ReadOnlyComposable get() = LocalSalonColors.current.accent
    val up: Color @Composable @ReadOnlyComposable get() = LocalSalonColors.current.up
    val down: Color @Composable @ReadOnlyComposable get() = LocalSalonColors.current.down
}

@Composable
fun SalonTheme(theme: ThemeName = ThemeName.KOYU, content: @Composable () -> Unit) {
    val c = colorsFor(theme)
    CompositionLocalProvider(LocalSalonColors provides c) {
        // TextField için Material 3, geri kalan her şey için TV Material
        M3Theme(colorScheme = m3Dark(primary = c.accent, surface = c.card, background = c.bg)) {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = c.accent,
                    onPrimary = Color.Black,
                    surface = c.card,
                    onSurface = c.text,
                    background = c.bg,
                    onBackground = c.text,
                    surfaceVariant = c.cardHi,
                    onSurfaceVariant = c.dim,
                    border = Color.White,
                ),
                content = content,
            )
        }
    }
}
