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
                        val latestConfig = SViewConfig.load(appContext).apply {
                            cachedWeatherTemp = result.tempLabel
                            cachedWeatherCode = result.weatherCode
                            cachedWeatherUpdatedAt = now
                        }
                        latestConfig.save(appContext)

                        val fresh = CachedWeather(
                            tempText = result.tempLabel,
                            weatherCode = result.weatherCode,
                            updatedAt = now,
                            fromCache = false
                        )
                        mainHandler.post { onResult(fresh) }
                    } else {
                        val fallback = if (hasValidCache) {
                            CachedWeather(
                                tempText = config.cachedWeatherTemp,
                                weatherCode = config.cachedWeatherCode,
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
}