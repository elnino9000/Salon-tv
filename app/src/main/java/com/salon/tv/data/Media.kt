package com.salon.tv.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Xml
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
import java.time.OffsetDateTime

// ----------------------------------------------------------------- YouTube

data class YtChannel(val id: String, val name: String)

data class YtVideo(
    val id: String,
    val title: String,
    val channel: String,
    val published: OffsetDateTime,
    val views: Long,
    val category: String = "", // keşif listesinden geldiyse: "Futbol", "Gezi"…
) {
    val thumb get() = "https://i.ytimg.com/vi/$id/mqdefault.jpg"
    val hq get() = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
    val maxres get() = "https://i.ytimg.com/vi/$id/maxresdefault.jpg"
}

/**
 * Takip edilen kanalların son videoları. YouTube'un herkese açık RSS akışı kullanılır;
 * hesap ya da API anahtarı gerekmez. (YouTube izleme geçmişini başka uygulamalara vermez.)
 */
object YouTube {
    const val PKG = "com.google.android.youtube.tv"

    suspend fun latest(channels: List<YtChannel>, opens: Map<String, Int>): List<YtVideo> = coroutineScope {
        channels.map { c -> async { runCatching { feed(c.id) }.getOrDefault(emptyList()) } }
            .awaitAll().flatten()
            // Sık açtığın kanallar bir gün öne alınır; gerisi en yeniden eskiye
            .sortedByDescending { v -> v.published.toEpochSecond() + 86_400L * minOf(opens[v.channel] ?: 0, 3) }
            .distinctBy { it.id }
            .take(24)
    }

    private suspend fun feed(channelId: String): List<YtVideo> = withContext(Dispatchers.IO) {
        val c = URL("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        try {
            c.inputStream.use { parse(it) }
        } finally {
            c.disconnect()
        }
    }

    private fun parse(input: java.io.InputStream): List<YtVideo> {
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
                            out += YtVideo(id, title.trim(), author, OffsetDateTime.parse(published), views)
                        }
                    }
                    tag = ""
                }
            }
        }
        return out
    }

    /** "@kanal", kanal bağlantısı ya da "UC…" kimliğinden kanalı bulur. */
    suspend fun resolve(input: String): YtChannel = withContext(Dispatchers.IO) {
        val q = input.trim().removeSuffix("/")
        val direct = Regex("(UC[A-Za-z0-9_-]{22})").find(q)?.value
        val id = direct ?: run {
            val handle = Regex("@[A-Za-z0-9._-]+").find(q)?.value ?: ("@" + q.substringAfterLast('/').removePrefix("@"))
            findChannelId("https://www.youtube.com/$handle") ?: error("Kanal bulunamadı: $input")
        }
        val name = runCatching {
            val c = URL("https://www.youtube.com/feeds/videos.xml?channel_id=$id").openConnection() as HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            c.inputStream.bufferedReader().use { r ->
                Regex("<title>([^<]*)</title>").find(r.readText())?.groupValues?.get(1)
            }
        }.getOrNull() ?: error("Kanalın videoları alınamadı")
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
                    if (acc.length > 200_000) acc.delete(0, acc.length - 200) // eşleşme sınırda bölünmesin
                }
            }
        } finally {
            c.disconnect()
        }
        return null
    }

    fun open(ctx: Context, v: YtVideo) {
        val uri = Uri.parse("https://www.youtube.com/watch?v=${v.id}")
        val i = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(Intent(i).setPackage(PKG)) }.recoverCatching { ctx.startActivity(i) }
    }
}

/**
 * Türkiye'de güncel, çok izlenen videolar (kategorilere göre). GitHub Actions ~20 dakikada bir
 * tools/youtube_oneriler.py ile hazırlayıp `veri` dalına koyar; TV yalnızca bu küçük JSON'u indirir.
 */
class Discover(val trending: List<YtVideo>, val categories: Map<String, List<YtVideo>>, val updated: OffsetDateTime)

object Discovery {
    fun parse(o: JSONObject): Discover {
        val updated = runCatching { OffsetDateTime.parse(o.getString("updated")) }.getOrDefault(OffsetDateTime.now())
        fun list(a: JSONArray?, cat: String): List<YtVideo> = a?.let { arr ->
            List(arr.length()) { i ->
                val v = arr.getJSONObject(i)
                YtVideo(
                    id = v.getString("id"), title = v.getString("title"), channel = v.getString("ch"),
                    published = updated.minusMinutes((v.optDouble("hours", 0.0) * 60).toLong()),
                    views = v.optLong("views"), category = v.optString("cat").ifEmpty { cat },
                )
            }
        } ?: emptyList()
        val cats = o.optJSONObject("categories")
        return Discover(
            trending = list(o.optJSONArray("trending"), ""),
            categories = cats?.keys()?.asSequence()?.associateWith { k ->
                val c = cats.getJSONObject(k)
                list(c.optJSONArray("videos"), c.optString("label"))
            } ?: emptyMap(),
            updated = updated,
        )
    }
}

// ----------------------------------------------------------------- Netflix

data class NfTitle(val rank: Int, val id: String, val title: String, val season: String, val image: String, val logo: String, val tv: Boolean)

/**
 * Netflix Türkiye haftalık Top 10. Liste Netflix'in Tudum sayfasından GitHub Actions ile
 * haftada bir çıkarılır (tools/netflix_top10.py) ve depodaki küçük bir JSON'dan okunur.
 */
object Netflix {
    const val PKG = "com.netflix.ninja"
    private const val URL_JSON = "https://raw.githubusercontent.com/${Updater.REPO}/main/veri/netflix-tr.json"

    suspend fun top(): List<NfTitle> {
        val o = Net.json(URL_JSON)
        fun list(key: String, tv: Boolean): List<NfTitle> {
            val a = o.optJSONArray(key) ?: JSONArray()
            return List(a.length()) { i ->
                val x = a.getJSONObject(i)
                val raw = x.getString("title")
                // "Ethos: Season 2" → "Ethos" + "2. sezon"
                val m = Regex("^(.*?):\\s*(Season|Part|Volume)\\s*(\\d+)$").find(raw)
                val limited = raw.endsWith(": Limited Series")
                NfTitle(
                    rank = x.getInt("rank"),
                    id = x.getString("id"),
                    title = m?.groupValues?.get(1) ?: raw.removeSuffix(": Limited Series"),
                    season = when {
                        m != null -> "${m.groupValues[3]}. " + if (m.groupValues[2] == "Season") "sezon" else "bölüm"
                        limited -> "Mini dizi"
                        tv -> "Dizi"
                        else -> "Film"
                    },
                    image = x.optString("image"),
                    logo = x.optString("logo"),
                    tv = tv,
                )
            }
        }
        return list("tv", true) + list("films", false)
    }

    fun toJson(list: List<NfTitle>): String = JSONArray(list.map {
        JSONObject().put("r", it.rank).put("i", it.id).put("t", it.title).put("s", it.season)
            .put("img", it.image).put("l", it.logo).put("tv", it.tv)
    }).toString()

    fun fromJson(s: String): List<NfTitle> = runCatching {
        val a = JSONArray(s)
        List(a.length()) { i ->
            val o = a.getJSONObject(i)
            NfTitle(o.getInt("r"), o.getString("i"), o.getString("t"), o.getString("s"), o.getString("img"), o.getString("l"), o.getBoolean("tv"))
        }
    }.getOrDefault(emptyList())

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
