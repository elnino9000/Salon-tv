package com.salon.tv

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import coil.imageLoader
import coil.request.ImageRequest
import com.salon.tv.data.AppEntry
import com.salon.tv.data.AppRepo
import com.salon.tv.data.MarketRepo
import com.salon.tv.data.Net
import com.salon.tv.data.Netflix
import com.salon.tv.data.NfTitle
import com.salon.tv.data.Quote
import com.salon.tv.data.Store
import com.salon.tv.data.Trending
import com.salon.tv.data.Updater
import com.salon.tv.data.Weather
import com.salon.tv.data.WeatherRepo
import com.salon.tv.data.YouTube
import com.salon.tv.data.YtVideo
import com.salon.tv.ui.Feature
import com.salon.tv.ui.HERO_H
import com.salon.tv.ui.HERO_W
import com.salon.tv.ui.MIX_SLOT_MS
import com.salon.tv.ui.mixFeatures
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Ana ekranın tüm verisi. Her kaynak kendi aralığıyla yenilenir ve son çekilme zamanı saklanır:
 * Salon'a geri dönüldüğünde vakti gelmemiş hiçbir şey yeniden çekilmez (geçişler takılmasın diye).
 * Her alan ayrı bir Compose durumu: piyasa güncellenince yalnızca piyasa kutuları yeniden çizilir.
 */
class HomeModel(private val ctx: Context) {
    val store = Store(ctx)

    var apps by mutableStateOf(emptyList<AppEntry>()); internal set
    var allApps by mutableStateOf(emptyList<AppEntry>()); internal set
    var quotes by mutableStateOf(MarketRepo.fromJson(store.cache("quotes"))); internal set
    var quotesAt by mutableLongStateOf(store.fetchedAt("quotes")); internal set
    var weather by mutableStateOf(WeatherRepo.fromJson(store.weatherCache)); internal set
    var features by mutableStateOf(emptyList<Feature>()); internal set
    var appNotes by mutableStateOf(emptyMap<String, String>()); internal set
    var updateAvailable by mutableStateOf(false); internal set
    /** Ayar değişince artar; ekrandaki ayar bağımlı değerler (ad, 24 saat…) yeniden okunur. */
    var settingsVersion by mutableLongStateOf(0); internal set

    private var trending = parseOr(store.cache("trending")) { Trending.parse(it) }
    private var followed = emptyList<YtVideo>()
    private var interestVideos = emptyList<YtVideo>()
    private var netflix = parseOr(store.cache("netflix")) { Netflix.parse(it) }
    private var slot = -1L
    private var appsDirty = true

    init { remix() }

    private fun <T> parseOr(s: String, f: (JSONObject) -> List<T>): List<T> =
        if (s.isEmpty()) emptyList() else runCatching { f(JSONObject(s)) }.getOrDefault(emptyList())

    private var scope: CoroutineScope? = null

    /** Ekran görünürken çağrılır; ekran kapanınca (STARTED dışı) iptal olur. */
    fun run(scope: CoroutineScope) {
        this.scope = scope
        scope.launch { loop("quotes", 30_000) { refreshQuotes() } }
        scope.launch { loop("weather", 10 * 60_000L) { refreshWeather() } }
        scope.launch { loop("trending", 20 * 60_000L) { refreshTrending() } }
        scope.launch { loop("followed", 30 * 60_000L) { refreshFollowed() } }
        scope.launch { loop("interests", 60 * 60_000L) { refreshInterests() } }
        scope.launch { loop("netflix", 6 * 60 * 60_000L) { refreshNetflix() } }
        scope.launch { loop("update", 24 * 60 * 60_000L) { Updater.dailyCheck(store, BuildConfig.VERSION_NAME); refreshUpdateFlag() } }
        scope.launch {
            // Öneriler 20 dakikada bir yeniden karılır
            while (true) {
                val s = System.currentTimeMillis() / MIX_SLOT_MS
                if (s != slot) remix()
                delay(MIX_SLOT_MS - System.currentTimeMillis() % MIX_SLOT_MS + 500)
            }
        }
        if (appsDirty) scope.launch { reloadApps() }
        refreshUpdateFlag()
    }

    /** Vakti geldiyse çalıştırır, sonra bir sonraki vakte kadar bekler. */
    private suspend fun loop(key: String, every: Long, work: suspend () -> Unit) {
        while (true) {
            val wait = store.fetchedAt(key) + every - System.currentTimeMillis()
            if (wait > 0) delay(wait)
            runCatching { work() }
            store.saveCacheTime(key)
        }
    }

    // ---------------------------------------------------------------- Kaynaklar

    private suspend fun refreshQuotes() {
        if (!store.showMarkets) return
        val symbols = store.tickers
        val fresh = MarketRepo.loadAll(symbols).associateBy { it.symbol }
        if (fresh.isEmpty()) return
        val old = quotes.associateBy { it.symbol }
        quotes = symbols.mapNotNull { fresh[it] ?: old[it] }
        quotesAt = System.currentTimeMillis()
        store.saveCache("quotes", MarketRepo.toJson(quotes))
    }

    private suspend fun refreshWeather() {
        if (!store.showWeather) return
        val w = WeatherRepo.load(store)
        weather = w
        store.weatherCache = WeatherRepo.toJson(w)
        val (icon, desc) = WeatherRepo.describe(w.code, w.isDay)
        store.lastWeatherLine = "$icon ${w.temp}° $desc"
    }

    private suspend fun refreshTrending() {
        val o = Net.json(Trending.URL_JSON)
        trending = Trending.parse(o)
        store.saveCache("trending", o.toString())
        remix(force = true)
    }

    /** Elle takip edilen kanallar + Salon'dan en az iki kez video açtığın kanallar. */
    private suspend fun refreshFollowed() {
        val auto = store.ytHistory().map { it.second }.filter { it.isNotEmpty() }
            .groupingBy { it }.eachCount().filter { it.value >= 2 }.keys
        val ids = store.ytChannels.map { it.id } + auto
        followed = if (ids.isEmpty()) emptyList() else YouTube.channels(ids)
        remix(force = true)
    }

    /** İlgi alanları: elle eklenenler + son açtığın video başlıklarından çıkanlar. */
    private suspend fun refreshInterests() {
        val topics = (store.interests + YouTube.autoInterests(store.ytHistory().map { it.first })).distinct().take(4)
        val out = ArrayList<YtVideo>()
        for (t in topics) out += runCatching { YouTube.search(t) }.getOrDefault(emptyList()).take(6)
        interestVideos = out
        remix(force = true)
    }

    private suspend fun refreshNetflix() {
        val o = Net.json(Netflix.URL_JSON)
        netflix = Netflix.parse(o)
        store.saveCache("netflix", o.toString())
        remix(force = true)
    }

    private fun refreshUpdateFlag() {
        val v = store.availableUpdate
        updateAvailable = v.isNotEmpty() && Updater.isNewer(v, BuildConfig.VERSION_NAME)
    }

    private fun remix(force: Boolean = false) {
        val s = System.currentTimeMillis() / MIX_SLOT_MS
        if (!force && s == slot) return
        slot = s
        val list = mixFeatures(netflix, trending, interestVideos, followed, s)
        features = list
        appNotes = buildMap {
            netflix.firstOrNull { it.list == "tr_tv" }?.let { put(Netflix.PKG, "Türkiye'de #1: ${it.name}") }
            (followed.maxByOrNull { it.published } ?: trending.firstOrNull())?.let { put(YouTube.PKG, "Yeni: ${it.title}") }
        }
        preload(list)
    }

    /** Öne çıkan görseller önceden indirilip belleğe alınır: kumandayla gezinirken bekleme olmaz. */
    private fun preload(list: List<Feature>) {
        val loader = ctx.imageLoader
        list.forEach { f ->
            (f.image as? String)?.let { url ->
                loader.enqueue(ImageRequest.Builder(ctx).data(url).size(HERO_W, HERO_H).memoryCacheKey("h:$url").build())
            }
        }
    }

    // ---------------------------------------------------------------- Uygulamalar

    fun markAppsDirty() { appsDirty = true }

    suspend fun reloadApps() {
        appsDirty = false
        allApps = AppRepo.load(ctx)
        apps = AppRepo.sort(allApps, store)
    }

    fun resort() { apps = AppRepo.sort(allApps, store) }

    fun move(key: String, delta: Int): Int? {
        val list = apps.toMutableList()
        val from = list.indexOfFirst { it.key == key }
        if (from < 0) return null
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (to == from) return null
        list.add(to, list.removeAt(from))
        apps = list
        store.order = list.map { it.key }
        return to
    }

    /** Ayar değişti (ekrandan ya da telefondan): ilgili veriler bir sonraki fırsatta yeniden çekilir. */
    fun settingsChanged() {
        settingsVersion++
        resort()
        refreshUpdateFlag()
        scope?.launch {
            runCatching { refreshQuotes() }
            runCatching { refreshWeather() }
            runCatching { refreshFollowed() }
            runCatching { refreshInterests() }
        }
    }

    fun recordVideo(v: YtVideo) = store.recordYtOpen(v.title, v.channelId, v.channel)
}
