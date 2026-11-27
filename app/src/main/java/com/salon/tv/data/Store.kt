package com.salon.tv.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class SortMode(val label: String) {
    MANUAL("Elle sıralanmış"),
    USAGE("En çok kullanılan"),
    AZ("A'dan Z'ye");

    fun next(): SortMode = entries[(ordinal + 1) % entries.size]
}

/** Tüm ayarlar cihazda, SharedPreferences içinde durur. Hiçbir yere gönderilmez. */
class Store(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("salon", Context.MODE_PRIVATE)

    // ---------------------------------------------------------------- Kişisel
    var name: String
        get() = p.getString("name", "Onur") ?: "Onur"
        set(v) = p.edit().putString("name", v.trim()).apply()

    var city: String
        get() = p.getString("city", "İstanbul") ?: "İstanbul"
        set(v) = p.edit().putString("city", v.trim()).remove("geo").remove("weatherCache").putLong("at_weather", 0).apply()

    var geo: Geo?
        get() = p.getString("geo", null)?.let {
            runCatching { JSONObject(it).let { o -> Geo(o.getString("name"), o.getDouble("lat"), o.getDouble("lon")) } }.getOrNull()
        }
        set(v) = p.edit().putString("geo", v?.let { JSONObject().put("name", it.name).put("lat", it.lat).put("lon", it.lon).toString() }).apply()

    var use24h: Boolean
        get() = p.getBoolean("use24h", true)
        set(v) = p.edit().putBoolean("use24h", v).apply()

    // ---------------------------------------------------------------- Piyasa ve hava
    var tickers: List<String>
        get() = (p.getString("tickers", null) ?: DEFAULT_TICKERS).split(',').map { it.trim() }.filter { it.isNotEmpty() }
        set(v) = p.edit().putString("tickers", v.joinToString(",") { it.trim().uppercase() }).putLong("at_quotes", 0).apply()

    var showMarkets: Boolean
        get() = p.getBoolean("showMarkets", true)
        set(v) = p.edit().putBoolean("showMarkets", v).apply()

    var showWeather: Boolean
        get() = p.getBoolean("showWeather", true)
        set(v) = p.edit().putBoolean("showWeather", v).apply()

    // ---------------------------------------------------------------- Uygulamalar
    var sortMode: SortMode
        get() = runCatching { SortMode.valueOf(p.getString("sort", "MANUAL")!!) }.getOrDefault(SortMode.MANUAL)
        set(v) = p.edit().putString("sort", v.name).apply()

    var order: List<String>
        get() = readList("order")
        set(v) = writeList("order", v)

    var hidden: Set<String>
        get() = readList("hidden").toSet()
        set(v) = writeList("hidden", v.toList())

    fun launchCount(key: String): Int = counts()[key] ?: 0

    fun recordLaunch(key: String) {
        val o = JSONObject(p.getString("counts", "{}") ?: "{}")
        o.put(key, o.optInt(key, 0) + 1)
        p.edit().putString("counts", o.toString()).apply()
    }

    private fun counts(): Map<String, Int> = runCatching {
        val o = JSONObject(p.getString("counts", "{}")!!)
        o.keys().asSequence().associateWith { o.getInt(it) }
    }.getOrDefault(emptyMap())

    // ---------------------------------------------------------------- YouTube
    /** Elle takip edilen kanallar (telefon sayfasından). */
    var ytChannels: List<YtChannel>
        get() = runCatching {
            val a = JSONArray(p.getString("ytChannels", "[]"))
            List(a.length()) { val o = a.getJSONObject(it); YtChannel(o.getString("id"), o.getString("name")) }
        }.getOrDefault(emptyList())
        set(v) = p.edit().putString("ytChannels", JSONArray(v.map { JSONObject().put("id", it.id).put("name", it.name) }).toString())
            .putLong("at_followed", 0).apply()

    /** Elle eklenen ilgi alanları ("yapay zeka", "formula 1"…). */
    var interests: List<String>
        get() = readList("interests")
        set(v) = p.edit().putString("interests", JSONArray(v.distinct().take(8)).toString()).putLong("at_interests", 0).apply()

    /** Salon'dan açılan son videolar: (başlık, kanal kimliği, kanal adı). İlgi alanı ve sık izlenen kanal buradan çıkar. */
    fun ytHistory(): List<Triple<String, String, String>> = runCatching {
        val a = JSONArray(p.getString("ytHistory", "[]"))
        List(a.length()) { val e = a.getJSONArray(it); Triple(e.getString(0), e.optString(1), e.optString(2)) }
    }.getOrDefault(emptyList())

    fun recordYtOpen(title: String, channelId: String, channel: String) {
        val h = (ytHistory() + Triple(title, channelId, channel)).takeLast(40)
        p.edit().putString("ytHistory", JSONArray(h.map { JSONArray(listOf(it.first, it.second, it.third)) }).toString())
            .putLong("at_interests", 0).apply()
    }

    // ---------------------------------------------------------------- Önbellek: açılışta anında göstermek için
    fun cache(key: String): String = p.getString("c_$key", "") ?: ""
    fun saveCache(key: String, value: String) = p.edit().putString("c_$key", value).putLong("at_$key", System.currentTimeMillis()).apply()
    fun fetchedAt(key: String): Long = p.getLong("at_$key", 0L)
    fun saveCacheTime(key: String) = p.edit().putLong("at_$key", System.currentTimeMillis()).apply()

    var weatherCache: String
        get() = cache("weather")
        set(v) = saveCache("weather", v)

    // ---------------------------------------------------------------- Güncelleme
    var lastUpdateCheck: Long
        get() = p.getLong("updCheck", 0L)
        set(v) = p.edit().putLong("updCheck", v).apply()

    var availableUpdate: String
        get() = p.getString("updVer", "") ?: ""
        set(v) = p.edit().putString("updVer", v).apply()

    // ---------------------------------------------------------------- Diğer
    /** Salon ana ekranında kaç dakika işlem yapılmazsa fotoğraf gösterisi açılsın (0 = kapalı). */
    var photoIdleMin: Int
        get() = p.getInt("photoIdleMin", 20)
        set(v) = p.edit().putInt("photoIdleMin", v).apply()

    var panelPin: String
        get() = p.getString("panelPin", "") ?: ""
        set(v) = p.edit().putString("panelPin", v).apply()

    var welcomed: Boolean
        get() = p.getBoolean("welcomed", false)
        set(v) = p.edit().putBoolean("welcomed", v).apply()

    /** Ekran koruyucu için son hava durumu özeti. */
    var lastWeatherLine: String
        get() = p.getString("weatherLine", "") ?: ""
        set(v) = p.edit().putString("weatherLine", v).apply()

    private fun readList(key: String): List<String> = runCatching {
        val a = JSONArray(p.getString(key, "[]"))
        List(a.length()) { a.getString(it) }
    }.getOrDefault(emptyList())

    private fun writeList(key: String, v: List<String>) = p.edit().putString(key, JSONArray(v).toString()).apply()

    companion object {
        const val DEFAULT_TICKERS = "USDTRY=X,EURTRY=X,GRAM,XU100.IS"
        const val MAX_TICKERS = 6
    }
}

data class Geo(val name: String, val lat: Double, val lon: Double)
