package com.salon.tv

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.salon.tv.data.MarketRepo
import com.salon.tv.data.Net
import com.salon.tv.data.Netflix
import com.salon.tv.data.NfTitle
import com.salon.tv.data.Store
import com.salon.tv.data.Updater
import com.salon.tv.data.WeatherRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Ekranın tüm verisi. Her kaynak kendi aralığıyla yenilenir, son hali cihazda saklanır:
 * uygulama açılır açılmaz son veriler görünür, yenisi gelince yalnızca o bölüm yeniden çizilir.
 */
class Model(ctx: Context) {
    val store = Store(ctx)

    var quotes by mutableStateOf(MarketRepo.fromJson(store.cache("quotes"))); internal set
    var quotesAt by mutableLongStateOf(store.fetchedAt("quotes")); internal set
    var weather by mutableStateOf(WeatherRepo.fromJson(store.weatherCache)); internal set
    var netflix by mutableStateOf(parseNetflix(store.cache("netflix"))); internal set
    var updateAvailable by mutableStateOf(""); internal set

    private var scope: CoroutineScope? = null

    /** Ekran görünürken çalışır; ekran kapanınca durur. */
    fun run(scope: CoroutineScope) {
        this.scope = scope
        refreshUpdateFlag()
        scope.launch { loop("quotes", 30_000) { refreshQuotes() } }
        scope.launch { loop("weather", 10 * 60_000L) { refreshWeather() } }
        scope.launch { loop("netflix", 3 * 60 * 60_000L) { refreshNetflix() } }
        scope.launch { loop("update", 24 * 60 * 60_000L) { Updater.dailyCheck(store, BuildConfig.VERSION_NAME); refreshUpdateFlag() } }
    }

    private suspend fun loop(key: String, every: Long, work: suspend () -> Unit) {
        while (true) {
            val wait = store.fetchedAt(key) + every - System.currentTimeMillis()
            if (wait > 0) delay(wait)
            runCatching { work() }
            store.saveCacheTime(key)
        }
    }

    private suspend fun refreshQuotes() {
        val symbols = store.tickers
        val fresh = MarketRepo.loadAll(symbols).associateBy { it.symbol }
        if (fresh.isEmpty()) return
        val old = quotes.associateBy { it.symbol }
        quotes = symbols.mapNotNull { fresh[it] ?: old[it] }
        quotesAt = System.currentTimeMillis()
        store.saveCache("quotes", MarketRepo.toJson(quotes))
    }

    private suspend fun refreshWeather() {
        val w = WeatherRepo.load(store)
        weather = w
        store.weatherCache = WeatherRepo.toJson(w)
        val (icon, desc) = WeatherRepo.describe(w.code, w.isDay)
        store.lastWeatherLine = "$icon ${w.temp}° $desc"
    }

    private suspend fun refreshNetflix() {
        val o = Net.json(Netflix.URL_JSON)
        val list = Netflix.parse(o)
        if (list.isEmpty()) return
        netflix = list
        store.saveCache("netflix", o.toString())
    }

    private fun refreshUpdateFlag() {
        val v = store.availableUpdate
        updateAvailable = if (v.isNotEmpty() && Updater.isNewer(v, BuildConfig.VERSION_NAME)) v else ""
    }

    /** Şehir değişti: hava hemen yeniden çekilir. */
    fun cityChanged() {
        scope?.launch { runCatching { refreshWeather() } }
    }

    private fun parseNetflix(s: String): List<NfTitle> =
        if (s.isEmpty()) emptyList() else runCatching { Netflix.parse(JSONObject(s)) }.getOrDefault(emptyList())
}
