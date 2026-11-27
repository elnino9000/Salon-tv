package com.salon.tv.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.salon.tv.data.AppEntry

private val Panel = Color(0xFF0A1012)
private val Dim = Color(0xFF8C979B)

/**
 * Görünüm 2 — Fiyort: solda seçili içeriğin büyük görseli ve başlığı,
 * sağda saat, hava, piyasalar ve alt alta uygulamalar.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun FjordHome(
    d: HomeData,
    a: HomeActions,
    firstApp: FocusRequester,
    list: LazyListState,
    movingKey: String?,
) {
    var hero by remember { mutableIntStateOf(0) }
    val feature = d.features.getOrNull(hero) ?: d.features.firstOrNull()

    Row(Modifier.fillMaxSize().background(Panel)) {
        // ---------------------------------------------------------- Sol: görsel
        Box(Modifier.weight(1f).fillMaxHeight()) {
            Crossfade(feature, animationSpec = tween(600), label = "hero") { f ->
                Img(f?.image, Modifier.fillMaxSize(), fallback = f?.fallback)
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Panel.copy(alpha = 0.95f))))
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0.78f to Color.Transparent, 1f to Panel)))

            Column(Modifier.align(Alignment.BottomStart).padding(start = 40.dp, bottom = 28.dp, end = 40.dp)) {
                if (feature != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SourceBadge(feature.source, 17.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(feature.tag, fontFamily = Manrope, fontSize = 12.sp, color = Color.White.copy(alpha = 0.9f), maxLines = 1)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (feature.logo != null) {
                        Img(feature.logo, Modifier.height(72.dp).width(300.dp), contentScale = ContentScale.Fit, alignment = Alignment.CenterStart)
                    } else {
                        Text(
                            feature.title, fontFamily = DmSerif, color = Color.White,
                            fontSize = if (feature.title.length > 48) 28.sp else 36.sp,
                            lineHeight = if (feature.title.length > 48) 31.sp else 38.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(feature.subtitle, fontFamily = Manrope, fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f), maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        onClick = { a.onFeature(feature) },
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = Color.White.copy(alpha = 0.2f), contentColor = Color.White,
                            focusedContainerColor = Color.White, focusedContentColor = Color(0xFF111111),
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                    ) {
                        Text(
                            if (feature.source == Source.YOUTUBE) "▶  YouTube'da izle" else "▶  Netflix'te aç",
                            fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                        )
                    }
                }
                // Diğer öneriler: üzerine gelince büyük görsel değişir
                if (d.features.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(top = 16.dp, bottom = 4.dp, end = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(d.features, key = { _, f -> f.key }) { i, f ->
                            Thumb(f, i == hero, Modifier.onFocusChanged { if (it.isFocused) hero = i }) { a.onFeature(f) }
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------- Sağ: panel
        Column(Modifier.width(300.dp).fillMaxHeight().padding(start = 22.dp, end = 22.dp, top = 26.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(clock(d.now, d.use24h), fontFamily = DmSerif, fontSize = 44.sp, lineHeight = 46.sp, color = Color.White)
                Spacer(Modifier.weight(1f))
                Text(d.now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d", TR)), fontFamily = Manrope, fontSize = 12.sp, color = Dim, modifier = Modifier.padding(bottom = 8.dp))
            }
            if (d.showWeather && d.weather != null) {
                val w = d.weather
                val tomorrow = w.days.getOrNull(1)
                Text(
                    weatherLine(w) + (tomorrow?.let { "  ·  yarın ${it.min}°/${it.max}°" } ?: ""),
                    fontFamily = Manrope, fontSize = 12.sp, color = Color.White, modifier = Modifier.padding(top = 6.dp), maxLines = 1,
                )
            }
            if (d.showMarkets && d.quotes.isNotEmpty()) {
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    d.quotes.take(4).chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            row.forEach { q ->
                                Row(Modifier.weight(1f)) {
                                    Text(q.label.replace("Gram altın", "Altın").replace("BIST 100", "BIST"), fontFamily = Manrope, fontSize = 12.sp, color = Dim, modifier = Modifier.weight(1f))
                                    Text(price(q.price), fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                                    Text(if (q.changePct >= 0) " ▲" else " ▼", fontSize = 10.sp, color = if (q.changePct >= 0) Up else Down)
                                }
                            }
                        }
                    }
                }
            }
            Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(Color(0xFF1F2A2E)))

            LazyColumn(
                state = list,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(bottom = 24.dp, top = 2.dp),
                modifier = Modifier
                    .focusRestorer { firstApp }
                    .onPreviewKeyEvent { e -> moveKeys(e.type, e.key, movingKey, a, horizontal = false) },
            ) {
                itemsIndexed(d.apps, key = { _, app -> app.key }) { i, app ->
                    AppRow(
                        app, d.appNotes[app.pkg], app.key == movingKey,
                        if (i == 0) Modifier.focusRequester(firstApp) else Modifier,
                        onClick = { a.onLaunch(app) }, onLongClick = { a.onMenu(app) },
                    ) { AppIcon(app) }
                }
                item(key = "__settings") {
                    AppRow(
                        null, if (d.updateAvailable) "Güncelleme var" else null, false,
                        if (d.apps.isEmpty()) Modifier.focusRequester(firstApp) else Modifier,
                        onClick = a.onSettings, onLongClick = null, label = "Salon ayarları",
                    ) { SalonArt(dot = d.updateAvailable) }
                }
            }
        }
    }
}

@Composable
private fun AppRow(
    app: AppEntry?,
    note: String?,
    moving: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    label: String = app?.fullLabel ?: "",
    icon: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent, contentColor = Color(0xFFF1F1F1),
            focusedContainerColor = Color.White, focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
        border = ClickableSurfaceDefaults.border(
            border = if (moving) Border(BorderStroke(2.dp, Color(0xFFFFC46E)), shape = shape) else Border.None,
            focusedBorder = if (moving) Border(BorderStroke(2.dp, Color(0xFFFFC46E)), shape = shape) else Border.None,
        ),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))) { icon() }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!note.isNullOrBlank()) {
                    Text(note, fontFamily = Manrope, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
                }
            }
        }
    }
}

@Composable
private fun Thumb(f: Feature, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.width(92.dp).height(52.dp),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color(0xFF1C1C22), focusedContainerColor = Color(0xFF1C1C22)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
        border = ClickableSurfaceDefaults.border(
            border = if (selected) Border(BorderStroke(1.5.dp, Color.White.copy(alpha = 0.6f)), shape = shape) else Border.None,
            focusedBorder = Border(BorderStroke(2.5.dp, Color.White), shape = shape),
        ),
        glow = ClickableSurfaceDefaults.glow(focusedGlow = Glow(Color.Black.copy(alpha = 0.5f), 10.dp)),
    ) {
        Img(f.thumb ?: f.image, Modifier.fillMaxSize(), fallback = f.fallback)
    }
}
