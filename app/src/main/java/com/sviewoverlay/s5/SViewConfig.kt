package com.sviewoverlay.s5

import android.content.Context
import org.json.JSONObject
import java.io.File

// Значения конфигурации.
data class SViewConfig(
    var widthDp: Int = 350,
    var heightDp: Int = 315,
    var marginTopDp: Int = 0,
    var marginStartDp: Int = 0,
    var clockSizeSp: Float = 76f,
    var textColor: String = "#FFFFFFFF",
    var fontKey: String = "sans-serif-light",
    var wallpaperKey: String = "wall_1",
    var hallEventPath: String = "/dev/input/event14",
    var weatherCityName: String = "",
    var weatherLat: Double = 55.7558,
    var weatherLon: Double = 37.6173,
    var weatherUseManualCords: Boolean = false,
    var weatherTempUnit: String = "C",
    var cachedWeatherTemp: String = "",
    var cachedWeatherCode: Int = -1,
    var cachedWeatherUpdatedAt: Long = 0L,
    var cachedSunriseMillis: Long = 0L,
    var cachedSunsetMillis: Long = 0L
) {
    companion object {
        private const val USER_FILE_NAME = "config.json"
        private const val ASSET_DEFAULT_NAME = "default_config.json"

        // Возвращает открытую папку у пользователя
        private fun getConfigDir(context: Context): File {
            return context.getExternalFilesDir(null) ?: context.filesDir
        }

        // Загрузка конфига.
        fun load(context: Context): SViewConfig {
            val userFile = File(getConfigDir(context), USER_FILE_NAME)

            // Получение конфига из assets.
            if (!userFile.exists() || userFile.length() == 0L) {
                restoreDefaultFromAssets(context, userFile)
            }

            // 2. Пытаемся прочитать JSON. Если файл поврежден (ошибка синтаксиса) — восстанавливаем
            return try {
                val jsonString = userFile.readText()
                parseJson(jsonString)
            } catch (e: Exception) {
                restoreDefaultFromAssets(context, userFile)
                try {
                    parseJson(userFile.readText())
                } catch (fallbackEx: Exception) {
                    // Крайний резерв в памяти, если даже assets недоступен
                    SViewConfig()
                }
            }
        }

        // Копирование стокового конфига в память
        private fun restoreDefaultFromAssets(context: Context, targetFile: File) {
            try {
                context.assets.open(ASSET_DEFAULT_NAME).use { input ->
                    targetFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Превращение текста JSON в объект SViewConfig
        private fun parseJson(jsonStr: String): SViewConfig {
            val json = JSONObject(jsonStr)
            return SViewConfig(
                widthDp = json.optInt("width_dp", 350),
                heightDp = json.optInt("height_dp", 315),
                marginTopDp = json.optInt("margin_top_dp", 0),
                marginStartDp = json.optInt("margin_start_dp", 0),
                clockSizeSp = json.optDouble("clock_size_sp", 76.0).toFloat(),
                textColor = json.optString("text_color", "#FFFFFFFF"),
                fontKey = json.optString("font_key", "sans-serif-light"),
                wallpaperKey = json.optString("wallpaper_key", "wall_1"),
                hallEventPath = json.optString("hall_event_path", "/dev/input/event14"),
                weatherCityName = json.optString("weather_city_name", ""),
                weatherLat = json.optDouble("weather_lat", 55.7558),
                weatherLon = json.optDouble("weather_lon", 37.6173),
                weatherUseManualCords = json.optBoolean("weather_use_manual_cords", false),
                weatherTempUnit = json.optString("weather_temp_unit", "C"),
                cachedWeatherTemp = json.optString("cached_weather_temp", ""),
                cachedWeatherCode = json.optInt("cached_weather_code", -1),
                cachedWeatherUpdatedAt = json.optLong("cached_weather_updated_at", 0L),
                cachedSunriseMillis = json.optLong("cached_sunrise_millis", 0L),
                cachedSunsetMillis = json.optLong("cached_sunset_millis", 0L)
            )
        }
    }

    // Сохранение переменных в конфиг
    fun save(context: Context) {
        val json = JSONObject().apply {
            put("width_dp", widthDp)
            put("height_dp", heightDp)
            put("margin_top_dp", marginTopDp)
            put("margin_start_dp", marginStartDp)
            put("clock_size_sp", clockSizeSp.toDouble())
            put("text_color", textColor)
            put("font_key", fontKey)
            put("wallpaper_key", wallpaperKey)
            put("hall_event_path", hallEventPath)
            put("weather_city_name", weatherCityName)
            put("weather_lat", weatherLat)
            put("weather_lon", weatherLon)
            put("weather_use_manual_cords", weatherUseManualCords)
            put("weather_temp_unit", weatherTempUnit)
            put("cached_weather_temp", cachedWeatherTemp)
            put("cached_weather_code", cachedWeatherCode)
            put("cached_weather_updated_at", cachedWeatherUpdatedAt)
            put("cached_sunrise_millis", cachedSunriseMillis)
            put("cached_sunset_millis", cachedSunsetMillis)
        }
        val userFile = File(getConfigDir(context), USER_FILE_NAME)
        userFile.writeText(json.toString(4))
    }
}