package com.sviewoverlay.s5

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

object WeatherRepository {

    private const val CACHE_TTL_MS = 30 * 60 * 1000L // 30 минут
    private val repoExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    data class CachedWeather(
        val tempText: String,
        val weatherCode: Int,
        val sunriseMillis: Long = 0L,
        val sunsetMillis: Long = 0L,
        val updatedAt: Long,
        val fromCache: Boolean
    )

    fun getCachedWeather(context: Context): CachedWeather? {
        val config = SViewConfig.load(context)
        if (config.cachedWeatherTemp.isBlank() || config.cachedWeatherCode < 0) {
            return null
        }
        return CachedWeather(
            tempText = config.cachedWeatherTemp,
            weatherCode = config.cachedWeatherCode,
            sunriseMillis = config.cachedSunriseMillis,
            sunsetMillis = config.cachedSunsetMillis,
            updatedAt = config.cachedWeatherUpdatedAt,
            fromCache = true
        )
    }

    fun refreshWeather(
        context: Context,
        force: Boolean = false,
        onResult: (CachedWeather?) -> Unit
    ) {
        val appContext = context.applicationContext
        repoExecutor.execute {
            val config = SViewConfig.load(appContext)
            val now = System.currentTimeMillis()
            val hasValidCache = config.cachedWeatherTemp.isNotBlank() && config.cachedWeatherCode >= 0
            val cacheFresh = hasValidCache && (now - config.cachedWeatherUpdatedAt) in 0 until CACHE_TTL_MS

            if (!force && cacheFresh) {
                val cached = CachedWeather(
                    tempText = config.cachedWeatherTemp,
                    weatherCode = config.cachedWeatherCode,
                    sunriseMillis = config.cachedSunriseMillis,
                    sunsetMillis = config.cachedSunsetMillis,
                    updatedAt = config.cachedWeatherUpdatedAt,
                    fromCache = true
                )
                mainHandler.post { onResult(cached) }
                return@execute
            }

            WeatherClient.fetchCurrentWeather(
                lat = config.weatherLat,
                lon = config.weatherLon,
                unit = config.weatherTempUnit
            ) { result ->
                repoExecutor.execute {
                    if (result != null) {
                        val formattedTemp = formatTempWithUnit(
                            rawLabel = result.tempLabel,
                            unit = config.weatherTempUnit
                        )
                        val latestConfig = SViewConfig.load(appContext).apply {
                            cachedWeatherTemp = formattedTemp
                            cachedWeatherCode = result.weatherCode
                            cachedSunriseMillis = result.sunriseMillis
                            cachedSunsetMillis = result.sunsetMillis
                            cachedWeatherUpdatedAt = now
                        }
                        latestConfig.save(appContext)

                        val fresh = CachedWeather(
                            tempText = formattedTemp,
                            weatherCode = result.weatherCode,
                            sunriseMillis = result.sunriseMillis,
                            sunsetMillis = result.sunsetMillis,
                            updatedAt = now,
                            fromCache = false
                        )
                        mainHandler.post { onResult(fresh) }
                    } else {
                        val fallback = if (hasValidCache) {
                            CachedWeather(
                                tempText = config.cachedWeatherTemp,
                                weatherCode = config.cachedWeatherCode,
                                sunriseMillis = config.cachedSunriseMillis,
                                sunsetMillis = config.cachedSunsetMillis,
                                updatedAt = config.cachedWeatherUpdatedAt,
                                fromCache = true
                            )
                        } else {
                            null
                        }
                        mainHandler.post { onResult(fallback) }
                    }
                }
            }
        }
    }

    private fun formatTempWithUnit(rawLabel: String, unit: String): String {
        val clean = rawLabel.trim()
        if (clean.isEmpty()) return clean
        val suffix = if (unit.equals("F", ignoreCase = true)) "F" else "C"
        if (clean.endsWith("°C", ignoreCase = true) || clean.endsWith("°F", ignoreCase = true)) {
            return clean.dropLast(1) + suffix
        }
        return if (clean.endsWith("°")) "$clean$suffix" else "$clean°$suffix"
    }
}