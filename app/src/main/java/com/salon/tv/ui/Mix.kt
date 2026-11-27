package com.salon.tv.ui

import com.salon.tv.data.NfTitle
import com.salon.tv.data.YtVideo
import java.time.Duration
import java.time.OffsetDateTime
import kotlin.random.Random

/** Öneriler bu aralıkla yeniden karılır. */
const val MIX_SLOT_MS = 20 * 60_000L

/**
 * Ana ekranın "Senin için" listesi. Her 20 dakikalık dilimde farklı, dilim içinde sabit.
 * Netflix (temiz, yazısız kapaklar) büyük görselde öne alınır; YouTube kartları araya girer.
 * - Netflix: Türkiye Top 10, Dünya Top 10 ve benzer yapımlardan rastgele öneriler
 * - YouTube: Türkiye'nin son 1–2 günlük gündemi, ilgi alanların (son 7 gün), sık izlediğin kanallar (son 7 gün)
 */
fun mixFeatures(
    netflix: List<NfTitle>,
    trending: List<YtVideo>,
    interests: List<YtVideo>,
    followed: List<YtVideo>,
    slot: Long,
    now: OffsetDateTime = OffsetDateTime.now(),
): List<Feature> {
    val rnd = Random(slot)
    fun hours(v: YtVideo) = Duration.between(v.published, now).toHours()

    val nfSeen = HashSet<String>()
    fun nf(list: String, n: Int, random: Boolean) = netflix.filter { it.list == list }
        .let { if (random) it.shuffled(rnd) else it }
        .filter { nfSeen.add(it.name) }.take(n)
    val nfTr = nf("tr_tv", 2, false) + nf("tr_film", 1, false)
    val nfWorld = nf("world_tv", 1, false) + nf("world_film", 1, false)
    val nfPicks = nf("picks", 4, true)
    val nfAll = (nfTr + nfWorld + nfPicks).map(::netflixFeature)

    val ytSeen = HashSet<String>()
    val chSeen = HashSet<String>()
    fun yt(list: List<YtVideo>, maxHours: Long, n: Int, tag: (YtVideo) -> String) =
        list.filter { hours(it) <= maxHours }.take(15).shuffled(rnd)
            .filter { ytSeen.add(it.id) && chSeen.add(it.channel) }.take(n)
            .map { youtubeFeature(it, tag(it)) }
    val ytAll = (
        yt(followed, 7 * 24, 2) { "Sık izlediğin · ${it.channel}" } +
            yt(interests, 7 * 24, 3) { "İlgi alanın · ${it.channel}" } +
            yt(trending, 48, 4) { "Gündem · ${it.channel}" }
        ).shuffled(rnd)

    // Netflix ile başla, sonra dönüşümlü: N, Y, N, Y…
    val out = ArrayList<Feature>()
    val a = nfAll.iterator()
    val b = ytAll.iterator()
    while (a.hasNext() || b.hasNext()) {
        if (a.hasNext()) out += a.next()
        if (b.hasNext()) out += b.next()
    }
    return out
}

private fun youtubeFeature(v: YtVideo, tag: String) = Feature(
    key = "yt:" + v.id, source = Source.YOUTUBE, title = calmTitle(v.title), tag = tag,
    meta = listOf(views(v.views), ago(v.published)).filter { it.isNotEmpty() }.joinToString(" · "),
    desc = "", image = v.maxres, thumb = v.hq, payload = v,
)

fun netflixFeature(t: NfTitle): Feature {
    val tag = when (t.list) {
        "tr_tv", "tr_film" -> "Türkiye'de #${t.rank} · ${if (t.tv) "dizi" else "film"}"
        "world_tv", "world_film" -> "Dünyada #${t.rank} · ${if (t.tv) "dizi" else "film"}"
        else -> "Senin için · ${if (t.tv) "dizi" else "film"}"
    }
    val meta = listOfNotNull(
        t.imdb?.let { "★ ${imdb(it)} IMDb" },
        t.genre.ifEmpty { null },
        if (t.tv && t.seasons > 0) "${t.seasons} sezon" else null,
        t.year.ifEmpty { null },
        t.age.ifEmpty { null },
    ).joinToString("  ·  ")
    return Feature(
        key = "nf:" + t.id, source = Source.NETFLIX, title = t.name, tag = tag, meta = meta, desc = t.desc,
        image = t.art, thumb = t.art, logo = t.logo.ifEmpty { null }, payload = t,
    )
}
