package com.salon.tv

import androidx.compose.ui.focus.FocusRequester
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.salon.tv.data.Day
import com.salon.tv.data.NfTitle
import com.salon.tv.data.Quote
import com.salon.tv.data.Weather
import com.salon.tv.ui.Actions
import com.salon.tv.ui.SalonTheme
import com.salon.tv.ui.Screen
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** Ana ekranın görünümü: ./gradlew :app:recordPaparazziDebug */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 1920, screenHeight = 1080, xdpi = 320, ydpi = 320,
            density = Density.XHIGH, orientation = ScreenOrientation.LANDSCAPE,
        ),
        theme = "android:Theme.DeviceDefault.NoActionBar",
    )

    @Test
    fun ekran() {
        val m = Model(paparazzi.context)
        m.quotes = listOf(
            Quote("USDTRY=X", "Dolar", 42.31, 0.12, emptyList(), "₺"),
            Quote("EURTRY=X", "Euro", 49.07, -0.25, emptyList(), "₺"),
            Quote("GRAM", "Gram altın", 5988.0, 0.84, emptyList(), "₺"),
            Quote("XU100.IS", "BIST 100", 10977.0, 1.31, emptyList(), ""),
        )
        val d = LocalDate.now()
        m.weather = Weather("İstanbul", 6, 3, 3, false, 12, 80, emptyList(),
            List(4) { Day(d.plusDays(it.toLong()), listOf(3, 61, 1, 0)[it], 13 - it, 5 + it, 10) }, 0)
        val names = listOf("Bir Başkadır", "Kübra", "Aile Saadeti", "Squid Game", "Wednesday", "Kuruluş", "Rise of the Footsoldier: Vengeance", "Fatma", "Erşan Kuneri", "Kızıl Goncalar")
        m.netflix = names.mapIndexed { i, n ->
            NfTitle("$i", "tr_tv", i + 1, true, n, "İstanbul'un çok katmanlı dokusunda kesişen farklı hayatlar, bireyleri gizli korku ve arzularıyla yüzleştirir. Peki önyargıların gölgesinde birbirlerini duyabilecekler mi?",
                "Dramalar", "18+", "2020", 2, if (i % 3 == 2) null else 8.4 - i * 0.2, "", "")
        }
        paparazzi.snapshot { SalonTheme { Screen(m, Actions({}, {}, {}), FocusRequester()) } }
    }
}
