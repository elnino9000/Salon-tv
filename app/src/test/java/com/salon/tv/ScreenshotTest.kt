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
import com.salon.tv.data.Quote
import com.salon.tv.data.Weather
import com.salon.tv.ui.Feature
import com.salon.tv.ui.HomeActions
import com.salon.tv.ui.HomeScreen
import com.salon.tv.ui.SalonTheme
import com.salon.tv.ui.Source
import com.salon.tv.ui.calmTitle
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * Ana ekranın 1080p TV'deki görüntüsü.
 * Örnek görseller: SALON_SHOT_DIR=<klasör> ./gradlew :app:recordPaparazziDebug
 * (v*.jpg video görselleri, icon-*.png uygulama simgeleri). Yoksa görseller boş çizilir.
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

    private fun app(label: String, icon: String, pkg: String = "p.$icon") =
        AppEntry("$pkg/a", pkg, "a", label, label, 0xFF333333.toInt(), -1, system = false, icon = bmp("icon-$icon.png"))

    private fun nf(i: Int, title: String, tag: String, meta: String, desc: String) =
        Feature("nf$i", Source.NETFLIX, title, tag, meta, desc, bmp("v$i.jpg"), bmp("v$i.jpg"))

    private fun yt(i: Int, title: String, tag: String) =
        Feature("yt$i", Source.YOUTUBE, calmTitle(title), tag, "184 B görüntüleme · 3 saat önce", "", bmp("v$i.jpg"), bmp("v$i.jpg"))

    private fun model(ytFirst: Boolean): HomeModel {
        val m = HomeModel(paparazzi.context)
        m.apps = listOf(
            app("YouTube", "youtube", "com.google.android.youtube.tv"), app("Netflix", "netflix", "com.netflix.ninja"),
            app("Prime Video", "prime"), app("Disney+", "disney"), app("Spotify", "spotify"),
            app("Kodi", "kodi"), app("tabii", "tabii"), app("Downloader", "downloader"),
        )
        val n = listOf(
            nf(12, "Bir Başkadır", "Türkiye'de #1 · dizi", "★ 8,4 IMDb  ·  Dramalar  ·  2 sezon  ·  2020  ·  18+",
                "İstanbul’un çok katmanlı dokusunda kesişen farklı hayatlar, bireyleri gizli korku ve arzularıyla yüzleştirir. Peki önyargıların gölgesinde birbirlerini duymaları mümkün mü?"),
            nf(23, "Black Doves", "Dünyada #2 · dizi", "★ 7,2 IMDb  ·  Aksiyon  ·  2 sezon  ·  2024  ·  18+", "Bir siyasetçiyle evli olan gizli bir ajan…"),
        )
        val y = listOf(
            yt(0, "KORE GECE PAZARI EN ÇILGIN LEZZETLER! YOK ARTIK!", "Gündem · Eko Rotam"),
            yt(5, "Dünyanın En Garip Ülkesi: Japonya", "İlgi alanın · Çağatay Özdemir"),
        )
        m.features = if (ytFirst) listOf(y[0], n[0], y[1], n[1]) else listOf(n[0], y[0], n[1], y[1])
        m.quotes = listOf(
            Quote("USDTRY=X", "Dolar", 50.77, 0.10, emptyList(), "₺"), Quote("EURTRY=X", "Euro", 55.54, -0.40, emptyList(), "₺"),
            Quote("GRAM", "Gram altın", 5988.0, 3.01, emptyList(), "₺"), Quote("XU100.IS", "BIST 100", 10977.0, 3.02, emptyList(), ""),
        )
        m.weather = Weather("Denizli", 6, 3, 3, false, 5, 73, emptyList(),
            listOf(Day(LocalDate.now(), 3, 15, 2, 10), Day(LocalDate.now().plusDays(1), 3, 13, 5, 20)), 0L)
        m.appNotes = mapOf("com.netflix.ninja" to "Türkiye'de #1: Bir Başkadır", "com.google.android.youtube.tv" to "Yeni: Kore gece pazarı")
        return m
    }

    private val actions = HomeActions({}, {}, { _, _ -> }, {}, {}, {})

    @Test fun netflix() {
        val m = model(false)
        paparazzi.snapshot { SalonTheme { HomeScreen(m, actions, remember { FocusRequester() }, rememberLazyListState(), null) } }
    }

    @Test fun youtube() {
        val m = model(true)
        paparazzi.snapshot { SalonTheme { HomeScreen(m, actions, remember { FocusRequester() }, rememberLazyListState(), null) } }
    }
}
