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
    val fetchedAtMs: Long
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
                "&current=temperature_2m,weather_code,is_day" +
                "&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset&timezone=auto&forecast_days=1"
            val body = httpGet(url)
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
        return WeatherNow(
            place = place,
            tempC = cur.getDouble("temperature_2m"),
            code = cur.optInt("weather_code", -1),
            isDay = cur.optInt("is_day", 1) == 1,
            highC = first("temperature_2m_max").getDouble(0),
            lowC = first("temperature_2m_min").getDouble(0),
            sunrise = first("sunrise").getString(0).substringAfter('T'),
            sunset = first("sunset").getString(0).substringAfter('T'),
            fetchedAtMs = at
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
