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

fun imdb(v: Double): String = "%.1f".format(TR, v)
