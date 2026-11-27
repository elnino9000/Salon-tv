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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.salon.tv.data.MarketRepo
import com.salon.tv.data.Precip
import com.salon.tv.data.Quote
import com.salon.tv.data.Weather
import com.salon.tv.data.WeatherRepo
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.sin
import kotlin.random.Random

/** Sol sütun: saat ve selamlama, piyasalar, hava durumu — üst üste. */
@Composable
fun LeftColumn(state: HomeState, modifier: Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            RollingText(
                clock(state.now, state.use24h),
                TextStyle(fontSize = 66.sp, fontFamily = FontFamily.Serif, color = Palette.accent, lineHeight = 70.sp),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.padding(bottom = 10.dp)) {
                Text(greeting(state.now.hour, "").trimEnd(','), fontSize = 14.sp, color = Palette.dim, maxLines = 1)
                Text(
                    state.name.ifBlank { "Salon" }, fontSize = 18.sp, color = Palette.text,
                    fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(longDate(state.now), fontSize = 13.sp, color = Palette.dim, modifier = Modifier.weight(1f))
            if (state.showMarkets) {
                val open = MarketRepo.bistOpen()
                Text("●", fontSize = 9.sp, color = if (open) Palette.up else Palette.dim)
                Spacer(Modifier.width(4.dp))
                Text(if (open) "BIST açık" else "BIST kapalı", fontSize = 12.sp, color = Palette.dim)
            }
        }
        if (state.showMarkets) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.quotes.take(4).chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { TickerTile(it, Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Text(
                freshness(state.quotesAt, state.now), fontSize = 11.sp, color = Palette.dim,
                modifier = Modifier.padding(top = 5.dp, bottom = 8.dp),
            )
        }
        if (state.showWeather) WeatherTile(state.weather, state.weatherError, state.now, Modifier.weight(1f).fillMaxWidth())
    }
}

private fun freshness(at: Long, now: LocalDateTime): String {
    if (at == 0L) return "Piyasa verisi yükleniyor…"
    val t = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val mins = Duration.between(t, now).toMinutes()
    val hhmm = "%02d:%02d".format(t.hour, t.minute)
    return if (mins > 3) "⚠ Bağlantı yok · $hhmm verisi" else "● Canlı · $hhmm · BIST 15 dk gecikmeli"
}

@Composable
private fun TickerTile(q: Quote, modifier: Modifier) {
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
            .clip(RoundedCornerShape(12.dp))
            .background(lerp(Palette.card, tint, flash.value * 0.35f))
            .padding(start = 11.dp, end = 9.dp, top = 6.dp, bottom = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(q.label, fontSize = 11.sp, color = Palette.dim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(percent(q.changePct), fontSize = 11.sp, color = color, maxLines = 1)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(price(q.price), fontSize = 21.sp, color = Palette.text, maxLines = 1, modifier = Modifier.weight(1f))
            Sparkline(q.points, color, Modifier.width(46.dp).height(20.dp))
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
        drawPath(path, color, style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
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
private fun WeatherTile(w: Weather?, error: String?, now: LocalDateTime, modifier: Modifier) {
    val bg = lerp(Palette.card, skyColor(w), 0.45f)
    Box(
        modifier.clip(RoundedCornerShape(18.dp))
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(bg, Palette.card)))
    ) {
        if (w == null) {
            Text(
                error ?: "Hava durumu yükleniyor…", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp,
                modifier = Modifier.align(Alignment.Center).padding(16.dp),
            )
            return@Box
        }
        PrecipOverlay(WeatherRepo.precip(w.code))
        val white = Color.White
        val soft = Color(0xFFD6E4F2)
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            val (icon, desc) = WeatherRepo.describe(w.code, w.isDay)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(icon, fontSize = 30.sp)
                Spacer(Modifier.width(8.dp))
                Text("${w.temp}°", fontSize = 38.sp, color = white, fontWeight = FontWeight.Light, lineHeight = 40.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(desc, fontSize = 14.sp, color = white, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${w.place} · Hissedilen ${w.feels}°", fontSize = 11.sp, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            WeatherRepo.nextRain(w, now)?.let { h ->
                val (ri, _) = WeatherRepo.describe(h.code)
                val whenTxt = if (!h.time.isAfter(now)) "Şu an" else "%02d:00 civarı".format(h.time.hour)
                Text(
                    "$ri $whenTxt yağış · %${h.rainChance}", fontSize = 11.sp, color = white,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                w.hours.filter { it.time.isAfter(now) }.filterIndexed { i, _ -> i % 2 == 0 }.take(6).forEach { h ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("%02d".format(h.time.hour), fontSize = 10.sp, color = soft)
                        Text(WeatherRepo.describe(h.code, h.time.hour in 7..18).first, fontSize = 13.sp)
                        Text("${h.temp}°", fontSize = 12.sp, color = white)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                w.days.drop(1).take(3).forEach { d ->
                    Text(
                        "${dayName(d.date, now.toLocalDate()).take(3)} ${WeatherRepo.describe(d.code).first} ${d.min}°/${d.max}°",
                        fontSize = 11.sp, color = white, maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Yağmur çizgileri ya da kar taneleri; göz yormayacak kadar seyrek. */
@Composable
private fun PrecipOverlay(kind: Precip) {
    if (kind == Precip.NONE) return
    val drops = remember { List(26) { Triple(Random.nextFloat(), Random.nextFloat(), 0.7f + Random.nextFloat() * 0.6f) } }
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
                    Offset(x * size.width, y), Offset(x * size.width - 3.dp.toPx(), y + 12.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }
    }
}
