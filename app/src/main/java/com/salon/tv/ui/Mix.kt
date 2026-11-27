package com.salon.tv.ui

import com.salon.tv.data.Discover
import com.salon.tv.data.NfTitle
import com.salon.tv.data.YtVideo
import java.time.Duration
import java.time.OffsetDateTime
import kotlin.random.Random

/** Öneriler bu aralıkla yeniden karılır. */
const val MIX_SLOT_MS = 20 * 60_000L

private const val FOLLOWED_MAX_DAYS = 21L
private const val DISCOVER_MAX_DAYS = 8L

/**
 * Ana ekranın "Senin için" listesi. Her 20 dakikalık dilimde farklı, dilim içinde sabit:
 * - takip edilen kanallardan son 3 haftanın videoları (en yenisi öne)
 * - Türkiye'de bugün çok izlenenler
 * - gündem, futbol, finans, dünya, gezi, yemek, teknoloji kategorilerinden birer güncel video
 * - Netflix Türkiye Top 10
 * Eski videolar (takip: 21 gün, keşif: 8 gün) hiç gelmez.
 */
fun mixFeatures(
    followed: List<YtVideo>,
    discover: Discover?,
    netflix: List<NfTitle>,
    slot: Long,
    now: OffsetDateTime = OffsetDateTime.now(),
): List<Feature> {
    val rnd = Random(slot)
    fun age(v: YtVideo) = Duration.between(v.published, now).toDays()
    val seen = HashSet<String>()

    // Takip edilen kanallar: en yeni 2 + rastgele 2 (kanal başına bir)
    val fresh = followed.filter { age(it) <= FOLLOWED_MAX_DAYS }.sortedByDescending { it.published }
    val fol = (fresh.take(2) + fresh.drop(2).distinctBy { it.channel }.shuffled(rnd).take(2))
        .filter { seen.add(it.id) }
        .map { yt(it, "Takip ettiğin · ${it.channel}") }

    // Türkiye'de bugün çok izlenen: ilk 10'dan 2
    val trend = (discover?.trending ?: emptyList()).filter { age(it) <= DISCOVER_MAX_DAYS }.take(10)
        .shuffled(rnd).filter { seen.add(it.id) }.take(2)
        .map { yt(it, "Türkiye'de bugün çok izlenen · ${it.channel}") }

    // Kategoriler: her birinin en çok izlenen 6 videosundan biri, kategorilerden 5'i
    val cats = (discover?.categories ?: emptyMap()).values.toList().shuffled(rnd).mapNotNull { list ->
        list.filter { age(it) <= DISCOVER_MAX_DAYS }.take(6).shuffled(rnd).firstOrNull { seen.add(it.id) }
    }.take(5).map { yt(it, "${it.category} · ${it.channel}") }

    // Netflix: dizilerden ve filmlerden dönüşümlü 2
    val nfAll = netflix.filter { it.tv }.take(3) + netflix.filter { !it.tv }.take(3)
    val nf = if (nfAll.isEmpty()) emptyList() else List(minOf(2, nfAll.size)) { i -> nfAll[((slot * 2 + i) % nfAll.size).toInt()] }
        .distinctBy { it.id }.map(::netflixFeature)

    // Sıra: ilk kart dönüşümlü olarak takip edilen ya da bugünün trendi; gerisi karışık
    val head = if (slot % 2 == 0L) (fol.take(1) + trend.take(1)) else (trend.take(1) + fol.take(1))
    val rest = (fol.drop(1) + trend.drop(1) + cats + nf).shuffled(rnd)
    return (head + rest).distinctBy { it.key }
}

private fun yt(v: YtVideo, tag: String) = Feature(
    key = "yt:" + v.id, source = Source.YOUTUBE, title = v.title, tag = tag,
    subtitle = listOf(views(v.views), ago(v.published)).filter { it.isNotEmpty() }.joinToString(" · "),
    image = v.maxres, fallback = v.hq, thumb = v.hq, payload = v,
)

fun netflixFeature(t: NfTitle) = Feature(
    key = "nf:" + t.id, source = Source.NETFLIX, title = t.title,
    tag = "Türkiye'de #${t.rank} · ${if (t.tv) "dizi" else "film"}",
    subtitle = if (t.tv) "Dizi · ${t.season}" else "Film",
    image = t.image, logo = t.logo.ifEmpty { null }, payload = t,
)
