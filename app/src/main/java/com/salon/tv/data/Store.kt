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

    var name: String
        get() = p.getString("name", "") ?: ""
        set(v) = p.edit().putString("name", v.trim()).apply()

    var city: String
        get() = p.getString("city", "İstanbul") ?: "İstanbul"
        set(v) {
            p.edit().putString("city", v.trim()).remove("geo").apply()
        }

    /** Şehrin koordinatları (geocoding sonucu önbelleği). */
    var geo: Geo?
        get() = p.getString("geo", null)?.let {
            runCatching {
                val o = JSONObject(it)
                Geo(o.getString("name"), o.getDouble("lat"), o.getDouble("lon"))
            }.getOrNull()
        }
        set(v) {
            val s = v?.let { JSONObject().put("name", it.name).put("lat", it.lat).put("lon", it.lon).toString() }
            p.edit().putString("geo", s).apply()
        }

    var tickers: List<String>
        get() = (p.getString("tickers", null) ?: DEFAULT_TICKERS).split(',').map { it.trim() }.filter { it.isNotEmpty() }
        set(v) = p.edit().putString("tickers", v.joinToString(",") { it.trim().uppercase() }).apply()

    var use24h: Boolean
        get() = p.getBoolean("use24h", true)
        set(v) = p.edit().putBoolean("use24h", v).apply()

    var showMarkets: Boolean
        get() = p.getBoolean("showMarkets", true)
        set(v) = p.edit().putBoolean("showMarkets", v).apply()

    var showWeather: Boolean
        get() = p.getBoolean("showWeather", true)
        set(v) = p.edit().putBoolean("showWeather", v).apply()

    var homeKey: Boolean
        get() = p.getBoolean("homeKey", true)
        set(v) = p.edit().putBoolean("homeKey", v).apply()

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
        val c = counts().toMutableMap()
        c[key] = (c[key] ?: 0) + 1
        val o = JSONObject()
        c.forEach { (k, n) -> o.put(k, n) }
        p.edit().putString("counts", o.toString()).apply()
    }

    /** Ekran koruyucu için son hava durumu özeti. */
    var lastWeatherLine: String
        get() = p.getString("weatherLine", "") ?: ""
        set(v) = p.edit().putString("weatherLine", v).apply()

    private fun counts(): Map<String, Int> = runCatching {
        val o = JSONObject(p.getString("counts", "{}")!!)
        o.keys().asSequence().associateWith { o.getInt(it) }
    }.getOrDefault(emptyMap())

    private fun readList(key: String): List<String> = runCatching {
        val a = JSONArray(p.getString(key, "[]"))
        List(a.length()) { a.getString(it) }
    }.getOrDefault(emptyList())

    private fun writeList(key: String, v: List<String>) {
        p.edit().putString(key, JSONArray(v).toString()).apply()
    }

    companion object {
        const val DEFAULT_TICKERS = "XU100.IS,USDTRY=X,EURTRY=X,GRAM,BTC-USD"
    }
}

data class Geo(val name: String, val lat: Double, val lon: Double)
