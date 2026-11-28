package com.salon.tv

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.salon.tv.data.Netflix
import com.salon.tv.photo.PhotoShowActivity
import com.salon.tv.ui.Actions
import com.salon.tv.ui.SalonTheme
import com.salon.tv.ui.Screen
import com.salon.tv.ui.SettingsDialog
import kotlinx.coroutines.launch

/** Piyasa: saat, hava, piyasalar ve Netflix Top 10 tek ekranda. Google TV'nin uygulama satırından açılır. */
class MainActivity : ComponentActivity() {
    private lateinit var model: Model

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = Model(this)
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { model.run(this) } }
        setContent { SalonTheme { Root(model, ::openPhotos) } }
    }

    private fun openPhotos() = startActivity(Intent(this, PhotoShowActivity::class.java))

    // ---- Boşta kalınca fotoğraf gösterisi
    private val idleHandler = Handler(Looper.getMainLooper())
    private var lastInput = SystemClock.elapsedRealtime()
    private val idleCheck = object : Runnable {
        override fun run() {
            val min = model.store.photoIdleMin
            val now = SystemClock.elapsedRealtime()
            if (min > 0 && now - lastInput >= min * 60_000L) { lastInput = now; openPhotos() }
            idleHandler.postDelayed(this, 30_000)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        lastInput = SystemClock.elapsedRealtime()
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        lastInput = SystemClock.elapsedRealtime()
        idleHandler.removeCallbacks(idleCheck)
        idleHandler.postDelayed(idleCheck, 30_000)
    }

    override fun onPause() {
        idleHandler.removeCallbacks(idleCheck)
        super.onPause()
    }
}

@Composable
private fun Root(model: Model, openPhotos: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val firstRow = remember { FocusRequester() }
    var settings by remember { mutableStateOf(false) }
    val actions = remember { Actions(onTitle = { Netflix.open(ctx, it) }, onPhotos = openPhotos, onSettings = { settings = true }) }

    Screen(model, actions, firstRow)
    if (settings) SettingsDialog(model) { settings = false }

    // Açılışta seçim listenin ilk satırında; liste henüz yoksa gelince
    val hasList = model.netflix.isNotEmpty()
    LaunchedEffect(hasList) {
        repeat(10) {
            withFrameNanos { }
            if (runCatching { firstRow.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }
}
