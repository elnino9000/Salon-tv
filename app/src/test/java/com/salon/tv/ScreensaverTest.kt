package com.salon.tv

import android.graphics.BitmapFactory
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.salon.tv.photo.Photo
import com.salon.tv.photo.PhotoShowView
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Fotoğraf ekran koruyucusunun görünümü. SALON_SHOT_DIR'de ek-ornek.jpg ve ek-ornek.json gerekir. */
class ScreensaverTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig(
            screenWidth = 1920, screenHeight = 1080, xdpi = 320, ydpi = 320,
            density = Density.XHIGH, orientation = ScreenOrientation.LANDSCAPE,
        ),
        theme = "android:Theme.DeviceDefault.NoActionBar",
    )

    @Test
    fun ekranKoruyucu() {
        val dir = System.getenv("SALON_SHOT_DIR")?.let(::File)
        val img = dir?.resolve("ek-ornek.jpg")
        assumeTrue(img?.exists() == true)
        val meta = JSONObject(dir!!.resolve("ek-ornek.json").readText())
        val view = PhotoShowView(paparazzi.context)
        view.preview(
            BitmapFactory.decodeFile(img!!.path),
            Photo("", 0, meta.getString("t"), meta.getString("a"), "Manzaralar", meta.getString("l")),
            "22:51", "☁️ 11°",
        )
        paparazzi.snapshot(view)
    }
}
