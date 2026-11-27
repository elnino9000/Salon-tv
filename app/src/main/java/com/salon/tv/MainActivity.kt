package com.salon.tv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.salon.tv.data.SortMode
import com.salon.tv.data.Store
import com.salon.tv.data.Suggest
import com.salon.tv.data.Updater
import com.salon.tv.data.WeatherRepo
import com.salon.tv.data.Netflix
import com.salon.tv.data.YouTube
import com.salon.tv.data.YtVideo
import com.salon.tv.phone.PhonePanel
import com.salon.tv.ui.ActionDialog
import com.salon.tv.ui.PhoneDialog
import com.salon.tv.data.HomeKeyAddon
import com.salon.tv.ui.HomeActions
import com.salon.tv.ui.HomeScreen
import com.salon.tv.ui.HomeState
import com.salon.tv.ui.SalonTheme
import com.salon.tv.ui.SettingsScreen
import com.salon.tv.ui.price
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {
    /** HOME tuşu (veya Salon zaten açıkken yeniden açılma) olayları */
    private val homeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PhonePanel.start(this)
        setContent { SalonApp(homeEvents) }
    }

    override fun onDestroy() {
        PhonePanel.stop()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeEvents.tryEmit(Unit)
    }
}

/** Ekran açıkken piyasalar 30 saniyede, hava durumu 5 dakikada bir yenilenir. */
private const val MARKET_REFRESH_MS = 30_000L
private const val WEATHER_REFRESH_MS = 5 * 60_000L
private const val YOUTUBE_REFRESH_MS = 30 * 60_000L
private const val NETFLIX_REFRESH_MS = 6 * 60 * 60_000L

@Composable
private fun SalonApp(homeEvents: SharedFlow<Unit>) {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val row = rememberLazyListState()
    val firstTile = remember { FocusRequester() }

    var settingsOpen by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) } // her ayar değişikliğinde artar
    var resumes by remember { mutableIntStateOf(0) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var allApps by remember { mutableStateOf(emptyList<AppEntry>()) }
    var apps by remember { mutableStateOf(emptyList<AppEntry>()) }
    // Açılışta son bilinen veriler anında görünür, ağ beklenmez
    var quotes by remember { mutableStateOf(MarketRepo.fromJson(store.quotesCache)) }
    var quotesAt by remember { mutableLongStateOf(store.quotesAt) }
    var weather by remember { mutableStateOf(WeatherRepo.fromJson(store.weatherCache)) }
    var weatherError by remember { mutableStateOf<String?>(null) }
    var videos by remember { mutableStateOf(emptyList<YtVideo>()) }
    var netflix by remember { mutableStateOf(Netflix.fromJson(store.netflixCache)) }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    var moving by remember { mutableStateOf<String?>(null) }
    var updateVersion by remember { mutableStateOf(store.availableUpdate) }

    // Dakika saati (saat, öneri kartı ve hava durumu için)
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }

    // Uygulama listesi: her geri dönüşte tazelenir (yeni kurulan / kaldırılan)
    LifecycleResumeEffect(Unit) {
        resumes++
        now = LocalDateTime.now()
        onPauseOrDispose { }
    }
    LaunchedEffect(resumes) {
        allApps = AppRepo.load(ctx)
        Updater.dailyCheck(store, BuildConfig.VERSION_NAME)
        updateVersion = store.availableUpdate
    }
    LaunchedEffect(allApps, version) { if (moving == null) apps = AppRepo.sort(allApps, store) }

    // Piyasa ve hava durumu: yalnızca ekran görünürken; geri dönünce hemen yenilenir
    LaunchedEffect(version) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch {
                while (true) {
                    if (store.showMarkets) {
                        val symbols = store.tickers
                        val fresh = MarketRepo.loadAll(symbols).associateBy { it.symbol }
                        if (fresh.isNotEmpty()) {
                            // Bir sembol gelmezse eski değeri kalsın
                            val old = quotes.associateBy { it.symbol }
                            quotes = symbols.mapNotNull { fresh[it] ?: old[it] }
                            quotesAt = System.currentTimeMillis()
                            store.quotesCache = MarketRepo.toJson(quotes)
                            store.quotesAt = quotesAt
                            store.lastMarketLine = quotes.take(4).joinToString("   ") { "${it.label} ${price(it.price)}" }
                        }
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
                                store.weatherCache = WeatherRepo.toJson(w)
                                val (icon, desc) = WeatherRepo.describe(w.code, w.isDay)
                                store.lastWeatherLine = "$icon ${w.temp}° $desc · ${w.place}"
                            }
                            .onFailure { if (weather == null) weatherError = "Hava durumu alınamadı (${store.city})" }
                    }
                    delay(WEATHER_REFRESH_MS)
                }
            }
            launch {
                while (true) {
                    val channels = store.ytChannels
                    if (channels.isNotEmpty()) {
                        YouTube.latest(channels, store.ytOpens()).takeIf { it.isNotEmpty() }?.let { videos = it }
                    } else videos = emptyList()
                    delay(YOUTUBE_REFRESH_MS)
                }
            }
            launch {
                while (true) {
                    runCatching { Netflix.top() }.onSuccess { list ->
                        if (list.isNotEmpty()) { netflix = list; store.netflixCache = Netflix.toJson(list) }
                    }
                    delay(NETFLIX_REFRESH_MS)
                }
            }
        }
    }

    // Telefon panelinden gelen değişiklikler
    LaunchedEffect(Unit) {
        PhonePanel.changes.collect { version++; resumes++ }
    }
    var welcome by remember { mutableStateOf(!store.welcomed) }

    // HOME: ayarları/menüleri kapat, başa dön
    LaunchedEffect(Unit) {
        homeEvents.collect {
            settingsOpen = false; menuFor = null; moving = null
            runCatching { row.scrollToItem(0) }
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
        if (!AppRepo.launch(ctx, app)) Toast.makeText(ctx, "${app.fullLabel} açılamadı", Toast.LENGTH_SHORT).show()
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
            val visible = row.layoutInfo.visibleItemsInfo.map { it.index }
            if (to !in visible) row.animateScrollToItem(to)
        }
    }

    // `version` burada okunduğu için ayar değişince tema ve bayraklar yeniden okunur
    val theme = remember(version) { store.theme }
    SalonTheme(theme = theme) {
        if (settingsOpen) {
            SettingsScreen(store, allApps, onChanged = { version++; updateVersion = store.availableUpdate })
        } else {
            HomeScreen(
                state = HomeState(
                    now = now,
                    apps = apps,
                    pick = remember(apps, now.hour, resumes) { Suggest.pick(apps, store, now) },
                    quotes = quotes,
                    quotesAt = quotesAt,
                    weather = weather,
                    weatherError = weatherError,
                    name = store.name,
                    use24h = store.use24h,
                    showMarkets = store.showMarkets,
                    showWeather = store.showWeather,
                    updateAvailable = updateVersion.isNotEmpty() && Updater.isNewer(updateVersion, BuildConfig.VERSION_NAME),
                    youtubeInstalled = allApps.any { it.pkg == YouTube.PKG },
                    videos = videos,
                    channelCount = store.ytChannels.size,
                    netflixInstalled = allApps.any { it.pkg == Netflix.PKG },
                    netflix = netflix,
                ),
                rowState = row,
                firstTile = firstTile,
                movingKey = moving,
                actions = HomeActions(
                    onLaunch = ::launchApp,
                    onMenu = { menuFor = it },
                    onMove = ::move,
                    onMoveDone = { moving = null },
                    onSettings = { settingsOpen = true },
                    onVideo = { v -> store.recordYtOpen(v.channel); YouTube.open(ctx, v) },
                    onYouTube = { allApps.firstOrNull { it.pkg == YouTube.PKG }?.let(::launchApp) },
                    onNetflix = { t -> Netflix.open(ctx, t) },
                ),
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
                    runCatching {
                        ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
                onDismiss = { store.welcomed = true; welcome = false },
            )
        }

        menuFor?.let { app ->
            ActionDialog(
                title = app.fullLabel,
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
}
