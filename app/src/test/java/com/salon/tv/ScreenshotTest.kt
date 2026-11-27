package com.salon.tv

import android.graphics.BitmapFactory
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.salon.tv.data.AppEntry
import com.salon.tv.data.Day
import com.salon.tv.data.Hour
import com.salon.tv.data.Quote
import com.salon.tv.data.Weather
import com.salon.tv.ui.CinemaHome
import com.salon.tv.ui.Feature
import com.salon.tv.ui.FjordHome
import com.salon.tv.ui.HomeActions
import com.salon.tv.ui.HomeData
import com.salon.tv.ui.SalonTheme
import com.salon.tv.ui.Source
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDateTime
import kotlin.math.sin

/**
 * İki görünümün 1080p TV'deki görüntüsü.
 * Örnek görseller için: SALON_SHOT_DIR=<klasör> ./gradlew :app:recordPaparazziDebug
 * (klasörde v*.jpg video görselleri, icon-*.png uygulama simgeleri, videos.json). Yoksa görseller boş çizilir.
 * Çıktı: app/src/test/snapshots/images
 */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 1920, screenHeight = 1080, xdpi = 320, ydpi = 320,
            density = Density.XHIGH, orientation = ScreenOrientation.LANDSCAPE,
        ),
        theme = "android:Theme.DeviceDefault.NoActionBar",
    )

    private val dir = System.getenv("SALON_SHOT_DIR")?.let(::File)
    private fun bmp(name: String): ImageBitmap? =
        dir?.resolve(name)?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }

    private val now = LocalDateTime.of(2026, 11, 27, 21, 47)

    private fun app(label: String, icon: String, pkg: String = "p.$icon") =
        AppEntry("$pkg/a", pkg, "a", label, label, 0xFF333333.toInt(), -1, system = false, icon = bmp("icon-$icon.png"))

    private fun data(): HomeData {
        val meta = dir?.resolve("videos.json")?.takeIf { it.exists() }?.readText()?.let(::JSONObject)
        fun yt(i: Int, fallbackTitle: String): Feature {
            val m = meta?.optJSONObject("$i")
            val ch = m?.optString("ch") ?: "Kanal"
            return Feature(
                "yt$i", Source.YOUTUBE, m?.optString("title") ?: fallbackTitle, ch,
                "$ch · 184 B görüntüleme · 3 saat önce", bmp("v$i.jpg"),
            )
        }
        val features = listOf(
            yt(12, "Kapadokya"), yt(0, "Kore gece pazarı"),
            Feature("nf1", Source.NETFLIX, "Ethos", "Türkiye'de #1 · dizi", "Dizi · 2. sezon", null),
            yt(5, "Japonya"), yt(26, "Pilav"), Feature("nf2", Source.NETFLIX, "Guarding Stars", "Türkiye'de #1 · film", "Film", null),
            yt(23, "Norveç"), yt(17, "İstanbul"),
        )
        fun pts(b: Double, up: Boolean) = List(60) { b * (1 + (if (up) 1 else -1) * it * 0.0002 + sin(it / 5.0) * 0.002) }
        val apps = listOf(
            app("YouTube", "youtube", "com.google.android.youtube.tv"), app("Netflix", "netflix", "com.netflix.ninja"),
            app("Prime Video", "prime"), app("Disney+", "disney"), app("Spotify", "spotify"),
            app("Kodi", "kodi"), app("tabii", "tabii"), app("Downloader", "downloader"),
            app("Ayarlar", "settings", "com.android.tv.settings"),
        )
        return HomeData(
            now = now, name = "Onur", use24h = true, apps = apps, features = features,
            quotes = listOf(
                Quote("USDTRY=X", "Dolar", 50.77, 0.10, pts(50.7, true), "₺"),
                Quote("EURTRY=X", "Euro", 55.54, -0.40, pts(55.7, false), "₺"),
                Quote("GRAM", "Gram altın", 5988.0, 3.01, pts(5800.0, true), "₺"),
                Quote("XU100.IS", "BIST 100", 10977.0, 3.02, pts(10650.0, true), ""),
            ),
            quotesAt = 0L,
            weather = Weather(
                "Denizli", 8, 5, 3, false, 5, 73,
                List(13) { Hour(now.withMinute(0).plusHours(it.toLong()), 8 - it / 4, 3, 10) },
                listOf(Day(now.toLocalDate(), 3, 15, 2, 10), Day(now.toLocalDate().plusDays(1), 3, 13, 5, 20)),
                0L,
            ),
            showMarkets = true, showWeather = true,
            appNotes = mapOf(
                "com.google.android.youtube.tv" to "Yeni: ${features[1].title}",
                "com.netflix.ninja" to "Türkiye'de #1: Ethos",
            ),
        )
    }

    private val actions = HomeActions({}, {}, { _, _ -> }, {}, {})

    @Test
    fun sinema() {
        val d = data()
        paparazzi.snapshot { SalonTheme { CinemaHome(d, actions, remember { FocusRequester() }, rememberLazyListState(), null) } }
    }

    @Test
    fun fiyort() {
        val d = data()
        paparazzi.snapshot { SalonTheme { FjordHome(d, actions, remember { FocusRequester() }, rememberLazyListState(), null) } }
    }
}
