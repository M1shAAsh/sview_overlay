package com.sviewoverlay.s5

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.graphics.toColorInt
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {

    private val pickWallpaperReq = 1001
    private val pickFontReq = 1002

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        when (intent?.action) {
            "ACTION_PICK_WALLPAPER" -> {
                openWallpaperPicker()
                return
            }
            "ACTION_PICK_FONT" -> {
                openFontPicker()
                return
            }
        }

        startSViewService()

        val density = resources.displayMetrics.density
        val pad = (20 * density).toInt()

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor("#121212".toColorInt())
            setPadding(pad, pad * 2, pad, pad)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val titleView = TextView(this).apply {
            text = getString(R.string.sview_menu)
            textSize = 20f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (16 * density).toInt())
        }

        fun makeActionButton(label: String, onClick: () -> Unit): Button {
            return Button(this).apply {
                text = label
                setTextColor(Color.WHITE)
                setBackgroundColor("#2A2A2A".toColorInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (12 * density).toInt()
                }
                setOnClickListener { onClick() }
            }
        }

        val btnRestartService = makeActionButton(getString(R.string.sview_restart_service)) {
            stopService(Intent(this, SViewService::class.java))
            startSViewService()
        }

        val btnPickWallpaper = makeActionButton(getString(R.string.sview_choose_wallpaper)) {
            openWallpaperPicker()
        }

        val btnPickFont = makeActionButton(getString(R.string.sview_add_custom_font)) {
            openFontPicker()
        }

        val btnSetHall = makeActionButton(getString(R.string.menu_hall)) {
            showHallSensorDialog()
        }
        val btnSetWeather = makeActionButton(getString(R.string.weather_settings)) {
            showWeatherSettingsDialog()
        }

        rootLayout.addView(titleView)
        rootLayout.addView(btnRestartService)
        rootLayout.addView(btnPickWallpaper)
        rootLayout.addView(btnPickFont)
        rootLayout.addView(btnSetHall)
        rootLayout.addView(btnSetWeather)

        setContentView(rootLayout)
    }
    private fun showHallSensorDialog() {
        val config = SViewConfig.load(this)
        val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
        val mainHandler = Handler(Looper.getMainLooper())

        var paths = emptyList<String>()
        var selectedIndex = -1

        val adapter = android.widget.ArrayAdapter(
            this,
            android.R.layout.simple_list_item_single_choice,
            mutableListOf(getString(R.string.menu_getevent_get))
        )
import java.io.FileOutputStream

        val listView = android.widget.ListView(this).apply {
            choiceMode = android.widget.ListView.CHOICE_MODE_SINGLE
            this.adapter = adapter
            setOnItemClickListener { _, _, position, _ ->
                selectedIndex = position
            }
        }
class MainActivity : Activity() {

        fun reloadDevices() {
            adapter.clear()
            adapter.add(getString(R.string.menu_getevent_get))
            selectedIndex = -1
            executor.execute {
                val loaded = mutableListOf<String>()
                var proc: Process? = null
                try {
                    proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "getevent -p 2>/dev/null"))
                    var currentPath: String? = null
                    var currentName = "unknown"
                    var hasSw = false

                    fun flush() {
                        val p = currentPath
                        if (p != null) {
                            val mark = if (hasSw) " [0005]" else ""
                            loaded.add("$p • $currentName$mark")
                        }
                        currentPath = null
                        currentName = "unknown"
                        hasSw = false
                    }

                    proc.inputStream.bufferedReader().useLines { lines ->
                        for (raw in lines) {
                            val line = raw.trim()
                            if (line.startsWith("add device ") && line.contains("/dev/input/event")) {
                                flush()
                                currentPath = line.substringAfter("/dev/input/event")
                                    .takeWhile { it.isDigit() }
                                    .let { "/dev/input/event$it" }
                            } else if (line.startsWith("name:")) {
                                currentName = line.substringAfter("name:").trim().trim('"')
                            } else if (line.startsWith("0005") || line.contains("SW  (0005)")) {
                                hasSw = true
                            } else if (line.isEmpty()) {
                                flush()
                            }
                        }
                        flush()
                    }
                    proc.waitFor()
                } catch (_: Exception) {
                } finally {
                    try {
                        proc?.destroy()
                    } catch (_: Exception) {
                    }
                }

                mainHandler.post {
                    paths = loaded
                    adapter.clear()
                    if (paths.isEmpty()) {
                        adapter.add(getString(R.string.menu_getevent_no_paths))
                    } else {
                        adapter.addAll(paths)
                        val idx = paths.indexOfFirst { it.startsWith(config.hallEventPath) }
                        if (idx >= 0) {
                            selectedIndex = idx
                            listView.setItemChecked(idx, true)
                        }
                    }
                }
            }
        }

        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.menu_hall))
            .setView(listView)
            .setPositiveButton(getString(R.string.menu_save)) { _, _ ->
                if (selectedIndex in paths.indices) {
                    val rawItem = paths[selectedIndex]
                    val chosenPath = rawItem.substringBefore(" •").trim()
                    if (chosenPath.startsWith("/dev/input/event")) {
                        val updated = SViewConfig.load(this).apply {
                            hallEventPath = chosenPath
                        }
                        updated.save(this)
                        notifyHallSensorReload()
                    }
                }
            }
            .setNeutralButton(getString(R.string.menu_update), null)
            .setNegativeButton(getString(R.string.menu_cancel)) { _, _ -> executor.shutdown() }
            .setOnDismissListener { executor.shutdown() }
            .create()

        dialog.setOnShowListener {
            val buttons = listOf(
                dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE),
                dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL),
                dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE)
            )

            val horizPad = (8 * resources.displayMetrics.density).toInt()
            buttons.forEach { btn ->
                btn?.apply {
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    minWidth = 0
                    minimumWidth = 0
                    setPadding(horizPad, paddingTop, horizPad, paddingBottom)
                }
            }

            dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener {
                reloadDevices()
            }
            reloadDevices()
        }

        dialog.show()
    }

    private fun notifyHallSensorReload() {
        val intent = Intent(this, SViewService::class.java).apply {
            action = "ACTION_RELOAD_HALL_SENSOR"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private data class CitySuggestion(
        val name: String,
        val label: String,
        val lat: Double,
        val lon: Double
    ) {
        override fun toString(): String = label
    }

    private fun showWeatherSettingsDialog() {
        val config = SViewConfig.load(this)
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val gap = (8 * density).toInt()

        val searchHandler = Handler(Looper.getMainLooper())
        val searchExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
        var pendingSearch: Runnable? = null
        var suggestions = emptyList<CitySuggestion>()
        var applyingSuggestion = false

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val suggestionAdapter = android.widget.ArrayAdapter<CitySuggestion>(
            this,
            android.R.layout.simple_dropdown_item_1line,
            mutableListOf()
        )

        val cityInput = android.widget.AutoCompleteTextView(this).apply {
            hint = getString(R.string.weather_city)
            setText(config.weatherCityName)
            setAdapter(suggestionAdapter)
            threshold = 2
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = gap }
        }

        val manualCoordsBox = android.widget.CheckBox(this).apply {
            text = getString(R.string.weather_set_manual)
            isChecked = config.weatherUseManualCords
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = gap }
        }

        val latInput = android.widget.EditText(this).apply {
            hint = getString(R.string.weather_lat)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                    android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or
                    android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
            setText(config.weatherLat.toString())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = gap }
        }
    private val PICK_WALLPAPER_REQ = 1001
    private val PICK_FONT_REQ = 1002

        val lonInput = android.widget.EditText(this).apply {
            hint = getString(R.string.weather_lon)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                    android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or
                    android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
            setText(config.weatherLon.toString())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = gap }
        }

        fun updateCoordsFieldsState(enabled: Boolean) {
            listOf(latInput, lonInput).forEach { field ->
                field.isEnabled = enabled
                field.isFocusable = enabled
                field.isFocusableInTouchMode = enabled
                field.alpha = if (enabled) 1.0f else 0.45f
            }
        }

        updateCoordsFieldsState(manualCoordsBox.isChecked)
        manualCoordsBox.setOnCheckedChangeListener { _, isChecked ->
            updateCoordsFieldsState(isChecked)
        }

        @Suppress("UseSwitchCompatOrMaterialCode")
        val temperatureSwitch = android.widget.Switch(this).apply {
            val isFahrenheit = config.weatherTempUnit.equals("F", ignoreCase = true)
            isChecked = isFahrenheit
            val label = getString(R.string.weather_format_label)
            text = getString(R.string.weather_format, label, if (isFahrenheit) "°F" else "°C")
            setOnCheckedChangeListener { _, checked ->
                text = getString(R.string.weather_format, label, if (checked) "°F" else "°C")
            }
        }

        cityInput.setOnItemClickListener { _, _, position, _ ->
            val picked = suggestions.getOrNull(position) ?: return@setOnItemClickListener
            applyingSuggestion = true
            cityInput.setText(picked.name)
            cityInput.setSelection(picked.name.length)
            latInput.setText(picked.lat.toString())
            lonInput.setText(picked.lon.toString())
            manualCoordsBox.isChecked = false
            applyingSuggestion = false
        }

        cityInput.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                if (applyingSuggestion) return
                pendingSearch?.let { searchHandler.removeCallbacks(it) }

                val query = s?.toString()?.trim().orEmpty()
                if (query.length < 2) {
                    suggestions = emptyList()
                    suggestionAdapter.clear()
                    suggestionAdapter.notifyDataSetChanged()
                    return
                }

                val task = Runnable {
                    searchExecutor.execute {
                        val found = fetchCitySuggestions(query)
                        searchHandler.post {
                            if (cityInput.text?.toString()?.trim() != query) return@post
                            suggestions = found
                            suggestionAdapter.clear()
                            suggestionAdapter.addAll(found)
                            suggestionAdapter.notifyDataSetChanged()
                            if (found.isNotEmpty() && cityInput.windowToken != null) {
                                cityInput.dropDownWidth = cityInput.width
                                cityInput.showDropDown()
                            }
                        }
                    }
                }
                pendingSearch = task
                searchHandler.postDelayed(task, 400L)
        // Обработка вызовов из Overlay...
        when (intent?.action) {
            "ACTION_PICK_WALLPAPER" -> {
                openWallpaperPicker()
                return
            }
            "ACTION_PICK_FONT" -> {
                openFontPicker()
                return
            }
        }

        // Проверяем статус сервиса.
        startSViewService()

        // Управление сервисом через меню.
        val density = resources.displayMetrics.density
        val pad = (20 * density).toInt()

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor("#121212".toColorInt())
            setPadding(pad, pad * 2, pad, pad)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val titleView = TextView(this).apply {
            text = getString(R.string.mod_title)
            textSize = 20f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        fun makeActionButton(label: String, onClick: () -> Unit): Button {
            return Button(this).apply {
                text = label
                setTextColor(Color.WHITE)
                setBackgroundColor("#2A2A2A".toColorInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (12 * density).toInt()
                }
                setOnClickListener { onClick() }
            }
        })
        }

        container.addView(cityInput)
        container.addView(manualCoordsBox)
        container.addView(latInput)
        container.addView(lonInput)
        container.addView(temperatureSwitch)

        android.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.weather_settings))
            .setView(container)
            .setPositiveButton(getString(R.string.menu_save)) { _, _ ->
                val lat = latInput.text.toString().trim().toDoubleOrNull() ?: config.weatherLat
                val lon = lonInput.text.toString().trim().toDoubleOrNull() ?: config.weatherLon
                val updated = SViewConfig.load(this).apply {
                    weatherCityName = cityInput.text.toString().trim()
                    weatherUseManualCords = manualCoordsBox.isChecked
                    weatherLat = lat
                    weatherLon = lon
                    weatherTempUnit = if (temperatureSwitch.isChecked) "F" else "C"
                }
                updated.save(this)
                WeatherRepository.refreshWeather(this, force = true) { latest ->
                    if (latest != null) {
                        Toast.makeText(
                            this,
                            getString(R.string.weather_updated_toast, latest.tempText),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            .setNegativeButton(getString(R.string.menu_cancel), null)
            .setOnDismissListener {
                pendingSearch?.let { searchHandler.removeCallbacks(it) }
                searchExecutor.shutdown()
            }
            .show()
    }

    private fun fetchCitySuggestions(query: String): List<CitySuggestion> {
        var conn: java.net.HttpURLConnection? = null
        return try {
            val encoded = java.net.URLEncoder.encode(query, "UTF-8")
            val url = java.net.URL(
                "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=ru&format=json"
            )
            conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
            }
            if (conn.responseCode != java.net.HttpURLConnection.HTTP_OK) return emptyList()

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = org.json.JSONObject(body)
            val results = root.optJSONArray("results") ?: return emptyList()

            val list = mutableListOf<CitySuggestion>()
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                if (name.isEmpty()) continue
                val country = item.optString("country").trim()
                val admin1 = item.optString("admin1").trim()
                val lat = item.optDouble("latitude", Double.NaN)
                val lon = item.optDouble("longitude", Double.NaN)
                if (lat.isNaN() || lon.isNaN()) continue

                val details = listOfNotNull(
                    country.ifEmpty { null },
                    admin1.ifEmpty { null }
                ).distinct().joinToString(", ")

                val label = if (details.isNotEmpty()) {
                    "$name • $details (${"%.2f".format(lat)}, ${"%.2f".format(lon)})"
                } else {
                    "$name (${"%.2f".format(lat)}, ${"%.2f".format(lon)})"
                }
                list.add(CitySuggestion(name = name, label = label, lat = lat, lon = lon))
            }
            list
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn?.disconnect()
        val btnRestartService = makeActionButton(getString(R.string.mod_btn_restart)) {
            stopService(Intent(this, SViewService::class.java))
            startSViewService()
            Toast.makeText(this, getString(R.string.mod_toast_restarted), Toast.LENGTH_SHORT).show()
        }

        val btnPickWallpaper = makeActionButton(getString(R.string.mod_btn_pick_wallpaper)) {
            openWallpaperPicker()
        }

        val btnPickFont = makeActionButton(getString(R.string.mod_btn_pick_font)) {
            openFontPicker()
        }

        rootLayout.addView(titleView)
        rootLayout.addView(btnRestartService)
        rootLayout.addView(btnPickWallpaper)
        rootLayout.addView(btnPickFont)

        setContentView(rootLayout)
    }
    private fun startSViewService() {
        val serviceIntent = Intent(this, SViewService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }

    private fun notifyWallpaperUpdated() {
        val updateIntent = Intent(this, SViewService::class.java).apply {
            action = "ACTION_UPDATE_WALLPAPER"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(updateIntent)
        } else {
            startService(updateIntent)
        }
    }

    private fun openWallpaperPicker() {
        val pickIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        @Suppress("DEPRECATION")
        startActivityForResult(pickIntent, pickWallpaperReq)
    }

    private fun openFontPicker() {
        val pickIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "*/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        @Suppress("DEPRECATION")
        startActivityForResult(pickIntent, pickFontReq)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)

        val uri: Uri? = data?.data
        if (resultCode == RESULT_OK && uri != null) {
            when (requestCode) {
                pickWallpaperReq -> {
                    val targetDir = getExternalFilesDir(null) ?: filesDir
                    val destFile = File(targetDir, "custom_wallpaper.jpg")
                    contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(destFile).use { output -> input.copyTo(output) }
                    }
                    val config = SViewConfig.load(this)
                    config.wallpaperKey = "custom"
                    config.save(this)
                    notifyWallpaperUpdated()
                }
                pickFontReq -> {
                    val fileName = getFileName(this, uri) ?: "custom_font.ttf"
                    val baseDir = getExternalFilesDir(null) ?: filesDir
                    val fontsDir = File(baseDir, "fonts").apply { mkdirs() }
                    val destFile = File(fontsDir, fileName)
                    contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(destFile).use { output -> input.copyTo(output) }
                    }
                    val config = SViewConfig.load(this)
                    config.fontKey = fileName
                    config.save(this)
                }
            }
        }

        if (intent?.action == "ACTION_PICK_WALLPAPER" || intent?.action == "ACTION_PICK_FONT") {
            finish()
        }
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) result = cursor.getString(idx)
                }
            }
        }
        return result ?: uri.path?.substringAfterLast('/')
    }
}