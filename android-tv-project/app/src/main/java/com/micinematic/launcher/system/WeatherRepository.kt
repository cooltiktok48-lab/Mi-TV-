package com.micinematic.launcher.system

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale

/** Current weather for the place the user picked. Values come straight from Open-Meteo. */
data class WeatherNow(
    val place: String,
    val tempC: Double,
    val code: Int,
    val isDay: Boolean,
    val highC: Double,
    val lowC: Double,
    /** Local wall-clock times at the place, e.g. "06:34". */
    val sunrise: String,
    val sunset: String,
    val fetchedAtMs: Long,
    val feelsC: Double? = null,
    val humidity: Int? = null,
    val windKmh: Double? = null,
    val rainChance: Int? = null,
    val uvMax: Double? = null,
    val aqi: Int? = null,
    val hourly: List<HourPoint> = emptyList(),
    val daily: List<DayPoint> = emptyList()
) {
    fun temp(fahrenheit: Boolean): String = fmt(tempC, fahrenheit)
    fun high(fahrenheit: Boolean): String = fmt(highC, fahrenheit)
    fun low(fahrenheit: Boolean): String = fmt(lowC, fahrenheit)

    private fun fmt(c: Double, f: Boolean): String =
        if (f) "${Math.round(c * 9.0 / 5.0 + 32.0)}°" else "${Math.round(c)}°"

    /** WMO weather code in plain words. */
    val summary: String
        get() = when (code) {
            0 -> if (isDay) "Sunny" else "Clear"
            1 -> if (isDay) "Mostly Sunny" else "Mostly Clear"
            2 -> "Partly Cloudy"
            3 -> "Cloudy"
            45, 48 -> "Foggy"
            51, 53, 55, 56, 57 -> "Drizzle"
            61, 63, 66, 80, 81 -> "Rain"
            65, 67, 82 -> "Heavy Rain"
            71, 73, 75, 77, 85, 86 -> "Snow"
            95, 96, 99 -> "Thunderstorm"
            else -> "—"
        }

    /** 12-hour versions of the sun times, e.g. "6:34 AM". */
    fun sunrise12(): String = to12(sunrise)
    fun sunset12(): String = to12(sunset)

    private fun to12(hhmm: String): String = runCatching {
        val d = SimpleDateFormat("HH:mm", Locale.US).parse(hhmm)!!
        SimpleDateFormat("h:mm a", Locale.US).format(d)
    }.getOrDefault(hhmm)
}

/** One hour of the forecast; [hour] is a 12-hour label like "4 PM" (or "Now"). */
data class HourPoint(val hour: String, val tempC: Double, val code: Int, val isDay: Boolean, val rain: Int)

/** One day of the forecast; [day] is "Today" or a short weekday. */
data class DayPoint(val day: String, val code: Int, val minC: Double, val maxC: Double, val rain: Int)

fun fmtTemp(c: Double, f: Boolean): String = if (f) "${Math.round(c * 9.0 / 5.0 + 32.0)}°" else "${Math.round(c)}°"

data class PlaceResult(val name: String, val detail: String, val lat: Double, val lon: Double)

/**
 * Free weather from Open-Meteo (no account or key needed). Nothing is fetched until the user
 * chooses a place in Settings > Status Bar & Weather; with no internet the last reading stays.
 */
class WeatherRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("weather_cache", Context.MODE_PRIVATE)

    fun cached(lat: Double, lon: Double): WeatherNow? {
        val raw = prefs.getString(cacheKey(lat, lon), null) ?: return null
        return runCatching { parseForecast(JSONObject(raw), prefs.getString("place", "") ?: "", prefs.getLong("at", 0L)) }.getOrNull()
    }

    suspend fun fetch(place: String, lat: Double, lon: Double): Result<WeatherNow> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code,is_day,apparent_temperature,relative_humidity_2m,wind_speed_10m" +
                "&hourly=temperature_2m,weather_code,is_day,precipitation_probability" +
                "&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset,weather_code,precipitation_probability_max,uv_index_max" +
                "&timezone=auto&forecast_days=6"
            var body = httpGet(url)
            // Air quality is a separate free Open-Meteo service; the card works without it.
            runCatching {
                val aq = JSONObject(httpGet("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon&current=us_aqi"))
                val v = aq.optJSONObject("current")?.optInt("us_aqi", -1) ?: -1
                if (v >= 0) body = JSONObject(body).put("x_aqi", v).toString()
            }
            val now = System.currentTimeMillis()
            val parsed = parseForecast(JSONObject(body), place, now)
            prefs.edit().putString(cacheKey(lat, lon), body).putString("place", place).putLong("at", now).apply()
            parsed
        }
    }

    suspend fun searchPlaces(query: String): Result<List<PlaceResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val q = URLEncoder.encode(query.trim(), "UTF-8")
            val body = httpGet("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=8&language=en&format=json")
            val arr = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList()
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val detail = listOf(o.optString("admin1"), o.optString("country")).filter { it.isNotBlank() }.joinToString(", ")
                PlaceResult(o.getString("name"), detail, o.getDouble("latitude"), o.getDouble("longitude"))
            }
        }
    }

    private fun parseForecast(o: JSONObject, place: String, at: Long): WeatherNow {
        val cur = o.getJSONObject("current")
        val daily = o.getJSONObject("daily")
        fun first(name: String) = daily.getJSONArray(name)
        val days = mutableListOf<DayPoint>()
        val dTimes = daily.optJSONArray("time")
        val dCodes = daily.optJSONArray("weather_code")
        val dRain = daily.optJSONArray("precipitation_probability_max")
        if (dTimes != null && dCodes != null) {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outFmt = SimpleDateFormat("EEE", Locale.US)
            for (i in 0 until dTimes.length()) {
                val label = if (i == 0) "Today" else runCatching { outFmt.format(inFmt.parse(dTimes.getString(i))!!) }.getOrDefault("")
                days += DayPoint(label, dCodes.optInt(i, -1), first("temperature_2m_min").optDouble(i), first("temperature_2m_max").optDouble(i), dRain?.optInt(i, 0) ?: 0)
            }
        }
        val hours = mutableListOf<HourPoint>()
        o.optJSONObject("hourly")?.let { h ->
            val times = h.optJSONArray("time")
            val curTime = cur.optString("time")
            if (times != null) {
                var start = 0
                for (i in 0 until times.length()) if (times.getString(i) <= curTime) start = i
                val hhFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
                val outFmt = SimpleDateFormat("h a", Locale.US)
                for (i in start until minOf(times.length(), start + 12)) {
                    val label = if (i == start) "Now" else runCatching { outFmt.format(hhFmt.parse(times.getString(i))!!) }.getOrDefault("")
                    hours += HourPoint(
                        label,
                        h.getJSONArray("temperature_2m").optDouble(i),
                        h.getJSONArray("weather_code").optInt(i, -1),
                        h.optJSONArray("is_day")?.optInt(i, 1) == 1,
                        h.optJSONArray("precipitation_probability")?.optInt(i, 0) ?: 0
                    )
                }
            }
        }
        return WeatherNow(
            place = place,
            tempC = cur.getDouble("temperature_2m"),
            code = cur.optInt("weather_code", -1),
            isDay = cur.optInt("is_day", 1) == 1,
            highC = first("temperature_2m_max").getDouble(0),
            lowC = first("temperature_2m_min").getDouble(0),
            sunrise = first("sunrise").getString(0).substringAfter('T'),
            sunset = first("sunset").getString(0).substringAfter('T'),
            fetchedAtMs = at,
            feelsC = if (cur.has("apparent_temperature")) cur.optDouble("apparent_temperature") else null,
            humidity = if (cur.has("relative_humidity_2m")) cur.optInt("relative_humidity_2m") else null,
            windKmh = if (cur.has("wind_speed_10m")) cur.optDouble("wind_speed_10m") else null,
            rainChance = daily.optJSONArray("precipitation_probability_max")?.optInt(0),
            uvMax = daily.optJSONArray("uv_index_max")?.optDouble(0),
            aqi = if (o.has("x_aqi")) o.optInt("x_aqi") else null,
            hourly = hours,
            daily = days
        )
    }

    private fun cacheKey(lat: Double, lon: Double) = "f_" + String.format(Locale.US, "%.2f_%.2f", lat, lon)

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.setRequestProperty("User-Agent", "MiCinematicLauncher/4.5 (Android TV)")
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
