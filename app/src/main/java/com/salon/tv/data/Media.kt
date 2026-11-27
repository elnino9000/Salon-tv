package com.salon.tv.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Xml
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.OffsetDateTime

// ================================================================= YouTube

@Immutable
data class YtChannel(val id: String, val name: String)

@Immutable
data class YtVideo(
    val id: String,
    val title: String,
    val channel: String,
    val channelId: String,
    val published: OffsetDateTime,
    val views: Long,
) {
    val hq get() = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
    val maxres get() = "https://i.ytimg.com/vi/$id/maxresdefault.jpg"
}

/**
 * YouTube (hesap ya da API anahtarı olmadan):
 * - kanal akışları (RSS) — takip edilen ve sık izlenen kanallar
 * - arama ("bu hafta yüklenen + izlenmeye göre") — ilgi alanları
 * YouTube izleme geçmişini başka uygulamalara vermez; Salon kendi açtığın videolardan öğrenir.
 */
object YouTube {
    const val PKG = "com.google.android.youtube.tv"
    private const val WEEK_BY_VIEWS = "CAMSBAgDEAE"

    suspend fun channels(ids: List<String>): List<YtVideo> = coroutineScope {
        ids.distinct().take(10).map { id -> async { runCatching { feed(id) }.getOrDefault(emptyList()) } }.awaitAll().flatten()
    }

    private suspend fun feed(channelId: String): List<YtVideo> = withContext(Dispatchers.IO) {
        val c = URL("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        try { c.inputStream.use { parseFeed(it, channelId) } } finally { c.disconnect() }
    }

    private fun parseFeed(input: java.io.InputStream, channelId: String): List<YtVideo> {
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        p.setInput(input, "UTF-8")
        val out = ArrayList<YtVideo>()
        var inEntry = false
        var id = ""; var title = ""; var author = ""; var published = ""; var views = 0L; var short = false
        var tag = ""
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> {
                    tag = p.name
                    if (tag == "entry") { inEntry = true; id = ""; title = ""; author = ""; published = ""; views = 0; short = false }
                    // Kısa videolar (shorts) dikey ve tek sahne: ana ekranda yer almaz
                    if (inEntry && tag == "link" && p.getAttributeValue(null, "href")?.contains("/shorts/") == true) short = true
                    if (inEntry && tag == "media:statistics") views = p.getAttributeValue(null, "views")?.toLongOrNull() ?: 0
                }
                XmlPullParser.TEXT -> if (inEntry) when (tag) {
                    "yt:videoId" -> id += p.text.trim()
                    "title" -> title += p.text
                    "name" -> author += p.text.trim()
                    "published" -> published += p.text.trim()
                }
                XmlPullParser.END_TAG -> {
                    if (p.name == "entry") {
                        inEntry = false
                        if (id.isNotEmpty() && !short && !title.contains("#shorts", ignoreCase = true)) runCatching {
                            out += YtVideo(id, title.trim(), author, channelId, OffsetDateTime.parse(published), views)
                        }
                    }
                    tag = ""
                }
            }
        }
        return out
    }

    /** Bu hafta yüklenen, en çok izlenen videolar (kısa videolar ve canlı yayınlar hariç). */
    suspend fun search(query: String): List<YtVideo> = withContext(Dispatchers.IO) {
        val url = "https://www.youtube.com/results?search_query=" + URLEncoder.encode(query, "UTF-8") + "&sp=$WEEK_BY_VIEWS&gl=TR&hl=tr"
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 20_000
        c.setRequestProperty("User-Agent", "Mozilla/5.0")
        c.setRequestProperty("Accept-Language", "tr-TR")
        c.setRequestProperty("Cookie", "SOCS=CAI; CONSENT=YES+")
        val html = try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
        val i = html.indexOf("var ytInitialData = ")
        if (i < 0) return@withContext emptyList()
        val data = JSONObject(html.substring(i + 20, html.indexOf(";</script>", i)))
        val now = OffsetDateTime.now()
        val out = ArrayList<YtVideo>()
        walk(data) { v ->
            runCatching {
                val length = v.optJSONObject("lengthText")?.optString("simpleText") ?: return@runCatching
                val pub = v.optJSONObject("publishedTimeText")?.optString("simpleText") ?: return@runCatching
                if ("yayınlandı" in pub) return@runCatching
                val sec = length.split(':').fold(0) { a, s -> a * 60 + s.toInt() }
                if (sec < 120 || sec > 75 * 60) return@runCatching
                val hours = hoursAgo(pub) ?: return@runCatching
                val owner = v.getJSONObject("ownerText").getJSONArray("runs").getJSONObject(0)
                val chId = owner.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId") ?: ""
                val runs = v.getJSONObject("title").getJSONArray("runs")
                val title = (0 until runs.length()).joinToString("") { runs.getJSONObject(it).optString("text") }
                val views = v.optJSONObject("viewCountText")?.optString("simpleText")?.filter(Char::isDigit)?.toLongOrNull() ?: 0
                out += YtVideo(v.getString("videoId"), title, owner.getString("text"), chId, now.minusMinutes((hours * 60).toLong()), views)
            }
        }
        out
    }

    private fun walk(o: Any?, on: (JSONObject) -> Unit) {
        when (o) {
            is JSONObject -> {
                o.optJSONObject("videoRenderer")?.let(on)
                val keys = o.keys()
                while (keys.hasNext()) walk(o.opt(keys.next()), on)
            }
            is JSONArray -> for (k in 0 until o.length()) walk(o.opt(k), on)
        }
    }

    private val AGE = listOf("dakika" to 1 / 60.0, "dk" to 1 / 60.0, "saat" to 1.0, "sa." to 1.0, "gün" to 24.0, "hafta" to 168.0, "ay" to 720.0, "yıl" to 8760.0)

    private fun hoursAgo(text: String): Double? {
        val m = Regex("(\\d+)\\s*(\\S+)").find(text) ?: return null
        val n = m.groupValues[1].toDouble()
        return AGE.firstOrNull { m.groupValues[2].startsWith(it.first) }?.let { n * it.second }
    }

    private val STOP = setOf(
        "için", "nasıl", "neden", "nedir", "olan", "gibi", "kadar", "daha", "bunu", "şimdi", "bütün", "yeni", "türkiye",
        "video", "vlog", "bölüm", "full", "with", "from", "this", "that", "your", "what", "about", "oldu", "olur", "olacak",
        "hakkında", "herkes", "artık", "sonra", "önce", "büyük", "küçük", "gerçek", "inanılmaz", "mutlaka",
    )

    /** Son açtığın video başlıklarından ilgi alanları: en sık geçen ikili ve tekli sözcükler. */
    fun autoInterests(titles: List<String>): List<String> {
        val words = titles.map { t ->
            t.lowercase(java.util.Locale.forLanguageTag("tr")).replace(Regex("[^\\p{L}\\p{N} ]"), " ")
                .split(' ').filter { it.length >= 4 && it !in STOP && it.any(Char::isLetter) }
        }
        val pairs = words.flatMap { w -> w.zipWithNext { a, b -> "$a $b" }.distinct() }.groupingBy { it }.eachCount()
        val singles = words.flatMap { it.distinct() }.groupingBy { it }.eachCount()
        val picked = pairs.filter { it.value >= 2 }.entries.sortedByDescending { it.value }.map { it.key }.take(2).toMutableList()
        singles.filter { it.value >= 2 }.entries.sortedByDescending { it.value }.map { it.key }
            .filter { s -> picked.none { s in it } }.take(3 - picked.size).let(picked::addAll)
        return picked
    }

    /** "@kanal", kanal bağlantısı ya da "UC…" kimliğinden kanalı bulur. */
    suspend fun resolve(input: String): YtChannel = withContext(Dispatchers.IO) {
        val q = input.trim().removeSuffix("/")
        val id = Regex("(UC[A-Za-z0-9_-]{22})").find(q)?.value ?: run {
            val handle = Regex("@[A-Za-z0-9._-]+").find(q)?.value ?: ("@" + q.substringAfterLast('/').removePrefix("@"))
            findChannelId("https://www.youtube.com/$handle") ?: error("Kanal bulunamadı: $input")
        }
        val c = URL("https://www.youtube.com/feeds/videos.xml?channel_id=$id").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        val name = c.inputStream.bufferedReader().use { r -> Regex("<title>([^<]*)</title>").find(r.readText())?.groupValues?.get(1) }
            ?: error("Kanalın videoları alınamadı")
        YtChannel(id, android.text.Html.fromHtml(name, 0).toString())
    }

    /** Kanal sayfası büyük (~2 MB); kimlik bulunur bulunmaz okumayı bırakır. */
    private fun findChannelId(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "Mozilla/5.0")
        c.setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9")
        val re = Regex("\"(?:externalId|channelId)\":\"(UC[A-Za-z0-9_-]{22})\"|/channel/(UC[A-Za-z0-9_-]{22})")
        try {
            c.inputStream.bufferedReader().use { r ->
                val buf = CharArray(64 * 1024)
                val acc = StringBuilder()
                while (true) {
                    val n = r.read(buf)
                    if (n < 0) break
                    acc.append(buf, 0, n)
                    re.find(acc)?.let { m -> return m.groupValues[1].ifEmpty { m.groupValues[2] } }
                    if (acc.length > 200_000) acc.delete(0, acc.length - 200)
                }
            }
        } finally { c.disconnect() }
        return null
    }

    fun open(ctx: Context, v: YtVideo) {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=${v.id}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(Intent(i).setPackage(PKG)) }.recoverCatching { ctx.startActivity(i) }
    }
}

/**
 * Türkiye'de son 1–2 günün gündemi: GitHub Actions ~20 dakikada bir tools/youtube_oneriler.py ile
 * hazırlayıp `veri` dalına koyar; TV yalnızca bu küçük JSON'u indirir.
 */
object Trending {
    const val URL_JSON = "https://raw.githubusercontent.com/${Updater.REPO}/veri/youtube-tr.json"

    fun parse(o: JSONObject): List<YtVideo> {
        val updated = runCatching { OffsetDateTime.parse(o.getString("updated")) }.getOrDefault(OffsetDateTime.now())
        val a = o.optJSONArray("trending") ?: return emptyList()
        return List(a.length()) { i ->
            val v = a.getJSONObject(i)
            YtVideo(
                v.getString("id"), v.getString("title"), v.getString("ch"), v.optString("chId"),
                updated.minusMinutes((v.optDouble("hours", 0.0) * 60).toLong()), v.optLong("views"),
            )
        }
    }
}

// ================================================================= Netflix

@Immutable
data class NfTitle(
    val id: String,
    val list: String,   // tr_tv, tr_film, world_tv, world_film, picks
    val rank: Int,
    val tv: Boolean,
    val name: String,
    val desc: String,
    val genre: String,
    val age: String,
    val year: String,
    val seasons: Int,
    val imdb: Double?,
    val art: String,
    val logo: String,
)

/**
 * Netflix: Türkiye ve Dünya Top 10, rastgele öneriler; Türkçe ad, açıklama, tür, sezon, IMDb puanıyla.
 * GitHub Actions her gün tools/netflix_top10.py ile hazırlar (veri/netflix-tr.json).
 */
object Netflix {
    const val PKG = "com.netflix.ninja"
    const val URL_JSON = "https://raw.githubusercontent.com/${Updater.REPO}/main/veri/netflix-tr.json"

    fun parse(o: JSONObject): List<NfTitle> = listOf("tr_tv", "tr_film", "world_tv", "world_film", "picks").flatMap { key ->
        val a = o.optJSONArray(key) ?: return@flatMap emptyList<NfTitle>()
        (0 until a.length()).mapNotNull { i ->
            val x = a.getJSONObject(i)
            val name = x.optString("name").ifEmpty { return@mapNotNull null }
            NfTitle(
                id = x.getString("id"), list = key, rank = x.optInt("rank"), tv = x.optString("kind") == "tv",
                name = name, desc = x.optString("desc"), genre = x.optString("genre"), age = x.optString("age"),
                year = x.optString("year"), seasons = x.optInt("seasons"),
                imdb = x.optDouble("imdb").takeIf { !it.isNaN() && it > 0 },
                art = x.optString("art"), logo = x.optString("logo"),
            )
        }
    }

    fun open(ctx: Context, t: NfTitle?) {
        val launch = ctx.packageManager.getLeanbackLaunchIntentForPackage(PKG) ?: ctx.packageManager.getLaunchIntentForPackage(PKG)
        if (t == null) {
            launch?.let { runCatching { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            return
        }
        // Netflix TV uygulaması title bağlantısıyla doğrudan yapımın sayfasını açar
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.netflix.com/title/${t.id}"))
            .setPackage(PKG).putExtra("source", "30").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }.recoverCatching { launch?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }
}
