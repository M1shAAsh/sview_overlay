package com.sviewoverlay.s5

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.math.roundToInt

object WeatherClient {
    private val executor = Executors.newSingleThreadExecutor()

    data class GeoResult(
        val name: String,
        val lat: Double,
        val lon: Double
    )

    data class WeatherResult(
        val tempLabel: String,
        val weatherCode: Int
    )

    private fun getJson(urlString: String): JSONObject? {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("User-Agent", "SViewOverlay/1.0")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body)
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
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

            Handler(Looper.getMainLooper()).post {
                onResult(parsed)
            }
        }
    }

    fun fetchCurrentWeather(
        lat: Double,
        lon: Double,
        unit: String,
        onResult: (WeatherResult?) -> Unit
    ) {
        executor.execute {
            val unitParam = if (unit.equals("F", ignoreCase = true)) "&temperature_unit=fahrenheit" else ""
            val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current_weather=true$unitParam"
            val json = getJson(url)
            val current = json?.optJSONObject("current_weather")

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

            Handler(Looper.getMainLooper()).post {
                onResult(result)
            }
        }
    }
}