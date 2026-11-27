package com.salon.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.salon.tv.data.NfTitle
import com.salon.tv.data.YtVideo
import java.time.Duration
import java.time.OffsetDateTime

private val YtRed = Color(0xFFFF0033)
private val NfRed = Color(0xFFE50914)
private val Condensed = FontFamily(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD))

// ---------------------------------------------------------------- Logolar

/** YouTube logosu: kırmızı yuvarlak köşeli kutuda beyaz üçgen + yazı. */
@Composable
fun YouTubeLogo(height: Dp = 24.dp, dark: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.height(height).width(height * 1.42f)) {
            drawRoundRect(YtRed, cornerRadius = CornerRadius(size.height * 0.28f))
            val p = Path().apply {
                moveTo(size.width * 0.40f, size.height * 0.28f)
                lineTo(size.width * 0.66f, size.height * 0.50f)
                lineTo(size.width * 0.40f, size.height * 0.72f)
                close()
            }
            drawPath(p, Color.White)
        }
        Spacer(Modifier.width(height * 0.18f))
        Text(
            "YouTube",
            fontSize = (height.value * 0.95f).sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = if (dark) Color.White else Color(0xFF0F0F0F),
        )
    }
}

/** Netflix yazısı: kırmızı, dar ve kalın. */
@Composable
fun NetflixLogo(size: Int = 30) {
    Text(
        "NETFLIX",
        style = TextStyle(
            fontFamily = Condensed,
            fontSize = size.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.5.sp,
            color = NfRed,
            shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 6f),
        ),
    )
}

// ---------------------------------------------------------------- Ortak

@Composable
private fun FocusCard(
    onClick: () -> Unit,
    modifier: Modifier,
    radius: Dp = 12.dp,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = CardDefaults.shape(shape),
        colors = CardDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.White.copy(alpha = 0.08f)),
        scale = CardDefaults.scale(focusedScale = 1.04f),
        border = CardDefaults.border(focusedBorder = Border(BorderStroke(2.5.dp, Color.White), shape = shape)),
        glow = CardDefaults.glow(),
    ) { content() }
}

private fun ago(t: OffsetDateTime): String {
    val d = Duration.between(t, OffsetDateTime.now())
    return when {
        d.toMinutes() < 60 -> "${d.toMinutes().coerceAtLeast(1)} dk önce"
        d.toHours() < 24 -> "${d.toHours()} saat önce"
        d.toDays() < 7 -> "${d.toDays()} gün önce"
        d.toDays() < 30 -> "${d.toDays() / 7} hafta önce"
        else -> "${d.toDays() / 30} ay önce"
    }
}

private fun views(n: Long): String = when {
    n >= 1_000_000 -> "%.1f Mn".format(TR, n / 1_000_000.0).replace(",0 ", " ")
    n >= 1_000 -> "${n / 1_000} B"
    n > 0 -> "$n"
    else -> ""
}.let { if (it.isEmpty()) "" else "$it görüntüleme" }

// ---------------------------------------------------------------- YouTube kartı

@Composable
fun YouTubeCard(
    videos: List<YtVideo>,
    channelCount: Int,
    onVideo: (YtVideo) -> Unit,
    onOpenApp: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF0F0F0F))
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)) {
            YouTubeLogo(22.dp)
            Spacer(Modifier.weight(1f))
            Text(if (videos.isEmpty()) "" else "Kanallarından yeni", fontSize = 12.sp, color = Color(0xFFAAAAAA))
        }
        if (videos.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                Text(
                    if (channelCount == 0) "Takip ettiğin kanalları telefondaki Salon sayfasından ekle; en yeni videoları burada görürsün."
                    else "Videolar yükleniyor…",
                    fontSize = 15.sp, color = Color(0xFFDDDDDD), modifier = Modifier.padding(horizontal = 6.dp),
                )
                Spacer(Modifier.height(14.dp))
                FocusCard(onOpenApp, Modifier.fillMaxWidth().height(48.dp), radius = 24.dp) {
                    Box(Modifier.fillMaxSize().background(YtRed), contentAlignment = Alignment.Center) {
                        Text("▶  YouTube'u aç", fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Medium)
                    }
                }
            }
            return@Column
        }
        val first = videos.first()
        FocusCard({ onVideo(first) }, Modifier.fillMaxWidth()) {
            Column(Modifier.padding(4.dp)) {
                AsyncImage(
                    model = "https://i.ytimg.com/vi/${first.id}/hqdefault.jpg",
                    contentDescription = first.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Color(0xFF272727)),
                )
                Text(
                    first.title, fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.Medium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    listOf(first.channel, views(first.views), ago(first.published)).filter { it.isNotEmpty() }.joinToString(" · "),
                    fontSize = 11.sp, color = Color(0xFFAAAAAA), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        videos.drop(1).take(2).forEach { v ->
            FocusCard({ onVideo(v) }, Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = v.thumb, contentDescription = v.title, contentScale = ContentScale.Crop,
                        modifier = Modifier.width(88.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(Color(0xFF272727)),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(v.title, fontSize = 12.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                        Text("${v.channel} · ${ago(v.published)}", fontSize = 10.sp, color = Color(0xFFAAAAAA), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Netflix kartı

@Composable
fun NetflixCard(
    titles: List<NfTitle>,
    onTitle: (NfTitle?) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)) {
            NetflixLogo(28)
            Spacer(Modifier.weight(1f))
            Text("Türkiye'de bu hafta", fontSize = 12.sp, color = Color(0xFFB3B3B3))
        }
        val tv = titles.filter { it.tv }
        val films = titles.filter { !it.tv }
        val featured = tv.firstOrNull() ?: films.firstOrNull()
        if (featured == null) {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                Text("Top 10 listesi yükleniyor…", fontSize = 15.sp, color = Color(0xFFDDDDDD), modifier = Modifier.padding(horizontal = 6.dp))
                Spacer(Modifier.height(14.dp))
                FocusCard({ onTitle(null) }, Modifier.fillMaxWidth().height(48.dp), radius = 6.dp) {
                    Box(Modifier.fillMaxSize().background(NfRed), contentAlignment = Alignment.Center) {
                        Text("Netflix'i aç", fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Medium)
                    }
                }
            }
            return@Column
        }
        FocusCard({ onTitle(featured) }, Modifier.fillMaxWidth(), radius = 10.dp) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).padding(3.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1F1F1F))) {
                AsyncImage(
                    model = featured.image, contentDescription = featured.title, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))
                    )
                )
                Row(Modifier.align(Alignment.BottomStart).padding(10.dp), verticalAlignment = Alignment.Bottom) {
                    RankNumber(featured.rank, 54)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.padding(bottom = 6.dp)) {
                        if (featured.logo.isNotEmpty()) {
                            AsyncImage(
                                model = featured.logo, contentDescription = featured.title,
                                contentScale = ContentScale.Fit, alignment = Alignment.BottomStart,
                                modifier = Modifier.height(34.dp).width(150.dp),
                            )
                        } else {
                            Text(featured.title, fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        Text("${if (featured.tv) "Dizi" else "Film"} · ${featured.season}", fontSize = 11.sp, color = Color(0xFFDDDDDD))
                    }
                }
            }
        }
        // Ardından: film 1, dizi 2, film 2, dizi 3
        val rest = listOfNotNull(films.getOrNull(0), tv.getOrNull(1), films.getOrNull(1), tv.getOrNull(2)).filter { it != featured }
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) {
            rest.take(4).forEach { t ->
                FocusCard({ onTitle(t) }, Modifier.fillMaxWidth(), radius = 8.dp) {
                    Row(Modifier.padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) { RankNumber(t.rank, 26) }
                        Spacer(Modifier.width(8.dp))
                        AsyncImage(
                            model = t.image, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.width(52.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(4.dp)).background(Color(0xFF1F1F1F)),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.title, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (t.tv) "Dizi · ${t.season}" else "Film", fontSize = 10.sp, color = Color(0xFF9A9A9A), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** Netflix Top 10'daki gibi kalın, gri çerçeveli büyük sıra numarası. */
@Composable
private fun RankNumber(rank: Int, size: Int) {
    Box {
        val style = TextStyle(fontFamily = Condensed, fontSize = size.sp, fontWeight = FontWeight.Black, lineHeight = size.sp)
        // Çerçeve: aynı rakam biraz kaydırılarak gri çizilir
        for ((dx, dy) in listOf(-1.5f to 0f, 1.5f to 0f, 0f to -1.5f, 0f to 1.5f)) {
            Text("$rank", style = style.copy(color = Color(0xFF8C8C8C)), modifier = Modifier.padding(start = (1.5f + dx).dp, top = (1.5f + dy).dp))
        }
        Text("$rank", style = style.copy(color = Color.Black), modifier = Modifier.padding(start = 1.5.dp, top = 1.5.dp))
    }
}

