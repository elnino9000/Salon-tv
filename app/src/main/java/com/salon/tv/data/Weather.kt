package com.salon.tv.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

data class Day(val date: LocalDate, val code: Int, val max: Int, val min: Int, val rainChance: Int)
data class Hour(val time: LocalDateTime, val temp: Int, val code: Int, val rainChance: Int)

data class Weather(
    val place: String,
    val temp: Int,
    val feels: Int,
    val code: Int,
    val isDay: Boolean,
    val wind: Int,
    val humidity: Int,
    val hours: List<Hour>,
    val days: List<Day>,
    val fetchedAt: Long,
)

enum class Precip { NONE, RAIN, SNOW }

/** Open-Meteo: ücretsiz, anahtar gerektirmez, 15 dakikada bir güncellenen model verisi. */
object WeatherRepo {
    suspend fun load(store: Store): Weather {
        val geo = store.geo ?: geocode(store.city).also { store.geo = it }
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${geo.lat}&longitude=${geo.lon}" +
            "&current=temperature_2m,apparent_temperature,weather_code,is_day,wind_speed_10m,relative_humidity_2m" +
            "&hourly=temperature_2m,weather_code,precipitation_probability&forecast_hours=13" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=4"
        val o = Net.json(url)
        val cur = o.getJSONObject("current")
        val d = o.getJSONObject("daily")
        val dt = d.getJSONArray("time")
        val h = o.getJSONObject("hourly")
        val ht = h.getJSONArray("time")
        return Weather(
            place = geo.name,
            temp = cur.getDouble("temperature_2m").roundToInt(),
            feels = cur.getDouble("apparent_temperature").roundToInt(),
            code = cur.getInt("weather_code"),
            isDay = cur.optInt("is_day", 1) == 1,
            wind = cur.optDouble("wind_speed_10m", 0.0).roundToInt(),
            humidity = cur.optInt("relative_humidity_2m", 0),
            hours = List(ht.length()) { i ->
                Hour(
                    LocalDateTime.parse(ht.getString(i)),
                    h.getJSONArray("temperature_2m").optDouble(i).roundToInt(),
                    h.getJSONArray("weather_code").optInt(i),
                    h.getJSONArray("precipitation_probability").optInt(i, 0),
                )
            },
            days = List(dt.length()) { i ->
                Day(
                    LocalDate.parse(dt.getString(i)),
                    d.getJSONArray("weather_code").optInt(i),
                    d.getJSONArray("temperature_2m_max").optDouble(i).roundToInt(),
                    d.getJSONArray("temperature_2m_min").optDouble(i).roundToInt(),
                    d.getJSONArray("precipitation_probability_max").optInt(i, 0),
                )
            },
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private suspend fun geocode(city: String): Geo {
        val o = Net.json("https://geocoding-api.open-meteo.com/v1/search?count=1&language=tr&name=${Net.enc(city)}")
        val r = o.optJSONArray("results")?.optJSONObject(0) ?: error("Şehir bulunamadı: $city")
        return Geo(r.getString("name"), r.getDouble("latitude"), r.getDouble("longitude"))
    }

    fun precip(code: Int): Precip = when (code) {
        in 51..67, in 80..82, in 95..99 -> Precip.RAIN
        in 71..77, 85, 86 -> Precip.SNOW
        else -> Precip.NONE
    }

    /** Önümüzdeki saatlerde ilk yağış ihtimali yüksek saat (≥ %50). */
    fun nextRain(w: Weather, now: LocalDateTime): Hour? =
        w.hours.firstOrNull { it.time.isAfter(now.minusHours(1)) && it.rainChance >= 50 }

    /** WMO hava kodu → (simge, Türkçe açıklama) */
    fun describe(code: Int, isDay: Boolean = true): Pair<String, String> = when (code) {
        0 -> (if (isDay) "☀️" else "🌙") to "Açık"
        1 -> (if (isDay) "🌤️" else "🌙") to "Az bulutlu"
        2 -> "⛅" to "Parçalı bulutlu"
        3 -> "☁️" to "Kapalı"
        45, 48 -> "🌫️" to "Sisli"
        51, 53, 55, 56, 57 -> "🌦️" to "Çiseleme"
        61, 63, 66 -> "🌧️" to "Yağmurlu"
        65, 67 -> "🌧️" to "Kuvvetli yağmur"
        71, 73, 77 -> "🌨️" to "Karlı"
        75 -> "❄️" to "Yoğun kar"
        80, 81 -> "🌦️" to "Sağanak"
        82 -> "⛈️" to "Kuvvetli sağanak"
        85, 86 -> "🌨️" to "Kar sağanağı"
        95, 96, 99 -> "⛈️" to "Gök gürültülü"
        else -> "🌡️" to "—"
    }

    // --- Önbellek: açılışta son veri anında görünsün diye ---

    fun toJson(w: Weather): String = JSONObject()
        .put("place", w.place).put("temp", w.temp).put("feels", w.feels).put("code", w.code)
        .put("isDay", w.isDay).put("wind", w.wind).put("hum", w.humidity).put("at", w.fetchedAt)
        .put("hours", JSONArray(w.hours.map { JSONArray(listOf(it.time.toString(), it.temp, it.code, it.rainChance)) }))
        .put("days", JSONArray(w.days.map { JSONArray(listOf(it.date.toString(), it.code, it.max, it.min, it.rainChance)) }))
        .toString()

    fun fromJson(s: String): Weather? = runCatching {
        val o = JSONObject(s)
        val hs = o.getJSONArray("hours")
        val ds = o.getJSONArray("days")
        Weather(
            o.getString("place"), o.getInt("temp"), o.getInt("feels"), o.getInt("code"), o.getBoolean("isDay"),
            o.getInt("wind"), o.optInt("hum"),
            List(hs.length()) { i ->
                val a = hs.getJSONArray(i); Hour(LocalDateTime.parse(a.getString(0)), a.getInt(1), a.getInt(2), a.getInt(3))
            },
            List(ds.length()) { i ->
                val a = ds.getJSONArray(i); Day(LocalDate.parse(a.getString(0)), a.getInt(1), a.getInt(2), a.getInt(3), a.getInt(4))
            },
            o.getLong("at"),
        )
    }.getOrNull()
}
