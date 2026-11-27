package com.salon.tv.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Text
import com.salon.tv.data.AppEntry
import com.salon.tv.data.MarketRepo
import com.salon.tv.data.Precip
import com.salon.tv.data.Quote
import com.salon.tv.data.Suggest
import com.salon.tv.data.Weather
import com.salon.tv.data.WeatherRepo
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.sin
import kotlin.random.Random

class HomeState(
    val now: LocalDateTime,      // dakika hassasiyetinde
    val apps: List<AppEntry>,
    val pick: Suggest.Pick?,
    val quotes: List<Quote>,
    val quotesAt: Long,
    val weather: Weather?,
    val weatherError: String?,
    val name: String,
    val use24h: Boolean,
    val showMarkets: Boolean,
    val showWeather: Boolean,
    val updateAvailable: Boolean = false,
)

@Composable
fun HomeScreen(
    state: HomeState,
    rowState: LazyListState,
    firstTile: FocusRequester,
    movingKey: String?,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onMove: (key: String, delta: Int) -> Unit,
    onMoveDone: () -> Unit,
    onSettings: () -> Unit,
) {
    val glow = Palette.glow
    Box(Modifier.fillMaxSize().background(Palette.bg)) {
        // Sağ alttaki büyük, sakin daire
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(glow, radius = size.height * 0.42f, center = Offset(size.width * 1.0f, size.height * 1.08f))
        }
        Column(Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 18.dp)) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LeftColumn(state, Modifier.width(290.dp).fillMaxHeight())
                HeroCard(state.pick, Modifier.weight(1f).fillMaxHeight(), onLaunch)
                if (state.showWeather) WeatherCard(state.weather, state.weatherError, state.now, Modifier.width(290.dp).fillMaxHeight())
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.height(20.dp)) {
                if (movingKey != null) {
                    Text("◀ ▶ ile taşı · OK ile bitir", fontSize = 13.sp, color = Palette.accent, modifier = Modifier.padding(start = 4.dp))
                }
            }
            AppRow(state.apps, state.updateAvailable, rowState, firstTile, movingKey, onLaunch, onMenu, onMove, onMoveDone, onSettings)
        }
    }
}

// ---------------------------------------------------------------- Sol sütun

@Composable
private fun LeftColumn(state: HomeState, modifier: Modifier) {
    Column(modifier) {
        RollingText(
            clock(state.now, state.use24h),
            TextStyle(fontSize = 92.sp, fontFamily = FontFamily.Serif, color = Palette.accent, lineHeight = 96.sp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            if (state.name.isNotBlank()) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(Palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(state.name.take(1).uppercase(TR), fontSize = 14.sp, color = Color(0xFF3A2200), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
            }
            Text(greeting(state.now.hour, state.name), fontSize = 18.sp, color = Palette.text, maxLines = 1)
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(longDate(state.now), fontSize = 13.sp, color = Palette.dim, modifier = Modifier.weight(1f))
            if (state.showMarkets) {
                val open = MarketRepo.bistOpen()
                Text("●", fontSize = 10.sp, color = if (open) Palette.up else Palette.dim)
                Spacer(Modifier.width(5.dp))
                Text(if (open) "BIST açık" else "BIST kapalı", fontSize = 12.sp, color = Palette.dim)
            }
        }
        if (state.showMarkets) {
            // 4 ve altı sembolde büyük kutular (kanepeden okunur), fazlasında sıkı düzen
            val big = state.quotes.size <= 4
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.quotes.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { TickerTile(it, big, Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(freshness(state.quotesAt, state.now), fontSize = 11.sp, color = Palette.dim)
        }
    }
}

private fun freshness(at: Long, now: LocalDateTime): String {
    if (at == 0L) return "Piyasa verisi yükleniyor…"
    val t = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val mins = java.time.Duration.between(t, now).toMinutes()
    val hhmm = "%02d:%02d".format(t.hour, t.minute)
    return if (mins > 3) "⚠ Bağlantı yok · $hhmm verisi" else "● Canlı · $hhmm · BIST 15 dk gecikmeli"
}

@Composable
private fun TickerTile(q: Quote, big: Boolean, modifier: Modifier) {
    val color = if (q.changePct >= 0) Palette.up else Palette.down
    // Fiyat değişince kutu bir an yeşil/kırmızı parlar: verinin canlı olduğu belli olsun
    val flash = remember(q.symbol) { Animatable(0f) }
    var last by remember(q.symbol) { mutableStateOf(q.price) }
    var rose by remember(q.symbol) { mutableStateOf(true) }
    LaunchedEffect(q.price) {
        if (q.price != last) {
            rose = q.price > last
            last = q.price
            flash.snapTo(1f)
            flash.animateTo(0f, tween(1600))
        }
    }
    val tint = if (rose) Palette.up else Palette.down
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(lerp(Palette.card, tint, flash.value * 0.35f))
            .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(q.label, fontSize = 12.sp, color = Palette.dim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(percent(q.changePct), fontSize = 12.sp, color = color, maxLines = 1)
        }
        if (big) {
            Text(price(q.price), fontSize = 27.sp, color = Palette.text, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
            Sparkline(q.points, color, Modifier.fillMaxWidth().height(26.dp).padding(top = 4.dp, bottom = 2.dp))
        } else {
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 2.dp)) {
                Text(price(q.price), fontSize = 20.sp, color = Palette.text, maxLines = 1, modifier = Modifier.weight(1f))
                Sparkline(q.points, color, Modifier.width(40.dp).height(20.dp).padding(bottom = 3.dp))
            }
        }
    }
}

@Composable
private fun Sparkline(points: List<Double>, color: Color, modifier: Modifier) {
    if (points.size < 2) {
        Spacer(modifier); return
    }
    Canvas(modifier) {
        val min = points.min()
        val max = points.max()
        val range = (max - min).takeIf { it > 0 } ?: 1.0
        val path = Path()
        points.forEachIndexed { i, v ->
            val x = size.width * i / (points.size - 1)
            val y = size.height - ((v - min) / range * size.height).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Dakika değişince yalnızca değişen rakam aşağıdan kayarak gelir. */
@Composable
private fun RollingText(text: String, style: TextStyle) {
    Row {
        text.forEachIndexed { i, ch ->
            AnimatedContent(
                targetState = ch,
                transitionSpec = {
                    (slideInVertically(tween(450)) { it } + fadeIn(tween(450))) togetherWith
                        (slideOutVertically(tween(450)) { -it } + fadeOut(tween(300)))
                },
                label = "digit$i",
            ) { c -> Text(c.toString(), style = style) }
        }
    }
}

// ---------------------------------------------------------------- Orta kart

@Composable
private fun HeroCard(pick: Suggest.Pick?, modifier: Modifier, onLaunch: (AppEntry) -> Unit) {
    if (pick == null) {
        Box(modifier.clip(RoundedCornerShape(28.dp)).background(Palette.card), contentAlignment = Alignment.Center) {
            Text("Uygulamalar yükleniyor…", color = Palette.dim)
        }
        return
    }
    val app = pick.app
    val bg = Color(app.color)
    val fg = Color(app.textColor)
    Card(
        onClick = { onLaunch(app) },
        modifier = modifier,
        shape = CardDefaults.shape(RoundedCornerShape(28.dp)),
        colors = CardDefaults.colors(containerColor = bg, focusedContainerColor = bg),
        scale = CardDefaults.scale(focusedScale = 1.02f),
        border = CardDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = RoundedCornerShape(28.dp))),
    ) {
        Box(Modifier.fillMaxSize()) {
            Canvas(Modifier.fillMaxSize()) {
                val tint = if (fg == Color.White) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
                drawCircle(tint, radius = size.width * 0.36f, center = Offset(size.width * 0.98f, size.height * 0.06f))
                drawCircle(tint, radius = size.width * 0.22f, center = Offset(0f, size.height))
            }
            Column(Modifier.fillMaxSize().padding(28.dp)) {
                Text(
                    pick.tagline,
                    fontSize = 15.sp,
                    color = Color(0xFF3A2200),
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFF8C670)).padding(horizontal = 14.dp, vertical = 5.dp),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    app.fullLabel.let { if (it.length <= 12) it.uppercase(java.util.Locale.ROOT) else it },
                    fontSize = if (app.fullLabel.length <= 12) 54.sp else 38.sp,
                    fontWeight = FontWeight.Black,
                    color = fg,
                    maxLines = 2,
                    lineHeight = 58.sp,
                )
                Text(pick.line, fontSize = 18.sp, color = fg.copy(alpha = 0.85f))
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).background(if (fg == Color.White) Color.White else Color(0xFF1B1B1B)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("▶", fontSize = 14.sp, color = if (fg == Color.White) bg else Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("OK ile aç", fontSize = 16.sp, color = fg, modifier = Modifier.weight(1f))
                    if (pick.weekOpens > 0) {
                        Text("Bu hafta ${pick.weekOpens} kez", fontSize = 14.sp, color = fg.copy(alpha = 0.8f))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Hava durumu

private fun skyColor(w: Weather?): Color {
    if (w == null) return Color(0xFF3F5468)
    return when {
        !w.isDay -> Color(0xFF1F2B45)
        WeatherRepo.precip(w.code) == Precip.SNOW -> Color(0xFF566C82)
        WeatherRepo.precip(w.code) == Precip.RAIN -> Color(0xFF34495F)
        w.code <= 1 -> Color(0xFF2E6CA6)
        else -> Color(0xFF41566B)
    }
}

@Composable
private fun WeatherCard(w: Weather?, error: String?, now: LocalDateTime, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(24.dp)).background(skyColor(w))) {
        if (w == null) {
            Text(
                error ?: "Hava durumu yükleniyor…",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 15.sp,
                modifier = Modifier.align(Alignment.Center).padding(20.dp),
            )
            return@Box
        }
        PrecipOverlay(WeatherRepo.precip(w.code))
        val white = Color.White
        val soft = Color(0xFFD6E4F2)
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
            Text("Şimdi · ${w.place}", fontSize = 13.sp, color = soft, maxLines = 1)
            val (icon, desc) = WeatherRepo.describe(w.code, w.isDay)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(icon, fontSize = 38.sp)
                Spacer(Modifier.width(10.dp))
                Text("${w.temp}°", fontSize = 54.sp, color = white, fontWeight = FontWeight.Light, lineHeight = 58.sp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(desc, fontSize = 15.sp, color = white, maxLines = 1)
                    Text("Hissedilen ${w.feels}°", fontSize = 12.sp, color = soft)
                }
            }
            Text("Nem %${w.humidity} · Rüzgâr ${w.wind} km/s", fontSize = 12.sp, color = soft)
            WeatherRepo.nextRain(w, now)?.let { h ->
                val (ri, _) = WeatherRepo.describe(h.code)
                val whenTxt = if (!h.time.isAfter(now)) "Şu an" else "%02d:00 civarı".format(h.time.hour)
                Text(
                    "$ri $whenTxt yağış · %${h.rainChance}",
                    fontSize = 12.sp,
                    color = white,
                    modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            // Önümüzdeki 12 saat, 2 saatte bir
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                w.hours.filter { it.time.isAfter(now) }.filterIndexed { i, _ -> i % 2 == 0 }.take(6).forEach { h ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("%02d".format(h.time.hour), fontSize = 11.sp, color = soft)
                        Text(WeatherRepo.describe(h.code, h.time.hour in 7..18).first, fontSize = 16.sp)
                        Text("${h.temp}°", fontSize = 13.sp, color = white)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.18f)))
            Spacer(Modifier.height(8.dp))
            w.days.take(3).forEach { d ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(dayName(d.date, now.toLocalDate()), fontSize = 14.sp, color = white, modifier = Modifier.weight(1f))
                    if (d.rainChance >= 30) Text("☂ %${d.rainChance}  ", fontSize = 11.sp, color = soft)
                    Text(WeatherRepo.describe(d.code).first, fontSize = 15.sp)
                    Spacer(Modifier.width(8.dp))
                    Text("${d.min}° / ${d.max}°", fontSize = 14.sp, color = white)
                }
            }
        }
    }
}

/** Yağmur çizgileri ya da kar taneleri; göz yormayacak kadar seyrek. */
@Composable
private fun PrecipOverlay(kind: Precip) {
    if (kind == Precip.NONE) return
    val drops = remember { List(32) { Triple(Random.nextFloat(), Random.nextFloat(), 0.7f + Random.nextFloat() * 0.6f) } }
    val t by rememberInfiniteTransition(label = "precip").animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (kind == Precip.SNOW) 9000 else 1800, easing = LinearEasing)), label = "t",
    )
    Canvas(Modifier.fillMaxSize()) {
        drops.forEach { (x, y0, speed) ->
            val y = ((y0 + t * speed) % 1f) * size.height
            if (kind == Precip.SNOW) {
                val dx = sin(t * 6.28f + x * 10f) * 6.dp.toPx()
                drawCircle(Color.White.copy(alpha = 0.4f), 2.2.dp.toPx(), Offset(x * size.width + dx, y))
            } else {
                drawLine(
                    Color(0xFFBFD8F2).copy(alpha = 0.25f),
                    Offset(x * size.width, y), Offset(x * size.width - 3.dp.toPx(), y + 13.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Uygulamalar

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AppRow(
    apps: List<AppEntry>,
    updateAvailable: Boolean,
    rowState: LazyListState,
    firstTile: FocusRequester,
    movingKey: String?,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onMove: (String, Int) -> Unit,
    onMoveDone: () -> Unit,
    onSettings: () -> Unit,
) {
    LazyRow(
        state = rowState,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .focusRestorer { firstTile }
            .onPreviewKeyEvent { e ->
                // Taşıma kipi: sol/sağ kutuyu kaydırır, OK/Geri bitirir
                val key = movingKey ?: return@onPreviewKeyEvent false
                if (e.type == KeyEventType.KeyDown) {
                    when (e.key) {
                        Key.DirectionLeft -> onMove(key, -1)
                        Key.DirectionRight -> onMove(key, 1)
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Back -> onMoveDone()
                        else -> {}
                    }
                }
                true
            },
    ) {
        itemsIndexed(apps, key = { _, a -> a.key }) { i, app ->
            Pill(
                text = app.label,
                bg = Color(app.color),
                fg = Color(app.textColor),
                moving = app.key == movingKey,
                modifier = if (i == 0) Modifier.focusRequester(firstTile) else Modifier,
                onClick = { onLaunch(app) },
                onLongClick = { onMenu(app) },
            )
        }
        item(key = "__settings") {
            Pill(
                text = if (updateAvailable) "⬆ Güncelle" else "⚙ Ayarlar",
                bg = if (updateAvailable) Palette.accent else Palette.cardHi,
                fg = if (updateAvailable) Color(0xFF3A2200) else Palette.text,
                moving = false,
                modifier = if (apps.isEmpty()) Modifier.focusRequester(firstTile) else Modifier,
                onClick = onSettings,
                onLongClick = null,
            )
        }
    }
}

@Composable
private fun Pill(
    text: String,
    bg: Color,
    fg: Color,
    moving: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(14.dp)
    Card(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.width(118.dp).height(52.dp),
        shape = CardDefaults.shape(shape),
        colors = CardDefaults.colors(containerColor = bg, focusedContainerColor = bg),
        scale = CardDefaults.scale(focusedScale = if (moving) 1.16f else 1.1f),
        border = CardDefaults.border(
            border = if (moving) Border(BorderStroke(3.dp, Palette.accent), shape = shape) else Border.None,
            focusedBorder = Border(BorderStroke(3.dp, if (moving) Palette.accent else Color.White), inset = 2.dp, shape = shape),
        ),
        glow = CardDefaults.glow(),
    ) {
        Box(Modifier.fillMaxSize().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
