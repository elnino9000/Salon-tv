package com.salon.tv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.salon.tv.data.AppEntry
import com.salon.tv.data.AppRepo
import com.salon.tv.data.MarketRepo
import com.salon.tv.data.Quote
import com.salon.tv.data.SortMode
import com.salon.tv.data.Store
import com.salon.tv.data.Weather
import com.salon.tv.data.WeatherRepo
import com.salon.tv.ui.ActionDialog
import com.salon.tv.ui.HomeScreen
import com.salon.tv.ui.HomeState
import com.salon.tv.ui.SalonTheme
import com.salon.tv.ui.SettingsScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** HOME tuşu (veya Salon zaten açıkken yeniden açılma) olayları */
    private val homeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SalonTheme { SalonApp(homeEvents) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeEvents.tryEmit(Unit)
    }
}

private const val MARKET_REFRESH_MS = 5 * 60_000L
private const val WEATHER_REFRESH_MS = 30 * 60_000L

@Composable
private fun SalonApp(homeEvents: SharedFlow<Unit>) {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val grid = rememberLazyGridState()
    val firstTile = remember { FocusRequester() }

    var settingsOpen by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) } // her ayar değişikliğinde artar
    var resumes by remember { mutableIntStateOf(0) }
    var allApps by remember { mutableStateOf(emptyList<AppEntry>()) }
    var apps by remember { mutableStateOf(emptyList<AppEntry>()) }
    var quotes by remember { mutableStateOf(emptyList<Quote>()) }
    var weather by remember { mutableStateOf<Weather?>(null) }
    var weatherError by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    var moving by remember { mutableStateOf<String?>(null) }

    // Uygulama listesi: her geri dönüşte tazelenir (yeni kurulan / kaldırılan)
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose { }
    }
    LaunchedEffect(resumes) { allApps = AppRepo.load(ctx) }
    LaunchedEffect(allApps, version) { if (moving == null) apps = AppRepo.sort(allApps, store) }

    // Piyasa ve hava durumu: yalnızca ekran görünürken, aralıklarla
    LaunchedEffect(version) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch {
                while (true) {
                    if (store.showMarkets) {
                        MarketRepo.loadAll(store.tickers).takeIf { it.isNotEmpty() }?.let { quotes = it }
                    }
                    delay(MARKET_REFRESH_MS)
                }
            }
            launch {
                while (true) {
                    if (store.showWeather) {
                        runCatching { WeatherRepo.load(store) }
                            .onSuccess { w ->
                                weather = w; weatherError = null
                                val (icon, desc) = WeatherRepo.describe(w.code, w.isDay)
                                store.lastWeatherLine = "$icon ${w.temp}° $desc · ${w.place}"
                            }
                            .onFailure { if (weather == null) weatherError = "Hava durumu alınamadı (${store.city})" }
                    }
                    delay(WEATHER_REFRESH_MS)
                }
            }
        }
    }

    // HOME: ayarları/menüleri kapat, başa dön
    LaunchedEffect(Unit) {
        homeEvents.collect {
            settingsOpen = false; menuFor = null; moving = null
            runCatching { grid.scrollToItem(0) }
            delay(80)
            runCatching { firstTile.requestFocus() }
        }
    }
    LaunchedEffect(apps.isNotEmpty(), settingsOpen) {
        if (!settingsOpen) {
            delay(80)
            runCatching { firstTile.requestFocus() }
        }
    }

    // Ana ekrandan "geri" ile çıkılmaz
    BackHandler(enabled = true) { if (settingsOpen) settingsOpen = false }

    fun launchApp(app: AppEntry) {
        store.recordLaunch(app.key)
        if (!AppRepo.launch(ctx, app)) Toast.makeText(ctx, "${app.label} açılamadı", Toast.LENGTH_SHORT).show()
    }

    fun move(key: String, delta: Int) {
        val list = apps.toMutableList()
        val from = list.indexOfFirst { it.key == key }
        if (from < 0) return
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (to == from) return
        list.add(to, list.removeAt(from))
        apps = list
        store.order = list.map { it.key }
        scope.launch {
            val visible = grid.layoutInfo.visibleItemsInfo.map { it.index }
            if (to !in visible) grid.animateScrollToItem(to)
        }
    }

    if (settingsOpen) {
        SettingsScreen(store, allApps, onChanged = { version++ })
    } else {
        HomeScreen(
            state = HomeState(
                apps = apps,
                quotes = quotes,
                weather = weather,
                weatherError = weatherError,
                name = store.name,
                use24h = store.use24h,
                showMarkets = store.showMarkets,
                showWeather = store.showWeather,
            ),
            gridState = grid,
            firstTile = firstTile,
            movingKey = moving,
            onLaunch = ::launchApp,
            onMenu = { menuFor = it },
            onMove = ::move,
            onMoveDone = { moving = null },
            onSettings = { settingsOpen = true },
        )
    }

    menuFor?.let { app ->
        ActionDialog(
            title = app.label,
            actions = listOf(
                "Aç" to { menuFor = null; launchApp(app) },
                "Taşı" to {
                    if (store.sortMode != SortMode.MANUAL) {
                        store.order = apps.map { it.key }
                        store.sortMode = SortMode.MANUAL
                    }
                    menuFor = null
                    moving = app.key
                },
                "Gizle" to {
                    store.hidden = store.hidden + app.key
                    menuFor = null; version++
                },
                "Uygulama bilgileri" to {
                    menuFor = null
                    runCatching {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
                "Kaldır" to {
                    menuFor = null
                    runCatching {
                        ctx.startActivity(
                            Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
            ),
            onDismiss = { menuFor = null },
        )
    }
}
