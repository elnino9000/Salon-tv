package com.salon.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.salon.tv.data.AppEntry
import com.salon.tv.data.AppRepo
import com.salon.tv.data.HomeKeyAddon
import com.salon.tv.data.Netflix
import com.salon.tv.data.NfTitle
import com.salon.tv.data.SortMode
import com.salon.tv.data.YouTube
import com.salon.tv.data.YtVideo
import com.salon.tv.phone.PhonePanel
import com.salon.tv.photo.PhotoShowActivity
import com.salon.tv.ui.ActionDialog
import com.salon.tv.ui.HomeActions
import com.salon.tv.ui.HomeScreen
import com.salon.tv.ui.PhoneDialog
import com.salon.tv.ui.SalonTheme
import com.salon.tv.ui.SettingsScreen
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var model: HomeModel

    /** HOME tuşu (veya Salon zaten açıkken yeniden açılma) olayları */
    private val homeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Uygulama kurulunca/kaldırılınca liste yenilensin; her geri dönüşte değil. */
    private val packages = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            model.markAppsDirty()
            lifecycleScope.launch { model.reloadApps() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = HomeModel(this)
        PhonePanel.start(this)
        registerReceiver(packages, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        })
        // Veriler yalnızca ekran görünürken ve vakti geldiğinde çekilir
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { model.run(this) } }
        setContent { SalonTheme { SalonRoot(model, homeEvents) } }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(packages) }
        PhonePanel.stop()
        super.onDestroy()
    }

    // ---- Boşta kalınca fotoğraf gösterisi
    private val idleHandler = Handler(Looper.getMainLooper())
    private var lastInput = SystemClock.elapsedRealtime()
    private val idleCheck = object : Runnable {
        override fun run() {
            val min = model.store.photoIdleMin
            val now = SystemClock.elapsedRealtime()
            if (min > 0 && now - lastInput >= min * 60_000L) {
                lastInput = now
                startActivity(Intent(this@MainActivity, PhotoShowActivity::class.java))
            }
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeEvents.tryEmit(Unit)
    }
}

@Composable
private fun SalonRoot(model: HomeModel, homeEvents: SharedFlow<Unit>) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val store = model.store
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val firstApp = remember { FocusRequester() }

    var settingsOpen by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    var moving by remember { mutableStateOf<String?>(null) }
    var welcome by remember { mutableStateOf(!store.welcomed) }

    // Telefon panelinden gelen değişiklikler
    LaunchedEffect(Unit) { PhonePanel.changes.collect { model.settingsChanged() } }

    /** Odak her zaman listedeki en üstteki uygulamaya: liste başa sarılır, satır çizilene kadar birkaç kare denenir. */
    suspend fun focusTop() {
        runCatching { list.scrollToItem(0) }
        repeat(20) {
            withFrameNanos { }
            if (runCatching { firstApp.requestFocus() }.isSuccess && list.firstVisibleItemIndex == 0) return
        }
    }

    // HOME: ayarları/menüleri kapat, en üstteki uygulamaya dön
    LaunchedEffect(Unit) {
        homeEvents.collect {
            settingsOpen = false; menuFor = null; moving = null
            focusTop()
        }
    }
    // Açılışta, ayarlardan dönüşte ve başka uygulamadan Salon'a geri gelince
    val hasApps = model.apps.isNotEmpty()
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(hasApps, settingsOpen) {
        if (hasApps && !settingsOpen) focusTop()
    }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!settingsOpen && menuFor == null && moving == null && model.apps.isNotEmpty()) focusTop()
        }
    }

    BackHandler(enabled = true) { if (settingsOpen) settingsOpen = false }

    fun launchApp(app: AppEntry) {
        store.recordLaunch(app.key)
        if (!AppRepo.launch(ctx, app)) Toast.makeText(ctx, "${app.fullLabel} açılamadı", Toast.LENGTH_SHORT).show()
    }

    if (settingsOpen) {
        SettingsScreen(store, model.allApps, onChanged = { model.settingsChanged() })
    } else {
        HomeScreen(
            model = model,
            a = remember {
                HomeActions(
                    onLaunch = ::launchApp,
                    onMenu = { menuFor = it },
                    onMove = { key, delta ->
                        model.move(key, delta)?.let { to ->
                            scope.launch { if (list.layoutInfo.visibleItemsInfo.none { it.index == to }) list.scrollToItem(to) }
                        }
                    },
                    onMoveDone = { moving = null },
                    onSettings = { settingsOpen = true },
                    onFeature = { f ->
                        when (val p = f.payload) {
                            is YtVideo -> { model.recordVideo(p); YouTube.open(ctx, p) }
                            is NfTitle -> Netflix.open(ctx, p)
                        }
                    },
                )
            },
            firstApp = firstApp,
            list = list,
            movingKey = moving,
        )
    }

    if (welcome && !settingsOpen) {
        PhoneDialog(
            url = PhonePanel.url(),
            pin = PhonePanel.pin(store),
            welcome = true,
            addon = HomeKeyAddon.state(ctx),
            onHomeKey = {
                store.welcomed = true; welcome = false
                runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            },
            onDismiss = { store.welcomed = true; welcome = false },
        )
    }

    menuFor?.let { app ->
        ActionDialog(
            title = app.fullLabel,
            actions = listOf(
                "Taşı" to {
                    if (store.sortMode != SortMode.MANUAL) {
                        store.order = model.apps.map { it.key }
                        store.sortMode = SortMode.MANUAL
                    }
                    menuFor = null
                    moving = app.key
                },
                "Aç" to { menuFor = null; launchApp(app) },
                "Gizle" to {
                    store.hidden = store.hidden + app.key
                    menuFor = null
                    model.resort()
                },
                "Uygulama bilgileri" to {
                    menuFor = null
                    runCatching {
                        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
                "Kaldır" to {
                    menuFor = null
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                },
            ),
            onDismiss = { menuFor = null },
        )
    }
}
