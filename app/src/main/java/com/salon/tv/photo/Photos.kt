package com.salon.tv.photo

import android.content.Context
import com.salon.tv.data.Net
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/** Ekran koruyucu görseli: TMDB'den film afişi ya da film sahnesi. */
data class Photo(val url: String, val width: Int, val height: Int, val title: String, val tr: String, val year: String, val author: String, val category: String, val license: String, val director: String = "", val stars: String = "", val tagline: String = "")

/**
 * Kült filmlerden binlerce afiş ve sahnenin listesi. GitHub Actions haftada iki kez tools/ekran_koruyucu.py ile
 * yeni, rastgele bir seçki hazırlar (veri/ekran-koruyucu.json); TV günde bir indirir, dosyada saklar.
 */
object Photos {
    private const val URL_JSON = "https://raw.githubusercontent.com/elnino9000/Salon-tv/main/veri/ekran-koruyucu.json"
    private const val DAY_MS = 24 * 60 * 60_000L

    @Volatile private var cache: List<Photo>? = null

    suspend fun list(ctx: Context): List<Photo> = withContext(Dispatchers.IO) {
        val f = File(ctx.filesDir, "sinema-kareleri.json")
        val stale = !f.exists() || System.currentTimeMillis() - f.lastModified() > DAY_MS
        if (stale) runCatching { Net.json(URL_JSON) }.onSuccess { o ->
            f.writeText(o.toString()); cache = parse(o)
        }
        cache ?: runCatching { parse(JSONObject(f.readText())) }.getOrNull()?.also { cache = it } ?: emptyList()
    }

    private fun parse(o: JSONObject): List<Photo> {
        val cats = o.getJSONObject("categories")
        val out = ArrayList<Photo>()
        for (key in cats.keys()) {
            val c = cats.getJSONObject(key)
            val label = c.getString("label")
            val items = c.getJSONArray("photos")
            for (i in 0 until items.length()) {
                val p = items.getJSONObject(i)
                out += Photo(p.getString("u").substringBefore('?'), p.optInt("w"), p.optInt("h"), p.optString("t"), p.optString("tr"), p.optString("y"), p.optString("a"), p.optString("g").ifEmpty { p.optString("a").take(12) }, p.optString("l"), p.optString("d"), p.optString("o"), p.optString("s"))
            }
        }
        return out
    }

    /**
     * Ekrana uygun boyut: 4K ekranda 3840 px, diğerlerinde 1920 px (Wikimedia'nın standart küçük boyutları).
     * Özgün görsel istenen boyuttan küçükse özgünü kullanılır.
     * .../commons/a/ab/Ad.jpg → .../commons/thumb/a/ab/Ad.jpg/1920px-Ad.jpg
     */
    fun sized(p: Photo, screenWidth: Int): String {
        val want = if (screenWidth >= 3000) 3840 else 1920
        if (p.width in 1..want) return p.url
        val i = p.url.indexOf("/commons/")
        if (i < 0) return p.url
        val name = p.url.substringAfterLast('/')
        return p.url.substring(0, i) + "/commons/thumb/" + p.url.substring(i + 9) + "/${want}px-" + name
    }
}
