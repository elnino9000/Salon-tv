package com.salon.tv.data

import android.content.Context
import org.json.JSONObject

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
    /** Piyasa ekranı açıkken kaç dakika işlem yapılmazsa fotoğraf gösterisi açılsın (0 = kapalı). */
    var photoIdleMin: Int
        get() = p.getInt("photoIdleMin", 20)
        set(v) = p.edit().putInt("photoIdleMin", v).apply()

    /** Ekran koruyucu için son hava durumu özeti. */
    var lastWeatherLine: String
        get() = p.getString("weatherLine", "") ?: ""
        set(v) = p.edit().putString("weatherLine", v).apply()

    companion object {
        const val DEFAULT_TICKERS = "USDTRY=X,EURTRY=X,GRAM,XU100.IS"
        const val MAX_TICKERS = 6
    }
}

data class Geo(val name: String, val lat: Double, val lon: Double)
