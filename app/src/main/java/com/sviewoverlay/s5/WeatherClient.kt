package com.sviewoverlay.s5

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object WeatherClient {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    data class GeoResult(
        val name: String,
        val lat: Double,
        val lon: Double
    )

    data class WeatherResult(
        val tempLabel: String,
        val weatherCode: Int,
        val sunriseMillis: Long = 0L,
        val sunsetMillis: Long = 0L
    )

    private fun getJson(urlString: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", "SViewOverlay/1.0")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun searchCity(query: String, onResult: (GeoResult?) -> Unit) {
        executor.execute {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&format=json"
            val json = getJson(url)
            val results = json?.optJSONArray("results")
            val first = if (results != null && results.length() > 0) results.optJSONObject(0) else null

            val parsed = if (first != null && first.has("latitude") && first.has("longitude")) {
                val cityTitle = first.optString("name").ifBlank { query.trim() }
                val country = first.optString("country_code")
                val label = if (country.isNotBlank()) "$cityTitle ($country)" else cityTitle
                GeoResult(
                    name = label,
                    lat = first.getDouble("latitude"),
                    lon = first.getDouble("longitude")
                )
            } else {
                null
            }

            mainHandler.post { onResult(parsed) }
        }
    }

    private fun parseIsoLocalMillis(isoString: String): Long {
        if (isoString.isBlank()) return 0L
        val patterns = listOf("yyyy-MM-dd'T'HH:mm", "yyyy-MM-dd'T'HH:mm:ss")
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getDefault()
                }
                val date = sdf.parse(isoString)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    fun fetchCurrentWeather(
        lat: Double,
        lon: Double,
        unit: String,
        onResult: (WeatherResult?) -> Unit
    ) {
        executor.execute {
            val unitParam = if (unit.equals("F", ignoreCase = true)) "&temperature_unit=fahrenheit" else ""
            val url =
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current_weather=true&daily=sunrise,sunset&timezone=auto$unitParam"
            val json = getJson(url)
            val current = json?.optJSONObject("current_weather")
            val daily = json?.optJSONObject("daily")

            val sunrises = daily?.optJSONArray("sunrise")
            val sunsets = daily?.optJSONArray("sunset")
            val sunriseMillis = parseIsoLocalMillis(sunrises?.optString(0).orEmpty())
            val sunsetMillis = parseIsoLocalMillis(sunsets?.optString(0).orEmpty())

            val result = if (current != null && current.has("temperature")) {
                val rawTemp = current.getDouble("temperature").roundToInt()
                val code = current.optInt("weathercode", 0)
                val sign = if (rawTemp > 0) "+" else ""
                WeatherResult(
                    tempLabel = "$sign$rawTemp°",
                    weatherCode = code
                )
            } else {
                null
            }

            mainHandler.post { onResult(result) }
        }
    }
}