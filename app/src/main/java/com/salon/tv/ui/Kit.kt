package com.salon.tv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.salon.tv.R

// ---------------------------------------------------------------- Yazı tipleri (uygulamaya gömülü, OFL)

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, vararg weights: Int) = FontFamily(
    weights.map { w -> Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w))) }
)

val Manrope = variable(R.font.manrope, 400, 500, 600, 700, 800)
val DmSerif = FontFamily(Font(R.font.dm_serif))

// ---------------------------------------------------------------- Görseller

/** Büyük görselin istenen boyutu: ekranın sol bölümünü kaplar; daha büyüğü çözmek boşa iş. */
const val HERO_W = 1280
const val HERO_H = 720
private const val THUMB_W = 320
private const val THUMB_H = 180

/**
 * Büyük görsel. Önceden aynı anahtarla belleğe alındığı için (HomeModel.preload) seçim değişince anında gelir;
 * kısa bir geçişle (crossfade) önceki görselin üzerine yerleşir.
 */
@Composable
fun HeroImage(
    url: Any?,
    modifier: Modifier,
    fallback: Any? = null,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Crop,
) {
    if (url == null) { Box(modifier); return }
    if (url is ImageBitmap) { Image(url, null, modifier, contentScale = contentScale, alignment = alignment); return }
    val ctx = LocalContext.current
    val req = remember(url) {
        ImageRequest.Builder(ctx).data(url).size(HERO_W, HERO_H).memoryCacheKey("h:$url").crossfade(220).build()
    }
    // YouTube'da bazı videoların yüksek çözünürlüklü kapağı yok: standart kapağa geç
    val error = fallback?.let {
        rememberAsyncImagePainter(remember(it) { ImageRequest.Builder(ctx).data(it).memoryCacheKey("t:$it").build() })
    }
    AsyncImage(
        model = req, contentDescription = null, modifier = modifier,
        contentScale = contentScale, alignment = alignment, error = error,
    )
}

/** Küçük kart görseli: düşük çözünürlük, hızlı. */
@Composable
fun ThumbImage(url: Any?, modifier: Modifier) {
    if (url == null) { Box(modifier); return }
    if (url is ImageBitmap) { Image(url, null, modifier, contentScale = ContentScale.Crop); return }
    val ctx = LocalContext.current
    val req = remember(url) {
        ImageRequest.Builder(ctx).data(url).size(THUMB_W, THUMB_H).memoryCacheKey("t:$url").crossfade(150).build()
    }
    AsyncImage(model = req, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
}

@Composable
fun BitmapImage(bitmap: ImageBitmap, modifier: Modifier) =
    Image(bitmap, null, modifier, contentScale = ContentScale.Crop)

// ---------------------------------------------------------------- Ana ekranda öne çıkan içerik

enum class Source { YOUTUBE, NETFLIX }

@Immutable
class Feature(
    val key: String,
    val source: Source,
    val title: String,
    val tag: String,     // "Türkiye'de #1 · Dizi" / "Gündem · Haber Global"
    val meta: String,    // "★ 8,4 IMDb · Dram · 2 sezon · 2020 · 18+" / "184 B görüntüleme · 3 saat önce"
    val desc: String,    // Netflix açıklaması
    val image: Any?,     // büyük görsel (adres; testlerde ImageBitmap)
    val thumb: Any?,     // küçük kart
    val logo: Any? = null,
    val payload: Any? = null,
)
