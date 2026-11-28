package com.salon.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.salon.tv.Model
import com.salon.tv.data.MarketRepo
import com.salon.tv.data.NfTitle
import com.salon.tv.data.Quote
import com.salon.tv.data.WeatherRepo
import kotlinx.coroutines.delay
import java.time.LocalDateTime

private val SafeH = 48.dp
private val SafeV = 27.dp
private val Card = RoundedCornerShape(14.dp)

private val TABS = listOf(
    "tr_tv" to "Türkiye · Dizi",
    "tr_film" to "Türkiye · Film",
    "world_tv" to "Dünya · Dizi",
    "world_film" to "Dünya · Film",
)

class Actions(val onTitle: (NfTitle) -> Unit, val onPhotos: () -> Unit, val onSettings: () -> Unit)

/**
 * Tek ekran: solda saat, hava ve piyasalar; sağda Netflix Top 10.
 * Görsel yok, animasyon yok: kumandayla gezinirken yalnızca seçili satırın rengi değişir.
 */
@Composable
fun Screen(model: Model, a: Actions, firstRow: FocusRequester) {
    Row(
        Modifier.fillMaxSize().background(Palette.bg).padding(horizontal = SafeH, vertical = SafeV),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Column(Modifier.width(380.dp).fillMaxHeight()) {
            Header(model)
            Spacer(Modifier.height(12.dp))
            WeatherCard(model)
            Spacer(Modifier.height(10.dp))
            Markets(model)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill("Fotoğraf gösterisi", a.onPhotos)
                Pill(if (model.updateAvailable.isNotEmpty()) "Ayarlar · Güncelleme var" else "Ayarlar", a.onSettings)
            }
        }
        NetflixPanel(model.netflix, a.onTitle, firstRow, Modifier.weight(1f).fillMaxHeight())
    }
}

// ---------------------------------------------------------------- Sol: saat, hava, piyasa

@Composable
private fun Header(model: Model) {
    // Saat kendi sayacıyla yalnızca kendini yeniden çizer
    val now by produceState(LocalDateTime.now()) {
        while (true) { value = LocalDateTime.now(); delay(1_000L * (60 - value.second).coerceAtLeast(1)) }
    }
    Column {
        Text(greeting(now.hour, model.store.name), color = Palette.dim, fontFamily = Manrope, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(clock(now, model.store.use24h), color = Palette.text, fontFamily = DmSerif, fontSize = 52.sp, lineHeight = 54.sp)
        Text(longDate(now).uppercase(TR), color = Palette.red, fontFamily = Manrope, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
    }
}

@Composable
private fun WeatherCard(model: Model) {
    val w = model.weather
    Column(Modifier.fillMaxWidth().background(Palette.card, Card).padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (w == null) {
            Text("Hava durumu yükleniyor…", color = Palette.dim, fontFamily = Manrope, fontSize = 14.sp)
            return@Column
        }
        val (icon, desc) = WeatherRepo.describe(w.code, w.isDay)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 34.sp)
            Spacer(Modifier.width(10.dp))
            Text("${w.temp}°", color = Palette.text, fontFamily = Manrope, fontSize = 40.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(desc, color = Palette.text, fontFamily = Manrope, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("${w.place} · hissedilen ${w.feels}°", color = Palette.dim, fontFamily = Manrope, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        val today = LocalDateTime.now().toLocalDate()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            w.days.take(4).forEach { d ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dayName(d.date, today).replaceFirstChar { it.titlecase(TR) }, color = Palette.dim, fontFamily = Manrope, fontSize = 11.sp)
                    Text(WeatherRepo.describe(d.code).first, fontSize = 16.sp)
                    Text("${d.max}° / ${d.min}°", color = Palette.text, fontFamily = Manrope, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun Markets(model: Model) {
    val q = model.quotes
    Column(Modifier.fillMaxWidth().background(Palette.card, Card).padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (q.isEmpty()) {
            Text("Piyasa verileri yükleniyor…", color = Palette.dim, fontFamily = Manrope, fontSize = 14.sp)
            return@Column
        }
        q.chunked(2).forEachIndexed { i, pair ->
            if (i > 0) Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                pair.forEach { MarketCell(it, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (MarketRepo.bistOpen()) "BIST açık · ~15 dk gecikmeli" else "BIST kapalı · son kapanış",
            color = Palette.dim, fontFamily = Manrope, fontSize = 10.sp,
        )
    }
}

@Composable
private fun MarketCell(q: Quote, modifier: Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(q.label, color = Palette.dim, fontFamily = Manrope, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(6.dp))
            Text(percent(q.changePct), color = if (q.changePct >= 0) Palette.up else Palette.down, fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Text(price(q.price) + if (q.unit == "₺") " ₺" else "", color = Palette.text, fontFamily = Manrope, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------------------------------------------------------------- Sağ: Netflix Top 10

@Composable
private fun NetflixPanel(all: List<NfTitle>, onTitle: (NfTitle) -> Unit, firstRow: FocusRequester, modifier: Modifier) {
    var tab by remember { mutableIntStateOf(0) }
    var focused by remember { mutableStateOf<NfTitle?>(null) }
    val list = remember(all, tab) { all.filter { it.list == TABS[tab].first }.sortedBy { it.rank }.take(10) }

    Column(modifier.background(Palette.card, Card).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("NETFLIX", color = Palette.red, fontFamily = Manrope, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Spacer(Modifier.width(8.dp))
            Text("Top 10 · bu hafta", color = Palette.dim, fontFamily = Manrope, fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
        // Sekmeler: üstüne gelmek yeterli, OK gerekmez
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TABS.forEachIndexed { i, (_, label) ->
                Chip(label, selected = i == tab, onFocus = { tab = i })
            }
        }
        Spacer(Modifier.height(8.dp))
        if (list.isEmpty()) {
            Text("Liste yükleniyor…", color = Palette.dim, fontFamily = Manrope, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
        } else {
            list.forEachIndexed { i, t ->
                TitleRow(t, onTitle, onFocus = { focused = t }, modifier = if (i == 0) Modifier.focusRequester(firstRow) else Modifier)
            }
        }
        Spacer(Modifier.weight(1f))
        Details(focused?.takeIf { it in list } ?: list.firstOrNull())
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onFocus: () -> Unit) {
    Surface(
        onClick = onFocus,
        modifier = Modifier.onFocusChanged { if (it.isFocused) onFocus() },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        scale = ClickableSurfaceDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Palette.cardHi else Color.Transparent,
            focusedContainerColor = Palette.red,
            contentColor = if (selected) Palette.text else Palette.dim,
            focusedContentColor = Color.White,
        ),
    ) {
        Text(label, fontFamily = Manrope, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

@Composable
private fun TitleRow(t: NfTitle, onTitle: (NfTitle) -> Unit, onFocus: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = { onTitle(t) },
        modifier = modifier.fillMaxWidth().height(29.dp).onFocusChanged { if (it.isFocused) onFocus() },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
        scale = ClickableSurfaceDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Palette.red,
            contentColor = Palette.text,
            focusedContentColor = Color.White,
        ),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${t.rank}", fontFamily = DmSerif, fontSize = 17.sp, modifier = Modifier.width(26.dp))
            Text(t.name, fontFamily = Manrope, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            t.imdb?.let { Text("★ ${imdb(it)}", fontFamily = Manrope, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF5C518)) }
        }
    }
}

@Composable
private fun Details(t: NfTitle?) {
    Box(Modifier.fillMaxWidth().height(78.dp).border(1.dp, Palette.line, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        if (t == null) return@Box
        Column {
            val meta = listOfNotNull(
                t.genre.ifEmpty { null },
                if (t.tv && t.seasons > 0) "${t.seasons} sezon" else null,
                t.year.ifEmpty { null },
                t.age.ifEmpty { null },
            ).joinToString(" · ")
            Text(meta, color = Palette.dim, fontFamily = Manrope, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.desc, color = Palette.text, fontFamily = Manrope, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Pill(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        scale = ClickableSurfaceDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Palette.card,
            focusedContainerColor = Palette.red,
            contentColor = Palette.text,
            focusedContentColor = Color.White,
        ),
    ) {
        Text(label, fontFamily = Manrope, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp))
    }
}
