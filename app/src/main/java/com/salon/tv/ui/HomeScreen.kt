package com.salon.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.salon.tv.HomeModel
import com.salon.tv.R
import com.salon.tv.data.AppEntry
import com.salon.tv.data.Quote
import com.salon.tv.data.WeatherRepo
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/** TV kenarları kırpabilir (overscan): Android TV kuralına göre kenarlarda %5 güvenli boşluk. */
private val SafeH = 48.dp
private val SafeV = 27.dp
private val PanelW = 330.dp

class HomeActions(
    val onLaunch: (AppEntry) -> Unit,
    val onMenu: (AppEntry) -> Unit,
    val onMove: (key: String, delta: Int) -> Unit,
    val onMoveDone: () -> Unit,
    val onSettings: () -> Unit,
    val onFeature: (Feature) -> Unit,
)

/**
 * Ana ekran: solda seçili önerinin büyük görseli ve ayrıntısı, altında "Senin için" kartları;
 * sağda saat, hava, piyasalar ve alt alta uygulamalar (siyah-kırmızı).
 */
@Composable
fun HomeScreen(model: HomeModel, a: HomeActions, firstApp: FocusRequester, list: LazyListState, movingKey: String?) {
    Row(Modifier.fillMaxSize().background(Palette.bg)) {
        Hero(model, a, Modifier.weight(1f).fillMaxHeight())
        SidePanel(model, a, firstApp, list, movingKey, Modifier.width(PanelW).fillMaxHeight())
    }
}

// ================================================================= Sol: öneri

@Composable
private fun Hero(model: HomeModel, a: HomeActions, modifier: Modifier) {
    val features = model.features
    // Kartlar arasında hızla gezinirken her kartta büyük görsel yüklenmesin: seçim 120 ms durunca değişir
    var pending by remember { mutableIntStateOf(0) }
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(pending) { delay(120); shown = pending }
    val f = features.getOrNull(shown) ?: features.firstOrNull()

    Box(modifier.background(Palette.bg)) {
        if (f != null) Backdrop(f)
        // Okunurluk için alttan, soldan ve sağdan karartma: tek katmanda, fırçalar önbellekte
        Box(
            Modifier.fillMaxSize().drawWithCache {
                val bottom = Brush.verticalGradient(0.30f to Color.Transparent, 0.92f to Palette.bg)
                val right = Brush.horizontalGradient(0.80f to Color.Transparent, 1f to Palette.panel)
                val left = Brush.horizontalGradient(0f to Palette.bg.copy(alpha = 0.55f), 0.45f to Color.Transparent)
                onDrawBehind { drawRect(bottom); drawRect(right); drawRect(left) }
            }
        )

        Column(Modifier.align(Alignment.BottomStart).padding(start = SafeH, end = 28.dp, bottom = SafeV)) {
            if (f != null) Details(f, a)
            if (features.size > 1) {
                Text(
                    "SENİN İÇİN", fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.6.sp,
                    color = Palette.dim, modifier = Modifier.padding(top = 18.dp, bottom = 2.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(top = 8.dp, bottom = 6.dp, end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(features, key = { _, x -> x.key }) { i, x ->
                        Thumb(x, i == shown, Modifier.onFocusChanged { if (it.isFocused) pending = i }) { a.onFeature(x) }
                    }
                }
            }
        }
    }
}

/** Netflix: tam boy, yazısız kapak. YouTube: karmaşık küçük resim tam ekrana yayılmaz; soluk zemin + çerçeveli kart. */
@Composable
private fun Backdrop(f: Feature) {
    if (f.source == Source.NETFLIX) {
        HeroImage(f.image, Modifier.fillMaxSize(), alignment = Alignment.TopCenter)
    } else {
        // Yedek (hq) kapakta siyah bantlar var; soluk zeminde kullanılmaz
        HeroImage(f.image, Modifier.fillMaxSize().graphicsLayer { alpha = 0.12f }, alignment = Alignment.TopCenter)
    }
}

@Composable
private fun Details(f: Feature, a: HomeActions) {
    val yt = f.source == Source.YOUTUBE
    if (yt) {
        Box(
            Modifier.padding(bottom = 16.dp).width(340.dp).height(191.dp).clip(RoundedCornerShape(14.dp))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp)),
        ) { HeroImage(f.image, Modifier.fillMaxSize(), fallback = f.thumb) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        SourceBadge(f.source)
        Spacer(Modifier.width(8.dp))
        Text(
            f.tag.uppercase(TR), fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.2.sp,
            color = if (yt) Color.White.copy(alpha = 0.85f) else Palette.red, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
    Spacer(Modifier.height(8.dp))
    if (!yt && f.logo != null) {
        // Logo kırpılmadan, kutuya sığdırılarak
        HeroImage(f.logo, Modifier.height(72.dp).width(360.dp), alignment = Alignment.CenterStart, contentScale = ContentScale.Fit)
        Spacer(Modifier.height(2.dp))
        Text(f.title, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White.copy(alpha = 0.9f), maxLines = 1)
    } else {
        Text(
            f.title,
            fontFamily = if (yt) Manrope else DmSerif, fontWeight = if (yt) FontWeight.Bold else FontWeight.Normal,
            fontSize = if (yt) 22.sp else 36.sp, lineHeight = if (yt) 27.sp else 39.sp,
            color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(500.dp),
        )
    }
    if (f.meta.isNotEmpty()) {
        Text(f.meta, fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f),
            maxLines = 1, modifier = Modifier.padding(top = 6.dp))
    }
    if (f.desc.isNotEmpty()) {
        Text(f.desc, fontFamily = Manrope, fontSize = 13.sp, lineHeight = 18.sp, color = Color.White.copy(alpha = 0.82f),
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp).width(480.dp))
    }
    Spacer(Modifier.height(14.dp))
    Surface(
        onClick = { a.onFeature(f) },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (yt) Color.White.copy(alpha = 0.16f) else Palette.red, contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
    ) {
        Text(
            if (yt) "▶  YouTube'da izle" else "▶  Netflix'te aç",
            fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun Thumb(f: Feature, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.width(118.dp).height(66.dp),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(containerColor = Palette.card, focusedContainerColor = Palette.card),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
        border = ClickableSurfaceDefaults.border(
            border = if (selected) Border(BorderStroke(1.5.dp, Color.White.copy(alpha = 0.55f)), shape = shape) else Border.None,
            focusedBorder = Border(BorderStroke(2.5.dp, Color.White), shape = shape),
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            ThumbImage(f.thumb ?: f.image, Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.TopStart).padding(5.dp)) { SourceBadge(f.source, 14.dp) }
        }
    }
}

/** Kaynağın küçük rozeti: YouTube (kırmızı oynat) ya da Netflix (kırmızı N). */
@Composable
fun SourceBadge(source: Source, size: androidx.compose.ui.unit.Dp = 18.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.25f)).background(if (source == Source.YOUTUBE) Color.White else Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (source == Source.YOUTUBE) {
            Box(Modifier.size(size * 0.78f, size * 0.54f).clip(RoundedCornerShape(size * 0.15f)).background(Color(0xFFFF0033)), contentAlignment = Alignment.Center) {
                Text("▶", fontSize = (size.value * 0.32f).sp, color = Color.White)
            }
        } else {
            Text("N", fontSize = (size.value * 0.7f).sp, fontWeight = FontWeight.Black, color = Palette.red)
        }
    }
}

// ================================================================= Sağ: panel

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SidePanel(model: HomeModel, a: HomeActions, firstApp: FocusRequester, list: LazyListState, movingKey: String?, modifier: Modifier) {
    Column(modifier.background(Palette.panel).padding(start = 24.dp, end = SafeH, top = SafeV)) {
        Clock(model)
        WeatherLine(model)
        Markets(model)
        Box(Modifier.padding(top = 12.dp, bottom = 10.dp).fillMaxWidth().height(1.dp).background(Palette.line))
        Text("UYGULAMALAR", fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.6.sp,
            color = Palette.dim, modifier = Modifier.padding(start = 10.dp, bottom = 4.dp))

        val apps = model.apps
        val notes = model.appNotes
        LazyColumn(
            state = list,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            contentPadding = PaddingValues(bottom = SafeV, top = 2.dp),
            modifier = Modifier
                .focusRestorer { firstApp }
                .onPreviewKeyEvent { e ->
                    // Taşıma kipi: yukarı/aşağı kutuyu kaydırır, OK/Geri bitirir
                    val k = movingKey ?: return@onPreviewKeyEvent false
                    if (e.type == KeyEventType.KeyDown) when (e.key) {
                        Key.DirectionUp -> a.onMove(k, -1)
                        Key.DirectionDown -> a.onMove(k, 1)
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Back -> a.onMoveDone()
                        else -> {}
                    }
                    true
                },
        ) {
            itemsIndexed(apps, key = { _, app -> app.key }) { i, app ->
                AppRow(
                    label = app.fullLabel, note = notes[app.pkg], moving = app.key == movingKey,
                    modifier = if (i == 0) Modifier.focusRequester(firstApp) else Modifier,
                    onClick = { a.onLaunch(app) }, onLongClick = { a.onMenu(app) },
                ) { AppIcon(app) }
            }
            item(key = "__settings") {
                AppRow(
                    label = "Salon ayarları", note = if (model.updateAvailable) "Güncelleme var" else null, moving = false,
                    modifier = if (apps.isEmpty()) Modifier.focusRequester(firstApp) else Modifier,
                    onClick = a.onSettings, onLongClick = null,
                ) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF26262B)), contentAlignment = Alignment.Center) {
                        Image(painterResource(R.mipmap.ic_launcher), null, Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)))
                    }
                }
            }
        }
    }
}

/** Kendi dakika sayacı olan saat: dakika değişince yalnızca bu bölüm yeniden çizilir. */
@Composable
private fun Clock(model: HomeModel) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    @Suppress("UNUSED_VARIABLE") val v = model.settingsVersion
    Text(clock(now, model.store.use24h), fontFamily = DmSerif, fontSize = 46.sp, lineHeight = 48.sp, color = Palette.text)
    Text(
        longDate(now).uppercase(TR), fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.4.sp,
        color = Palette.red, modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
private fun WeatherLine(model: HomeModel) {
    val w = model.weather ?: return
    if (!model.store.showWeather) return
    val (icon, desc) = WeatherRepo.describe(w.code, w.isDay)
    val tomorrow = w.days.getOrNull(1)
    Text(
        "$icon ${w.temp}° $desc" + (tomorrow?.let { "  ·  yarın ${it.min}°/${it.max}°" } ?: ""),
        fontFamily = Manrope, fontSize = 12.sp, color = Palette.text, maxLines = 1, modifier = Modifier.padding(top = 10.dp),
    )
}

@Composable
private fun Markets(model: HomeModel) {
    val quotes = model.quotes
    if (quotes.isEmpty() || !model.store.showMarkets) return
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        quotes.take(4).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { q -> MarketCell(q, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MarketCell(q: Quote, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(q.label.replace("Gram altın", "Altın").replace("BIST 100", "BIST"), fontFamily = Manrope, fontSize = 12.sp,
            color = Palette.dim, modifier = Modifier.weight(1f), maxLines = 1)
        Text(price(q.price), fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Palette.text)
        Text(if (q.changePct >= 0) " ▲" else " ▼", fontSize = 9.sp, color = if (q.changePct >= 0) Palette.up else Palette.down)
    }
}

/** Uygulama satırı: seçilince Netflix kırmızısı zemin. Gölge/parlama yok (zayıf cihazlarda akıcı kalsın). */
@Composable
private fun AppRow(
    label: String,
    note: String?,
    moving: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    icon: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent, contentColor = Palette.text,
            focusedContainerColor = Palette.red, focusedContentColor = Color.White,
        ),
        // Büyüme animasyonu yok: gezinirken her satırda anında kırmızı, hiçbir animasyon hesaplanmaz
        scale = ClickableSurfaceDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f),
        border = ClickableSurfaceDefaults.border(
            border = if (moving) Border(BorderStroke(2.dp, Color.White), shape = shape) else Border.None,
            focusedBorder = if (moving) Border(BorderStroke(2.dp, Color.White), shape = shape) else Border.None,
        ),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(58.dp).height(33.dp).clip(RoundedCornerShape(6.dp))) { icon() }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!note.isNullOrBlank()) {
                    Text(if (moving) "▲ ▼ ile taşı · OK ile bitir" else note, fontFamily = Manrope, fontSize = 10.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
                } else if (moving) {
                    Text("▲ ▼ ile taşı · OK ile bitir", fontFamily = Manrope, fontSize = 10.sp, modifier = Modifier.padding(top = 1.dp))
                }
            }
        }
    }
}

/**
 * Uygulamanın TV için hazırladığı yatay logosu (banner, keskin ve tek tip); yoksa simgesi koyu bir kartın ortasında.
 * Ayarlar uygulamasında dişli.
 */
@Composable
private fun AppIcon(app: AppEntry) {
    val m = Modifier.fillMaxSize()
    when {
        app.pkg.contains("tv.settings") || app.pkg == "com.android.settings" ->
            Box(m.background(Color(0xFF3A3A40)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Settings, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
        app.banner != null -> BitmapImage(app.banner, m)
        app.icon != null -> Box(m.background(Color(0xFF26262B)), contentAlignment = Alignment.Center) {
            BitmapImage(app.icon, Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)))
        }
        else -> Box(m.background(Color(app.color)))
    }
}
