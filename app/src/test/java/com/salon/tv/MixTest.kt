package com.salon.tv

import com.salon.tv.data.Discover
import com.salon.tv.data.YtVideo
import com.salon.tv.ui.mixFeatures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime

class MixTest {
    private val now = OffsetDateTime.parse("2026-11-27T19:00:00Z")
    private fun v(id: String, ch: String, daysAgo: Long, cat: String = "") =
        YtVideo(id, "Video $id", ch, now.minusDays(daysAgo), 1000, cat)

    private val followed = listOf(
        v("f1", "Eko Rotam", 1), v("f2", "Uğur Kola", 2), v("f3", "Burak Durgun", 4), v("f4", "Refika", 6),
        v("f5", "Eko Rotam", 9), v("old", "Refika", 40),
    )
    private val discover = Discover(
        trending = (1..12).map { v("t$it", "Kanal $it", 0) } + v("eski-trend", "X", 30),
        categories = listOf("Futbol", "Gündem", "Finans", "Gezi", "Yemek", "Dünya", "Teknoloji")
            .associate { c -> c to (1..6).map { v("$c$it", "$c kanal $it", 1, c) } },
        updated = now,
    )

    @Test
    fun eskiVideolarGelmez() {
        for (slot in 0L..50L) {
            val keys = mixFeatures(followed, discover, emptyList(), slot, now).map { it.key }
            assertTrue("40 günlük video gelmemeli", "yt:old" !in keys)
            assertTrue("30 günlük trend gelmemeli", "yt:eski-trend" !in keys)
        }
    }

    @Test
    fun karisikVeDilimeGoreDegisir() {
        val a = mixFeatures(followed, discover, emptyList(), 100, now)
        val b = mixFeatures(followed, discover, emptyList(), 101, now)
        assertEquals("aynı dilim aynı sıra", a.map { it.key }, mixFeatures(followed, discover, emptyList(), 100, now).map { it.key })
        assertNotEquals("sonraki dilim farklı", a.map { it.key }, b.map { it.key })
        val tags = a.map { it.tag.substringBefore(" ·") }.toSet()
        assertTrue("takip edilen var: $tags", tags.contains("Takip ettiğin"))
        assertTrue("bugünün trendi var: $tags", tags.contains("Türkiye'de bugün çok izlenen"))
        assertTrue("en az 4 kategori: $tags", tags.count { it in setOf("Futbol", "Gündem", "Finans", "Gezi", "Yemek", "Dünya", "Teknoloji") } >= 4)
        assertEquals("tekrar yok", a.size, a.map { it.key }.toSet().size)
        println("dilim 100: " + a.joinToString { it.tag.substringBefore(" ·") })
        println("dilim 101: " + b.joinToString { it.tag.substringBefore(" ·") })
    }
}
