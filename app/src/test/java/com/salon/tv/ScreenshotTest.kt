package com.salon.tv

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.asImageBitmap
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.salon.tv.data.AppEntry
import com.salon.tv.data.Day
import com.salon.tv.data.Hour
import com.salon.tv.data.NfTitle
import com.salon.tv.data.YtVideo
import com.salon.tv.ui.HomeActions
import com.salon.tv.data.Quote
import com.salon.tv.data.Suggest
import com.salon.tv.data.ThemeName
import com.salon.tv.data.Weather
import com.salon.tv.ui.HomeScreen
import com.salon.tv.ui.HomeState
import com.salon.tv.ui.SalonTheme
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import java.time.OffsetDateTime
import kotlin.math.sin

/** Ana ekranın 1080p TV'deki görüntüsü, örnek verilerle. Çıktı: app/src/test/snapshots/images */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 1920, screenHeight = 1080, xdpi = 320, ydpi = 320,
            density = Density.XHIGH, orientation = ScreenOrientation.LANDSCAPE,
        ),
        theme = "android:Theme.DeviceDefault.NoActionBar",
    )

    private val now = LocalDateTime.of(2026, 11, 27, 20, 41)

    /** TV uygulamalarının yatay görsellerine (banner) benzer örnek: marka zemini + logo yazısı */
    private fun banner(bg: Long, fg: Long, text: String) = android.graphics.Bitmap.createBitmap(320, 180, android.graphics.Bitmap.Config.ARGB_8888).apply {
        val c = android.graphics.Canvas(this)
        c.drawColor(bg.toInt())
        val p = android.graphics.Paint().apply {
            isAntiAlias = true; color = fg.toInt(); textSize = if (text.length > 8) 40f else 54f
            typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.CENTER
        }
        c.drawText(text, 160f, 108f, p)
    }.asImageBitmap()

    private fun app(label: String, bg: Long, fg: Long = 0xFFFFFFFF, logo: String = label) =
        AppEntry(
            "p.$label/a", if (label == "Ayarlar") "com.android.tv.settings" else "p.$label", "a", label, label,
            bg.toInt(), fg.toInt(), system = false, banner = banner(bg, fg, logo),
        )

    private val apps get() = listOf(
        app("Netflix", 0xFF000000, 0xFFE50914, "NETFLIX"), app("YouTube", 0xFF0F0F0F, 0xFFFFFFFF, "▶ YouTube"), app("TOD", 0xFF1C1C3A, 0xFFF0A030),
        app("HBO Max", 0xFF1A0B3D, 0xFFFFFFFF, "max"), app("Prime", 0xFF00050D, 0xFF1A98FF, "prime video"), app("Ayarlar", 0xFF5F6B76),
        app("Disney+", 0xFF0C2A7A), app("Spotify", 0xFF1DB954, 0xFF0B0B0B), app("tabii", 0xFF12B5A6),
    )

    private fun pts(base: Double, up: Boolean) = List(70) { i ->
        base * (1 + (if (up) 1 else -1) * i * 0.00012 + sin(i / 5.0) * 0.0015)
    }

    private val quotes = listOf(
        Quote("USDTRY=X", "Dolar", 42.3184, 0.12, pts(42.27, true), "₺"),
        Quote("EURTRY=X", "Euro", 49.0712, -0.31, pts(49.2, false), "₺"),
        Quote("GRAM", "Gram altın", 5854.0, 1.62, pts(5760.0, true), "₺"),
        Quote("XU100.IS", "BIST 100", 10743.0, 0.84, pts(10650.0, true), ""),
    )

    private val weather = Weather(
        "İstanbul", 11, 9, 61, false, 18, 82,
        hours = List(13) { Hour(now.withMinute(0).plusHours(it.toLong()), 11 - it / 3, if (it < 5) 61 else 3, if (it < 5) 70 else 20) },
        days = listOf(
            Day(now.toLocalDate(), 61, 14, 9, 80),
            Day(now.toLocalDate().plusDays(1), 3, 16, 10, 20),
            Day(now.toLocalDate().plusDays(2), 1, 17, 9, 0),
        ),
        fetchedAt = 0L,
    )

    private fun shot(theme: ThemeName) {
        val apps = apps
        paparazzi.snapshot(theme.name) {
        SalonTheme(theme) {
            HomeScreen(
                HomeState(
                    now = now, apps = apps,
                    pick = Suggest.Pick(apps[0], "Cuma akşamı favorin", "Mısırlar hazırsa başlayalım", 4),
                    quotes = quotes, quotesAt = now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    weather = weather, weatherError = null, name = "Onur",
                    use24h = true, showMarkets = true, showWeather = true,
                    youtubeInstalled = true, channelCount = 3,
                    videos = listOf(
                        YtVideo("a1", "Haftanın özeti: piyasalarda neler oldu, gelecek hafta neler bekleniyor?", "Ekonomi Gündemi", OffsetDateTime.now().minusHours(3), 184_000),
                        YtVideo("a2", "Kapadokya'da balon turu ve gün doğumu", "Gezi Defteri", OffsetDateTime.now().minusHours(20), 52_000),
                        YtVideo("a3", "Evde kolay mantı tarifi", "Mutfak Sırları", OffsetDateTime.now().minusDays(2), 1_300_000),
                    ),
                    netflixInstalled = true,
                    netflix = listOf(
                        NfTitle(1, "1", "Ethos", "2. sezon", "", "", true),
                        NfTitle(2, "2", "Ethos", "1. sezon", "", "", true),
                        NfTitle(3, "3", "Murder in Galicia", "Mini dizi", "", "", true),
                        NfTitle(1, "4", "Guarding Stars", "Film", "", "", false),
                        NfTitle(2, "5", "Never Surrender", "Film", "", "", false),
                    ),
                ),
                rememberLazyListState(), remember { FocusRequester() }, null,
                HomeActions({}, {}, { _, _ -> }, {}, {}),
            )
        }
    }
    }

    @Test fun koyu() = shot(ThemeName.KOYU)
    @Test fun bordo() = shot(ThemeName.BORDO)
    @Test fun gece() = shot(ThemeName.GECE)
}
