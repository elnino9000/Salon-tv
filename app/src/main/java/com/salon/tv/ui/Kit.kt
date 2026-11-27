package com.salon.tv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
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

// ---------------------------------------------------------------- Yazı tipleri (uygulamaya gömülü, Google Fonts / OFL)

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, vararg weights: Int) = FontFamily(
    weights.map { w -> Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w))) }
)

val Outfit = variable(R.font.outfit, 300, 400, 500, 600, 700)
val Manrope = variable(R.font.manrope, 400, 500, 600, 700, 800)
val DmSerif = FontFamily(Font(R.font.dm_serif))

// ---------------------------------------------------------------- Görsel

/**
 * Ağdan (Coil, önbellekli) ya da doğrudan ImageBitmap olarak görsel.
 * [fallback]: asıl görsel yoksa (ör. YouTube'da maxres yoksa) denenecek ikinci adres.
 */
@Composable
fun Img(
    model: Any?,
    modifier: Modifier,
    fallback: Any? = null,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
) {
    when (model) {
        null -> Box(modifier)
        is ImageBitmap -> Image(model, null, modifier, contentScale = contentScale, alignment = alignment)
        else -> AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(model).crossfade(250).build(),
            contentDescription = null,
            modifier = modifier,
            contentScale = contentScale,
            alignment = alignment,
            error = fallback?.let { rememberAsyncImagePainter(it) },
        )
    }
}

// ---------------------------------------------------------------- Ana ekranda öne çıkan içerik

enum class Source { YOUTUBE, NETFLIX }

class Feature(
    val key: String,
    val source: Source,
    val title: String,
    val tag: String,        // "Eko Rotam" / "Türkiye'de #1"
    val subtitle: String,   // "184 B görüntüleme · 3 saat önce" / "2. sezon"
    val image: Any?,        // büyük görsel
    val fallback: Any? = null,
    val thumb: Any? = null, // küçük kart görseli (yoksa image)
    val logo: Any? = null,  // Netflix yapımlarının yazı logosu
    val payload: Any? = null,
)
