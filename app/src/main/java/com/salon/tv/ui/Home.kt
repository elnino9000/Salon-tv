package com.salon.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.salon.tv.data.AppEntry
import com.salon.tv.data.Quote
import com.salon.tv.data.Weather
import com.salon.tv.data.WeatherRepo
import java.time.LocalDateTime

/** İki görünümün de kullandığı ana ekran verisi. */
class HomeData(
    val now: LocalDateTime,
    val name: String,
    val use24h: Boolean,
    val apps: List<AppEntry>,
    val features: List<Feature>,
    val quotes: List<Quote>,
    val quotesAt: Long,
    val weather: Weather?,
    val showMarkets: Boolean,
    val showWeather: Boolean,
    val updateAvailable: Boolean = false,
    /** paket → kısa alt yazı ("Yeni: …", "Türkiye'de #1: …") */
    val appNotes: Map<String, String> = emptyMap(),
)

class HomeActions(
    val onLaunch: (AppEntry) -> Unit,
    val onMenu: (AppEntry) -> Unit,
    val onMove: (key: String, delta: Int) -> Unit,
    val onMoveDone: () -> Unit,
    val onSettings: () -> Unit,
    val onAllApps: () -> Unit = {},
    val onFeature: (Feature) -> Unit = {},
    val onSource: (Source) -> Unit = {},
)

val Up = Color(0xFF7EF0A8)
val Down = Color(0xFFFF8A8A)

/** "Dolar 50,77  Euro 55,54  Altın 5.988 ▲3,0%  BIST 10.977 ▲" — renkli oklarla tek satır. */
fun marketLine(quotes: List<Quote>, dim: Color, strong: Color) = buildAnnotatedString {
    quotes.take(4).forEachIndexed { i, q ->
        if (i > 0) append("    ")
        withStyle(SpanStyle(color = dim)) { append(q.label.replace("Gram altın", "Altın").replace("BIST 100", "BIST") + " ") }
        withStyle(SpanStyle(color = strong, fontWeight = FontWeight.SemiBold)) { append(price(q.price)) }
        withStyle(SpanStyle(color = if (q.changePct >= 0) Up else Down, fontSize = 11.sp)) {
            append(if (q.changePct >= 0) " ▲" else " ▼")
        }
    }
}

fun weatherLine(w: Weather?): String {
    if (w == null) return ""
    val (icon, desc) = WeatherRepo.describe(w.code, w.isDay)
    return "$icon ${w.temp}° $desc"
}

private fun isSettingsApp(app: AppEntry) = app.pkg.contains("tv.settings") || app.pkg == "com.android.settings"

/** Uygulamanın kendi simgesi; yoksa TV görseli; ayarlar uygulamasında dişli. */
@Composable
fun AppIcon(app: AppEntry, modifier: Modifier = Modifier.fillMaxSize()) {
    when {
        isSettingsApp(app) -> GearArt(modifier)
        app.icon != null -> Image(app.icon, app.fullLabel, modifier, contentScale = ContentScale.Crop)
        app.banner != null -> Image(app.banner, app.fullLabel, modifier, contentScale = ContentScale.Crop)
        else -> Box(modifier.background(Color(app.color)))
    }
}

/** Salon'un kendi simgesi (abajur); güncelleme varsa köşede nokta. */
@Composable
fun SalonArt(modifier: Modifier = Modifier.fillMaxSize(), dot: Boolean = false) {
    Box(modifier) {
        Image(painterResource(com.salon.tv.R.mipmap.ic_launcher), "Salon ayarları", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(10.dp).clip(CircleShape).background(Color(0xFFFFC46E)))
    }
}

@Composable
fun GearArt(modifier: Modifier = Modifier.fillMaxSize(), dot: Boolean = false) {
    Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF8E8E93), Color(0xFF48484A)))), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Settings, null, tint = Color(0xFFF2F2F7), modifier = Modifier.fillMaxSize(0.62f))
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(10.dp).clip(CircleShape).background(Color(0xFFFFC46E)))
    }
}

/**
 * Odaklanabilir simge: seçilince büyür, beyaz halka ve gölge alır, adı altında belirir.
 * [shape]: yuvarlak (Sinema) ya da yumuşak kare (Fiyort, tüm uygulamalar).
 */
@Composable
fun AppTile(
    label: String,
    size: Dp,
    moving: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    shape: Shape = CircleShape,
    alwaysLabel: Boolean = false,
    labelColor: Color = Color.White,
    content: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier.width(size + 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = Modifier.size(size).onFocusChanged { focused = it.isFocused },
            shape = ClickableSurfaceDefaults.shape(shape),
            colors = ClickableSurfaceDefaults.colors(containerColor = Color(0xFF1C1C22), focusedContainerColor = Color(0xFF1C1C22)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = if (moving) 1.2f else 1.15f),
            border = ClickableSurfaceDefaults.border(
                border = if (moving) Border(BorderStroke(3.dp, Color(0xFFFFC46E)), shape = shape) else Border.None,
                focusedBorder = Border(BorderStroke(3.dp, if (moving) Color(0xFFFFC46E) else Color.White), shape = shape),
            ),
            glow = ClickableSurfaceDefaults.glow(focusedGlow = Glow(Color.Black.copy(alpha = 0.6f), 14.dp)),
        ) { content() }
        Text(
            label,
            fontFamily = Outfit,
            fontSize = 12.sp,
            color = labelColor.copy(alpha = if (focused || moving || alwaysLabel) 0.95f else 0f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/** Kaynağın küçük rozeti: YouTube (kırmızı oynat) ya da Netflix (kırmızı N). */
@Composable
fun SourceBadge(source: Source, size: Dp = 18.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.25f))
            .background(if (source == Source.YOUTUBE) Color.White else Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (source == Source.YOUTUBE) {
            Box(Modifier.size(size * 0.78f, size * 0.54f).clip(RoundedCornerShape(size * 0.15f)).background(Color(0xFFFF0033)), contentAlignment = Alignment.Center) {
                Text("▶", fontSize = (size.value * 0.32f).sp, color = Color.White)
            }
        } else {
            Text("N", fontSize = (size.value * 0.7f).sp, fontWeight = FontWeight.Black, color = Color(0xFFE50914))
        }
    }
}
