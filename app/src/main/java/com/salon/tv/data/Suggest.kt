package com.salon.tv.data

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.pow

/**
 * Orta karttaki öneri: bu saatte, bu günlerde en çok açtığın uygulama.
 * Yalnızca Salon'dan yapılan açılışlara bakar; ek izin gerektirmez.
 */
object Suggest {
    enum class Slot(val label: String, val lines: List<String>) {
        MORNING("sabahı", listOf("Güne yavaş başla", "Kahven hazırsa başlayalım", "Haberlere bir göz at")),
        AFTERNOON("öğleden sonrası", listOf("Kısa bir mola iyi gelir", "Biraz kafa dağıtalım", "Öğleden sonra keyfi")),
        EVENING("akşamı", listOf("Akşam keyfi seni bekliyor", "Mısırlar hazırsa başlayalım", "Koltuk seni çağırıyor")),
        NIGHT("gecesi", listOf("Son bir bölüm?", "Işıkları kıs, sesi aç", "Gece daha yeni başlıyor"));
    }

    fun slot(hour: Int): Slot = when (hour) {
        in 5..11 -> Slot.MORNING
        in 12..16 -> Slot.AFTERNOON
        in 17..21 -> Slot.EVENING
        else -> Slot.NIGHT
    }

    class Pick(val app: AppEntry, val tagline: String, val line: String, val weekOpens: Int)

    fun pick(apps: List<AppEntry>, store: Store, now: LocalDateTime): Pick? {
        if (apps.isEmpty()) return null
        val zone = ZoneId.systemDefault()
        val log = store.launchLog().map { (k, t) -> k to Instant.ofEpochMilli(t).atZone(zone).toLocalDateTime() }
        val nowSlot = slot(now.hour)
        val weekend = now.dayOfWeek.isWeekend()
        val scores = HashMap<String, Double>()
        for ((k, t) in log) {
            var s = 0.2
            if (slot(t.hour) == nowSlot) s += 1.0
            if (t.dayOfWeek.isWeekend() == weekend) s += 0.4
            if (t.dayOfWeek == now.dayOfWeek) s += 0.4
            s *= 0.97.pow(Duration.between(t, now).toDays().coerceAtLeast(0).toDouble()) // eski alışkanlıklar söner
            scores[k] = (scores[k] ?: 0.0) + s
        }
        val byKey = apps.associateBy { it.key }
        val best = scores.filterKeys { it in byKey }.maxByOrNull { it.value }?.key
        val app = best?.let { byKey[it] } ?: apps.first()
        val day = dayName(now.dayOfWeek)
        val tagline = if (best != null) "$day ${nowSlot.label} favorin" else "$day ${nowSlot.label}"
        val line = nowSlot.lines[now.dayOfYear % nowSlot.lines.size]
        val weekAgo = now.minusDays(7)
        val opens = log.count { it.first == app.key && it.second.isAfter(weekAgo) }
        return Pick(app, tagline, line, opens)
    }

    private fun DayOfWeek.isWeekend() = this == DayOfWeek.SATURDAY || this == DayOfWeek.SUNDAY

    private fun dayName(d: DayOfWeek) = when (d) {
        DayOfWeek.MONDAY -> "Pazartesi"
        DayOfWeek.TUESDAY -> "Salı"
        DayOfWeek.WEDNESDAY -> "Çarşamba"
        DayOfWeek.THURSDAY -> "Perşembe"
        DayOfWeek.FRIDAY -> "Cuma"
        DayOfWeek.SATURDAY -> "Cumartesi"
        DayOfWeek.SUNDAY -> "Pazar"
    }
}
