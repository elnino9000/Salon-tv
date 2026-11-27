package com.salon.tv.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import androidx.tv.material3.Text

private val Ink = Color(0xFF08060E)

/**
 * Görünüm 1 — Sinema: arkada seçili içeriğin büyük görseli, solda başlık ve "İzle",
 * altta yuvarlak uygulama simgeleri ve "Senin için" satırı. İçerik satırına inince sayfa yukarı kayar.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CinemaHome(
    d: HomeData,
    a: HomeActions,
    firstApp: FocusRequester,
    appsRow: LazyListState,
    movingKey: String?,
) {
    var hero by remember { mutableIntStateOf(0) }
    var contentFocused by remember { mutableStateOf(false) }
    val feature = d.features.getOrNull(hero) ?: d.features.firstOrNull()
    val lift by animateDpAsState(if (contentFocused) 128.dp else 0.dp, tween(350), label = "lift")

    Box(Modifier.fillMaxSize().background(Ink)) {
        // Arka plan: seçili içeriğin görseli, yumuşak geçişle
        Crossfade(feature, animationSpec = tween(600), label = "hero") { f ->
            Img(f?.image, Modifier.fillMaxSize(), fallback = f?.fallback)
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(0f to Ink.copy(alpha = 0.92f), 0.42f to Ink.copy(alpha = 0.55f), 0.72f to Color.Transparent)
            )
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.36f to Color.Transparent, 0.8f to Ink)))

        Column(Modifier.fillMaxSize().offset(y = -lift)) {
            Spacer(Modifier.height(92.dp))
            // ---- Öne çıkan içerik
            Column(Modifier.padding(start = 42.dp).width(470.dp).height(196.dp).alpha(1f - lift.value / 160f)) {
                if (feature != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SourceBadge(feature.source, 17.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            (if (feature.source == Source.YOUTUBE) "YouTube · " else "Netflix · ") + feature.tag,
                            fontFamily = Outfit, fontSize = 12.sp, letterSpacing = 1.2.sp, color = Color(0xFFFFD38A), maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (feature.logo != null) {
                        Img(feature.logo, Modifier.height(78.dp).width(300.dp), contentScale = ContentScale.Fit, alignment = Alignment.CenterStart)
                    } else {
                        Text(
                            feature.title, fontFamily = Outfit, fontWeight = FontWeight.Bold, color = Color.White,
                            fontSize = if (feature.title.length > 48) 28.sp else 36.sp,
                            lineHeight = if (feature.title.length > 48) 31.sp else 39.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(feature.subtitle, fontFamily = Outfit, fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Pill("▶  İzle", primary = true) { a.onFeature(feature) }
                        Pill(if (feature.source == Source.YOUTUBE) "YouTube'u aç" else "Netflix'i aç", primary = false) { a.onSource(feature.source) }
                    }
                } else {
                    Text(
                        "İyi akşamlar, ${d.name}", fontFamily = Outfit, fontWeight = FontWeight.Bold, fontSize = 38.sp, color = Color.White,
                    )
                    Text("Öneriler yükleniyor…", fontFamily = Outfit, fontSize = 14.sp, color = Color.White.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.height(24.dp))

            // ---- Uygulamalar
            Text("Uygulamaların", fontFamily = Outfit, fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f), modifier = Modifier.padding(start = 42.dp))
            LazyRow(
                state = appsRow,
                contentPadding = PaddingValues(horizontal = 30.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRestorer { firstApp }
                    .onPreviewKeyEvent { e -> moveKeys(e.type, e.key, movingKey, a, horizontal = true) },
            ) {
                itemsIndexed(d.apps, key = { _, app -> app.key }) { i, app ->
                    AppTile(
                        app.label, 56.dp, app.key == movingKey,
                        if (i == 0) Modifier.focusRequester(firstApp) else Modifier,
                        onClick = { a.onLaunch(app) }, onLongClick = { a.onMenu(app) },
                    ) { AppIcon(app) }
                }
                item(key = "__settings") {
                    AppTile(
                        if (d.updateAvailable) "Güncelleme var" else "Salon ayarları", 56.dp, false,
                        if (d.apps.isEmpty()) Modifier.focusRequester(firstApp) else Modifier,
                        onClick = a.onSettings, onLongClick = null,
                    ) { SalonArt(dot = d.updateAvailable) }
                }
            }

            // ---- Senin için
            Text("Senin için", fontFamily = Outfit, fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f), modifier = Modifier.padding(start = 42.dp, top = 2.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 42.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth().onFocusChanged { contentFocused = it.hasFocus },
            ) {
                itemsIndexed(d.features, key = { _, f -> f.key }) { i, f ->
                    ContentCard(f, Modifier.onFocusChanged { if (it.isFocused) hero = i }) { a.onFeature(f) }
                }
            }
        }

        // ---- Üst çubuk (kaymaz)
        TopBar(d, a, Modifier.padding(start = 42.dp, end = 42.dp, top = 22.dp))
    }
}

@Composable
private fun TopBar(d: HomeData, a: HomeActions, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFFF6A88), Color(0xFFFF99AC)))),
            contentAlignment = Alignment.Center,
        ) { Text(d.name.take(1).uppercase(TR), fontFamily = Outfit, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White) }
        Spacer(Modifier.width(12.dp))
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            NavPill("Ana sayfa", selected = true) {}
            NavPill("Uygulamalar", selected = false, onClick = a.onAllApps)
            NavPill(if (d.updateAvailable) "Ayarlar •" else "Ayarlar", selected = false, onClick = a.onSettings)
        }
        Spacer(Modifier.weight(1f))
        if (d.showWeather && d.weather != null) {
            Text(weatherLine(d.weather), fontFamily = Outfit, fontSize = 13.sp, color = Color.White)
            Spacer(Modifier.width(18.dp))
        }
        if (d.showMarkets && d.quotes.isNotEmpty()) {
            Text(marketLine(d.quotes, Color.White.copy(alpha = 0.7f), Color.White), fontFamily = Outfit, fontSize = 13.sp, maxLines = 1)
            Spacer(Modifier.width(18.dp))
        }
        Text(clock(d.now, d.use24h), fontFamily = Outfit, fontWeight = FontWeight.Medium, fontSize = 17.sp, color = Color.White)
    }
}

@Composable
private fun NavPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Color.White.copy(alpha = 0.9f) else Color.Transparent,
            contentColor = if (selected) Color(0xFF111111) else Color.White.copy(alpha = 0.85f),
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
    ) {
        Text(text, fontFamily = Outfit, fontWeight = FontWeight.Medium, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 15.dp, vertical = 6.dp))
    }
}

@Composable
private fun Pill(text: String, primary: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (primary) Color.White else Color.White.copy(alpha = 0.18f),
            contentColor = if (primary) Color(0xFF111111) else Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, Color.White.copy(alpha = 0.5f)), inset = (-3).dp)),
    ) {
        Text(text, fontFamily = Outfit, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp))
    }
}

/** "Senin için" kartı: 16:9 görsel, köşede kaynak rozeti; Netflix'te sıra numarası. */
@Composable
private fun ContentCard(f: Feature, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.width(216.dp).height(122.dp),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color(0xFF1C1C22), focusedContainerColor = Color(0xFF1C1C22)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = shape)),
        glow = ClickableSurfaceDefaults.glow(focusedGlow = Glow(Color.Black.copy(alpha = 0.6f), 16.dp)),
    ) {
        Box(Modifier.fillMaxSize()) {
            Img(f.thumb ?: f.image, Modifier.fillMaxSize(), fallback = f.fallback)
            Box(Modifier.align(Alignment.TopStart).padding(8.dp)) { SourceBadge(f.source, 16.dp) }
        }
    }
}

/** Taşıma kipi: yön tuşları kutuyu kaydırır, OK/Geri bitirir. */
fun moveKeys(type: KeyEventType, key: Key, movingKey: String?, a: HomeActions, horizontal: Boolean): Boolean {
    val k = movingKey ?: return false
    if (type == KeyEventType.KeyDown) {
        when (key) {
            Key.DirectionLeft -> if (horizontal) a.onMove(k, -1)
            Key.DirectionRight -> if (horizontal) a.onMove(k, 1)
            Key.DirectionUp -> if (!horizontal) a.onMove(k, -1)
            Key.DirectionDown -> if (!horizontal) a.onMove(k, 1)
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Back -> a.onMoveDone()
            else -> {}
        }
    }
    return true
}
