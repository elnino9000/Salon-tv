package com.salon.tv.data

import android.content.Context
import org.json.JSONObject

/** Ekran koruyucunun küçük ayarları ve hava durumu önbelleği; cihazda durur, hiçbir yere gönderilmez. */
class Store(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("salon", Context.MODE_PRIVATE)

    val city: String get() = p.getString("city", "İstanbul") ?: "İstanbul"

    var geo: Geo?
        get() = p.getString("geo", null)?.let {
            runCatching { JSONObject(it).let { o -> Geo(o.getString("name"), o.getDouble("lat"), o.getDouble("lon")) } }.getOrNull()
        }
        set(v) = p.edit().putString("geo", v?.let { JSONObject().put("name", it.name).put("lat", it.lat).put("lon", it.lon).toString() }).apply()

    fun fetchedAt(key: String): Long = p.getLong("at_$key", 0L)

    var weatherCache: String
        get() = p.getString("c_weather", "") ?: ""
        set(v) = p.edit().putString("c_weather", v).putLong("at_weather", System.currentTimeMillis()).apply()

    /** Ekranda saatin yanında yazan hava özeti, ör. "☁️ 6° Kapalı". */
    var lastWeatherLine: String
        get() = p.getString("weatherLine", "") ?: ""
        set(v) = p.edit().putString("weatherLine", v).apply()
}

data class Geo(val name: String, val lat: Double, val lon: Double)
