package com.salon.tv.data

import java.time.LocalDate
import kotlin.math.roundToInt

data class Day(val date: LocalDate, val code: Int, val max: Int, val min: Int, val rainChance: Int)

data class Weather(
    val place: String,
    val temp: Int,
    val feels: Int,
    val code: Int,
    val isDay: Boolean,
    val wind: Int,
    val days: List<Day>,
)

/** Open-Meteo: ücretsiz, anahtar gerektirmez. */
object WeatherRepo {
    suspend fun load(store: Store): Weather {
        val geo = store.geo ?: geocode(store.city).also { store.geo = it }
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${geo.lat}&longitude=${geo.lon}" +
            "&current=temperature_2m,apparent_temperature,weather_code,is_day,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=4"
        val o = Net.json(url)
        val cur = o.getJSONObject("current")
        val d = o.getJSONObject("daily")
        val times = d.getJSONArray("time")
        val days = List(times.length()) { i ->
            Day(
                date = LocalDate.parse(times.getString(i)),
                code = d.getJSONArray("weather_code").optInt(i),
                max = d.getJSONArray("temperature_2m_max").optDouble(i).roundToInt(),
                min = d.getJSONArray("temperature_2m_min").optDouble(i).roundToInt(),
                rainChance = d.getJSONArray("precipitation_probability_max").optInt(i, 0),
            )
        }
        return Weather(
            place = geo.name,
            temp = cur.getDouble("temperature_2m").roundToInt(),
            feels = cur.getDouble("apparent_temperature").roundToInt(),
            code = cur.getInt("weather_code"),
            isDay = cur.optInt("is_day", 1) == 1,
            wind = cur.optDouble("wind_speed_10m", 0.0).roundToInt(),
            days = days,
        )
    }

    private suspend fun geocode(city: String): Geo {
        val o = Net.json("https://geocoding-api.open-meteo.com/v1/search?count=1&language=tr&name=${Net.enc(city)}")
        val r = o.optJSONArray("results")?.optJSONObject(0) ?: error("Şehir bulunamadı: $city")
        return Geo(r.getString("name"), r.getDouble("latitude"), r.getDouble("longitude"))
    }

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
}
