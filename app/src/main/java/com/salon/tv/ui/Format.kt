package com.salon.tv.ui

import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

val TR: Locale = Locale.forLanguageTag("tr-TR")

fun price(v: Double): String {
    if (v.isNaN()) return "—"
    val digits = when {
        abs(v) >= 1_000 -> 0
        abs(v) >= 10 -> 2
        else -> 4
    }
    return NumberFormat.getNumberInstance(TR).apply {
        minimumFractionDigits = digits
        maximumFractionDigits = digits
    }.format(v)
}

fun percent(v: Double): String {
    val s = NumberFormat.getNumberInstance(TR).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(abs(v))
    return (if (v >= 0) "+%" else "−%") + s
}

fun clock(t: LocalDateTime, use24h: Boolean): String =
    t.format(DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm", TR))

fun longDate(t: LocalDateTime): String =
    t.format(DateTimeFormatter.ofPattern("d MMMM EEEE", TR))

fun dayName(d: LocalDate, today: LocalDate): String = when (d) {
    today -> "Bugün"
    today.plusDays(1) -> "Yarın"
    else -> d.format(DateTimeFormatter.ofPattern("EEEE", TR))
}

fun greeting(hour: Int, name: String): String {
    val g = when (hour) {
        in 5..11 -> "Günaydın"
        in 12..17 -> "İyi günler"
        in 18..22 -> "İyi akşamlar"
        else -> "İyi geceler"
    }
    return if (name.isBlank()) g else "$g, $name"
}

fun ago(t: java.time.OffsetDateTime): String {
    val d = java.time.Duration.between(t, java.time.OffsetDateTime.now())
    return when {
        d.toMinutes() < 60 -> "${d.toMinutes().coerceAtLeast(1)} dk önce"
        d.toHours() < 24 -> "${d.toHours()} saat önce"
        d.toDays() < 7 -> "${d.toDays()} gün önce"
        d.toDays() < 30 -> "${d.toDays() / 7} hafta önce"
        else -> "${d.toDays() / 30} ay önce"
    }
}

fun views(n: Long): String = when {
    n >= 1_000_000 -> "%.1f Mn görüntüleme".format(TR, n / 1_000_000.0)
    n >= 1_000 -> "${n / 1_000} B görüntüleme"
    n > 0 -> "$n görüntüleme"
    else -> ""
}

/**
 * BÜYÜK HARFLE YAZILMIŞ BAŞLIKLARI ("PANİK ARTIYOR! ÜST ÜSTE…") cümle düzenine çevirir: "Panik artıyor! Üst üste…".
 * Çoğunluğu küçük harf olan başlıklara dokunmaz.
 */
fun calmTitle(s: String): String {
    val letters = s.filter { it.isLetter() }
    if (letters.length < 8 || letters.count { it.isUpperCase() } < letters.length * 0.6) return s.trim()
    val lower = s.lowercase(TR)
    val sb = StringBuilder(lower.length)
    var capNext = true
    for (c in lower) {
        if (capNext && c.isLetter()) { sb.append(c.toString().uppercase(TR)); capNext = false } else sb.append(c)
        if (c == '.' || c == '!' || c == '?' || c == '|' || c == ':') capNext = true
    }
    return sb.toString().replace(Regex("\\s+"), " ").trim()
}

fun imdb(v: Double): String = "%.1f".format(TR, v)
