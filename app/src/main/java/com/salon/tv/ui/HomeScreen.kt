package com.salon.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Text
import com.salon.tv.data.AppEntry
import com.salon.tv.data.Quote
import com.salon.tv.data.Weather
import com.salon.tv.data.WeatherRepo
import kotlinx.coroutines.delay
import java.time.LocalDateTime

const val GRID_COLUMNS = 6

class HomeState(
    val apps: List<AppEntry>,
    val quotes: List<Quote>,
    val weather: Weather?,
    val weatherError: String?,
    val name: String,
    val use24h: Boolean,
    val showMarkets: Boolean,
    val showWeather: Boolean,
)

@Composable
fun HomeScreen(
    state: HomeState,
    gridState: LazyGridState,
    firstTile: FocusRequester,
    movingKey: String?,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onMove: (key: String, delta: Int) -> Unit,
    onMoveDone: () -> Unit,
    onSettings: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF14202C), Palette.bg, Palette.bg)))
    ) {
        Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 28.dp)) {
            Header(state)
            if (state.showMarkets && state.quotes.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Markets(state.quotes)
            }
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Uygulamalar", fontSize = 15.sp, color = Palette.dim, fontWeight = FontWeight.Medium)
                if (movingKey != null) {
                    Spacer(Modifier.width(16.dp))
                    Text(
                        "Yön tuşlarıyla taşı · OK ile bitir",
                        fontSize = 14.sp,
                        color = Palette.accent,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            AppGrid(state.apps, gridState, firstTile, movingKey, onLaunch, onMenu, onMove, onMoveDone, onSettings)
        }
    }
}

@Composable
private fun Header(state: HomeState) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(greeting(now.hour, state.name), fontSize = 18.sp, color = Palette.accent)
            Text(
                clock(now, state.use24h),
                fontSize = 76.sp,
                fontWeight = FontWeight.Light,
                color = Palette.text,
                lineHeight = 80.sp,
            )
            Text(longDate(now), fontSize = 20.sp, color = Palette.dim)
        }
        if (state.showWeather) WeatherPanel(state.weather, state.weatherError, now)
    }
}

@Composable
private fun WeatherPanel(w: Weather?, error: String?, now: LocalDateTime) {
    Column(horizontalAlignment = Alignment.End) {
        if (w == null) {
            Text(error ?: "Hava durumu yükleniyor…", fontSize = 15.sp, color = Palette.dim)
            return
        }
        val (icon, desc) = WeatherRepo.describe(w.code, w.isDay)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 44.sp)
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text("${w.temp}°", fontSize = 48.sp, color = Palette.text, fontWeight = FontWeight.Light, lineHeight = 50.sp)
                Text("$desc · ${w.place}", fontSize = 15.sp, color = Palette.dim)
            }
        }
        Text("Hissedilen ${w.feels}° · Rüzgâr ${w.wind} km/s", fontSize = 13.sp, color = Palette.dim)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            w.days.take(3).forEach { d ->
                val (di, _) = WeatherRepo.describe(d.code)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dayName(d.date, now.toLocalDate()), fontSize = 12.sp, color = Palette.dim)
                    Text("$di ${d.min}°/${d.max}°", fontSize = 14.sp, color = Palette.text)
                    if (d.rainChance >= 30) Text("☂ %${d.rainChance}", fontSize = 11.sp, color = Color(0xFF7FB8FF))
                }
            }
        }
    }
}

@Composable
private fun Markets(quotes: List<Quote>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        quotes.take(6).forEach { q -> QuoteCard(q, Modifier.weight(1f)) }
        // Az sembol varsa kartlar aşırı genişlemesin
        repeat((4 - quotes.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun QuoteCard(q: Quote, modifier: Modifier) {
    val color = if (q.changePct >= 0) Palette.up else Palette.down
    Column(
        modifier
            .background(Palette.card, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(q.label, fontSize = 13.sp, color = Palette.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                price(q.price) + if (q.unit.isNotEmpty()) " ${q.unit}" else "",
                fontSize = 19.sp,
                color = Palette.text,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(percent(q.changePct), fontSize = 12.sp, color = color)
            Spacer(Modifier.width(8.dp))
            Sparkline(q.points, color, Modifier.weight(1f).height(18.dp))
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
        drawPath(path, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, 2.5.dp.toPx(), Offset(size.width, size.height - ((points.last() - min) / range * size.height).toFloat()))
    }
}

@Composable
private fun AppGrid(
    apps: List<AppEntry>,
    gridState: LazyGridState,
    firstTile: FocusRequester,
    movingKey: String?,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onMove: (String, Int) -> Unit,
    onMoveDone: () -> Unit,
    onSettings: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(GRID_COLUMNS),
        state = gridState,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp, start = 4.dp, end = 4.dp),
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { e ->
                // Taşıma kipi: yön tuşları kutuyu kaydırır, OK/Geri bitirir
                val key = movingKey ?: return@onPreviewKeyEvent false
                if (e.type == KeyEventType.KeyDown) {
                    when (e.key) {
                        Key.DirectionLeft -> onMove(key, -1)
                        Key.DirectionRight -> onMove(key, 1)
                        Key.DirectionUp -> onMove(key, -GRID_COLUMNS)
                        Key.DirectionDown -> onMove(key, GRID_COLUMNS)
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Back -> onMoveDone()
                        else -> {}
                    }
                }
                true
            },
    ) {
        itemsIndexed(apps, key = { _, a -> a.key }) { i, app ->
            AppTile(
                app = app,
                moving = app.key == movingKey,
                modifier = if (i == 0) Modifier.focusRequester(firstTile) else Modifier,
                onClick = { onLaunch(app) },
                onLongClick = { onMenu(app) },
            )
        }
        item(key = "__settings") {
            SettingsTile(
                modifier = if (apps.isEmpty()) Modifier.focusRequester(firstTile) else Modifier,
                onClick = onSettings,
            )
        }
    }
}

@Composable
private fun tileBorder(moving: Boolean) = CardDefaults.border(
    border = if (moving) Border(BorderStroke(2.dp, Palette.accent)) else Border.None,
    focusedBorder = Border(BorderStroke(2.5.dp, if (moving) Palette.accent else Color.White)),
)

@Composable
private fun AppTile(
    app: AppEntry,
    moving: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier.onFocusChanged { focused = it.hasFocus }) {
        Card(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            shape = CardDefaults.shape(RoundedCornerShape(12.dp)),
            colors = CardDefaults.colors(containerColor = Palette.card, focusedContainerColor = Palette.cardHi),
            scale = CardDefaults.scale(focusedScale = if (moving) 1.12f else 1.08f),
            border = tileBorder(moving),
        ) {
            if (app.banner != null) {
                Image(app.banner, app.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Column(
                    Modifier.fillMaxSize().padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    app.icon?.let { Image(it, null, Modifier.size(36.dp)) }
                    Spacer(Modifier.height(4.dp))
                    Text(app.label, fontSize = 12.sp, color = Palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Text(
            app.label,
            fontSize = 12.sp,
            color = if (focused || moving) Palette.text else Palette.dim.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp, start = 2.dp),
        )
    }
}

@Composable
private fun SettingsTile(modifier: Modifier, onClick: () -> Unit) {
    Column(modifier) {
        Card(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            shape = CardDefaults.shape(RoundedCornerShape(12.dp)),
            colors = CardDefaults.colors(containerColor = Palette.card, focusedContainerColor = Palette.cardHi),
            scale = CardDefaults.scale(focusedScale = 1.08f),
            border = tileBorder(false),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("⚙", fontSize = 34.sp, color = Palette.text)
            }
        }
        Text("Salon ayarları", fontSize = 12.sp, color = Palette.dim, modifier = Modifier.padding(top = 6.dp, start = 2.dp))
    }
}
