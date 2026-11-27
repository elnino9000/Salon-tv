package com.salon.tv.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class ThemeName(val label: String) {
    KOYU("Koyu"),
    BORDO("Bordo"),
    GECE("Gece mavisi"),
    ORMAN("Orman yeşili");

    fun next(): ThemeName = entries[(ordinal + 1) % entries.size]
}

/** Ana ekranın düzeni: Sinema (büyük görsel + satırlar) ya da Fiyort (görsel + sağda dikey liste). */
enum class LayoutName(val label: String) {
    SINEMA("Sinema"),
    FIYORT("Fiyort");

    fun next(): LayoutName = entries[(ordinal + 1) % entries.size]
}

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
        get() = p.getString("name", "Onur") ?: "Onur"
        set(v) = p.edit().putString("name", v.trim()).apply()

    var city: String
        get() = p.getString("city", "İstanbul") ?: "İstanbul"
        set(v) {
            p.edit().putString("city", v.trim()).remove("geo").remove("weatherCache").apply()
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

    var sortMode: SortMode
        get() = runCatching { SortMode.valueOf(p.getString("sort", "MANUAL")!!) }.getOrDefault(SortMode.MANUAL)
        set(v) = p.edit().putString("sort", v.name).apply()

    var order: List<String>
        get() = readList("order")
        set(v) = writeList("order", v)

    var hidden: Set<String>
        get() = readList("hidden").toSet()
        set(v) = writeList("hidden", v.toList())

    var theme: ThemeName
        get() {
            // Koyu tema gelince bir kerelik geçiş: eski varsayılan (Bordo) kullananlar Koyu'ya alınır
            if (!p.getBoolean("themeV2", false)) {
                if (p.getString("theme", "BORDO") == "BORDO") p.edit().putString("theme", "KOYU").apply()
                p.edit().putBoolean("themeV2", true).apply()
            }
            return runCatching { ThemeName.valueOf(p.getString("theme", "KOYU")!!) }.getOrDefault(ThemeName.KOYU)
        }
        set(v) = p.edit().putString("theme", v.name).apply()

    fun launchCount(key: String): Int = counts()[key] ?: 0

    fun recordLaunch(key: String) {
        val c = counts().toMutableMap()
        c[key] = (c[key] ?: 0) + 1
        val o = JSONObject()
        c.forEach { (k, n) -> o.put(k, n) }
        val log = (launchLog() + (key to System.currentTimeMillis())).takeLast(MAX_LOG)
        val a = JSONArray(log.map { JSONArray(listOf(it.first, it.second)) })
        p.edit().putString("counts", o.toString()).putString("log", a.toString()).apply()
    }

    /** Son açılışlar: (uygulama, zaman). Öneri kartı için; cihazdan çıkmaz. */
    fun launchLog(): List<Pair<String, Long>> = runCatching {
        val a = JSONArray(p.getString("log", "[]"))
        List(a.length()) { val e = a.getJSONArray(it); e.getString(0) to e.getLong(1) }
    }.getOrDefault(emptyList())

    // Açılışta anında göstermek için son veriler
    var quotesCache: String
        get() = p.getString("quotesCache", "") ?: ""
        set(v) = p.edit().putString("quotesCache", v).apply()

    var quotesAt: Long
        get() = p.getLong("quotesAt", 0L)
        set(v) = p.edit().putLong("quotesAt", v).apply()

    var weatherCache: String
        get() = p.getString("weatherCache", "") ?: ""
        set(v) = p.edit().putString("weatherCache", v).apply()

    var lastUpdateCheck: Long
        get() = p.getLong("updCheck", 0L)
        set(v) = p.edit().putLong("updCheck", v).apply()

    /** Bulunan yeni sürüm ("0.1.7"); yoksa boş. */
    var availableUpdate: String
        get() = p.getString("updVer", "") ?: ""
        set(v) = p.edit().putString("updVer", v).apply()

    var layout: LayoutName
        get() = runCatching { LayoutName.valueOf(p.getString("layout", "SINEMA")!!) }.getOrDefault(LayoutName.SINEMA)
        set(v) = p.edit().putString("layout", v.name).apply()

    /** Takip edilen YouTube kanalları. Hiç ayarlanmadıysa başlangıç için birkaç gezi/yemek kanalı. */
    var ytChannels: List<YtChannel>
        get() = runCatching {
            val a = JSONArray(p.getString("ytChannels", null) ?: DEFAULT_CHANNELS)
            List(a.length()) { val o = a.getJSONObject(it); YtChannel(o.getString("id"), o.getString("name")) }
        }.getOrDefault(emptyList())
        set(v) = p.edit().putString("ytChannels", JSONArray(v.map { JSONObject().put("id", it.id).put("name", it.name) }).toString()).apply()

    /** Kanal adı → Salon'dan açılan video sayısı (sık izlenen kanallar öne çıksın). */
    fun ytOpens(): Map<String, Int> = runCatching {
        val o = JSONObject(p.getString("ytOpens", "{}")!!)
        o.keys().asSequence().associateWith { o.getInt(it) }
    }.getOrDefault(emptyMap())

    fun recordYtOpen(channel: String) {
        val o = JSONObject(p.getString("ytOpens", "{}")!!)
        o.put(channel, o.optInt(channel, 0) + 1)
        p.edit().putString("ytOpens", o.toString()).apply()
    }

    /** Salon ana ekranında kaç dakika işlem yapılmazsa fotoğraf gösterisi açılsın (0 = kapalı). */
    var photoIdleMin: Int
        get() = p.getInt("photoIdleMin", 20)
        set(v) = p.edit().putInt("photoIdleMin", v).apply()

    var discoverCache: String
        get() = p.getString("discoverCache", "") ?: ""
        set(v) = p.edit().putString("discoverCache", v).apply()

    var netflixCache: String
        get() = p.getString("nfCache", "") ?: ""
        set(v) = p.edit().putString("nfCache", v).apply()

    /** Telefon panelinin 4 haneli PIN'i (ilk açılışta rastgele üretilir). */
    var panelPin: String
        get() = p.getString("panelPin", "") ?: ""
        set(v) = p.edit().putString("panelPin", v).apply()

    /** İlk açılış karşılama penceresi gösterildi mi. */
    var welcomed: Boolean
        get() = p.getBoolean("welcomed", false)
        set(v) = p.edit().putBoolean("welcomed", v).apply()

    /** Ekran koruyucu için kısa piyasa özeti. */
    var lastMarketLine: String
        get() = p.getString("marketLine", "") ?: ""
        set(v) = p.edit().putString("marketLine", v).apply()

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
        const val DEFAULT_TICKERS = "USDTRY=X,EURTRY=X,GRAM,XU100.IS"
        private const val DEFAULT_CHANNELS = """[
            {"id":"UCt-kljHgMy9P0AvcVcBHy3g","name":"Eko Rotam"},
            {"id":"UC8eiIqFeGHv8EImu7FAZPYw","name":"Uğur Kola"},
            {"id":"UCfIOM2FhhCPc8ap9T_NoMjQ","name":"Burak Durgun"},
            {"id":"UCO3MaQR-Vh6cgBZRlD44jWg","name":"Refika'nın Mutfağı"}
        ]"""
        const val MAX_TICKERS = 6
        private const val MAX_LOG = 400
    }
}

data class Geo(val name: String, val lat: Double, val lon: Double)
