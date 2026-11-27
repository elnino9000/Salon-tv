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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.tv.material3.Glow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.geometry.Offset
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
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.salon.tv.data.AppEntry
import com.salon.tv.data.NfTitle
import com.salon.tv.data.Quote
import com.salon.tv.data.Suggest
import com.salon.tv.data.Weather
import com.salon.tv.data.YtVideo
import java.time.LocalDateTime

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
    val youtubeInstalled: Boolean = false,
    val videos: List<YtVideo> = emptyList(),
    val channelCount: Int = 0,
    val netflixInstalled: Boolean = false,
    val netflix: List<NfTitle> = emptyList(),
)

class HomeActions(
    val onLaunch: (AppEntry) -> Unit,
    val onMenu: (AppEntry) -> Unit,
    val onMove: (key: String, delta: Int) -> Unit,
    val onMoveDone: () -> Unit,
    val onSettings: () -> Unit,
    val onVideo: (YtVideo) -> Unit = {},
    val onYouTube: () -> Unit = {},
    val onNetflix: (NfTitle?) -> Unit = {},
)

@Composable
fun HomeScreen(
    state: HomeState,
    rowState: LazyListState,
    firstTile: FocusRequester,
    movingKey: String?,
    actions: HomeActions,
) {
    val glow = Palette.glow
    Box(Modifier.fillMaxSize().background(Palette.bg)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(glow, radius = size.height * 0.42f, center = Offset(size.width * 1.0f, size.height * 1.08f))
        }
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 10.dp)) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LeftColumn(state, Modifier.width(300.dp).fillMaxHeight())
                // Orta: YouTube (kurulu değilse "şimdi ne açsam" kartı)
                if (state.youtubeInstalled) {
                    YouTubeCard(state.videos, state.channelCount, actions.onVideo, actions.onYouTube, Modifier.weight(1f).fillMaxHeight())
                } else {
                    HeroCard(state.pick, Modifier.weight(1f).fillMaxHeight(), actions.onLaunch)
                }
                // Sağ: Netflix (kurulu değilse öneri kartı, o da ortadaysa boş geçilir)
                if (state.netflixInstalled) {
                    NetflixCard(state.netflix, actions.onNetflix, Modifier.weight(1f).fillMaxHeight())
                } else if (state.youtubeInstalled) {
                    HeroCard(state.pick, Modifier.weight(1f).fillMaxHeight(), actions.onLaunch)
                }
            }
            Spacer(Modifier.height(12.dp))
            Box {
                AppRow(state.apps, state.updateAvailable, rowState, firstTile, movingKey, actions)
                if (movingKey != null) {
                    Text(
                        "◀ ▶ ile taşı · OK ile bitir", fontSize = 12.sp, color = Palette.accent,
                        modifier = Modifier.offset(y = (-16).dp).padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Öneri kartı (YouTube/Netflix yoksa)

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
                    app.label,
                    fontSize = when {
                        app.label.length <= 7 -> 46.sp
                        app.label.length <= 10 -> 36.sp
                        else -> 28.sp
                    },
                    fontWeight = FontWeight.Black,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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

// ---------------------------------------------------------------- Uygulamalar

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AppRow(
    apps: List<AppEntry>,
    updateAvailable: Boolean,
    rowState: LazyListState,
    firstTile: FocusRequester,
    movingKey: String?,
    actions: HomeActions,
) {
    LazyRow(
        state = rowState,
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .focusRestorer { firstTile }
            .onPreviewKeyEvent { e ->
                // Taşıma kipi: sol/sağ kutuyu kaydırır, OK/Geri bitirir
                val key = movingKey ?: return@onPreviewKeyEvent false
                if (e.type == KeyEventType.KeyDown) {
                    when (e.key) {
                        Key.DirectionLeft -> actions.onMove(key, -1)
                        Key.DirectionRight -> actions.onMove(key, 1)
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Back -> actions.onMoveDone()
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
                onClick = { actions.onLaunch(app) },
                onLongClick = { actions.onMenu(app) },
            )
        }
        item(key = "__settings") {
            Tile(
                label = if (updateAvailable) "Güncelleme var" else "Salon ayarları",
                moving = false,
                modifier = if (apps.isEmpty()) Modifier.focusRequester(firstTile) else Modifier,
                onClick = actions.onSettings,
                onLongClick = null,
            ) { GearArt(updateAvailable) }
        }
    }
}

private const val TILE_W = 164
private const val TILE_H = 92 // 16:9, Android TV uygulama görseli oranı

/**
 * Apple TV / Google TV tarzı kutu: tamamı uygulamanın kendi görseli, çerçeve ve yazı yok.
 * Seçili olan büyür, gölgelenir ve tam parlaklıkta görünür; adı altında belirir. Diğerleri hafif söner.
 */
@Composable
private fun Tile(
    label: String,
    moving: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    art: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.width(TILE_W.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Card(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = Modifier
                .width(TILE_W.dp)
                .height(TILE_H.dp)
                .onFocusChanged { focused = it.isFocused },
            shape = CardDefaults.shape(shape),
            colors = CardDefaults.colors(containerColor = Palette.card, focusedContainerColor = Palette.card),
            scale = CardDefaults.scale(focusedScale = if (moving) 1.14f else 1.1f),
            border = CardDefaults.border(
                border = if (moving) Border(BorderStroke(2.dp, Palette.accent), shape = shape) else Border.None,
                focusedBorder = if (moving) Border(BorderStroke(2.dp, Palette.accent), shape = shape) else Border.None,
            ),
            glow = CardDefaults.glow(focusedGlow = Glow(elevationColor = Color.Black, elevation = 18.dp)),
        ) {
            Box(Modifier.fillMaxSize().alpha(if (focused || moving) 1f else 0.72f)) { art() }
        }
        Text(
            label,
            fontSize = 13.sp,
            color = Palette.text.copy(alpha = if (focused || moving) 0.95f else 0f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun AppTile(app: AppEntry, moving: Boolean, modifier: Modifier, onClick: () -> Unit, onLongClick: () -> Unit) {
    val settingsApp = app.pkg.contains("tv.settings") || app.pkg == "com.android.settings"
    Tile(app.fullLabel, moving, modifier, onClick, onLongClick) {
        when {
            settingsApp -> GearArt(false)
            // Uygulamanın TV için yüklediği orijinal yatay görsel (logo)
            app.banner != null -> Image(app.banner, app.fullLabel, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            // Görseli yoksa: uygulamanın kendi simgesi, simgenin renginden hafif bir zemin üzerinde
            else -> Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(listOf(Color(app.color).copy(alpha = 0.55f), Palette.card))
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (app.icon != null) {
                    Image(app.icon, app.fullLabel, Modifier.size(56.dp))
                } else {
                    Text(app.fullLabel, fontSize = 15.sp, color = Palette.text, fontWeight = FontWeight.Medium, maxLines = 2)
                }
            }
        }
    }
}

/** Ayarlar: gri degrade üzerinde büyük dişli (Apple TV'deki ayarlar simgesi gibi). */
@Composable
private fun GearArt(update: Boolean) {
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF8E8E93), Color(0xFF48484A)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Settings, contentDescription = null, tint = Color(0xFFF2F2F7), modifier = Modifier.size(50.dp))
        if (update) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(8.dp).size(12.dp).clip(CircleShape).background(Palette.accent)
            )
        }
    }
}
