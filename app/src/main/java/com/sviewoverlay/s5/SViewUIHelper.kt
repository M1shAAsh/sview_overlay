package com.sviewoverlay.s5

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.toColorInt
import java.io.File
import androidx.core.net.toUri

object SViewUIHelper {

    private var cachedStepsCount: Int = 0
    val wallpapersMap = linkedMapOf(
        "sview_wallpaper_default_000" to R.drawable.sview_wallpaper_default_000,
        "sview_wallpaper_default_001" to R.drawable.sview_wallpaper_default_001,
        "sview_wallpaper_default_002" to R.drawable.sview_wallpaper_default_002,
        "sview_wallpaper_default_003" to R.drawable.sview_wallpaper_default_003,
        "sview_wallpaper_default_004" to R.drawable.sview_wallpaper_default_004,
        "sview_wallpaper_default_005" to R.drawable.sview_wallpaper_default_005,
        "sview_wallpaper_default_006" to R.drawable.sview_wallpaper_default_006,
        "sview_wallpaper_default_007" to R.drawable.sview_wallpaper_default_007,
        "sview_wallpaper_default_008" to R.drawable.sview_wallpaper_default_008,
        "sview_wallpaper_default_009" to R.drawable.sview_wallpaper_default_009
    )

    @Suppress("DEPRECATION")
    fun setupUI(context: Context, rootView: View, onCloseForPicker: () -> Unit) {
        val config = SViewConfig.load(context)

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        val clockView = rootView.findViewById<TextClock>(R.id.sview_clock)
        val dateView = rootView.findViewById<TextClock>(R.id.sview_date)
        val viewFlipper = rootView.findViewById<ViewFlipper>(R.id.sview_view_flipper)
        val density = context.resources.displayMetrics.density

        var weatherView = rootView.findViewById<TextView>(R.id.sview_weather_text)
        bindWeatherWidget(context, rootView) { boundText ->
            if (boundText != null) {
                weatherView = boundText
            }
            weatherView?.let { tv ->
                applyFont(context, config.fontKey, tv)
            }
        }

        val batteryFillView = rootView.findViewById<ImageView>(R.id.sview_battery_fill)
        val batteryClipDrawable = android.graphics.drawable.ClipDrawable(
            Color.WHITE.toDrawable(),
            Gravity.START,
            android.graphics.drawable.ClipDrawable.HORIZONTAL
        )
        batteryFillView?.setImageDrawable(batteryClipDrawable)

        val windowContainer = rootView.findViewById<FrameLayout>(R.id.sview_window_container)
        fun applyGeometry() {
            // Меняем реальную ширину и высоту контейнера
            val containerParams = windowContainer.layoutParams as FrameLayout.LayoutParams
            containerParams.width = (config.widthDp * density).toInt()
            containerParams.height = (config.heightDp * density).toInt()
            containerParams.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            windowContainer.layoutParams = containerParams

            // Пермещение окна через translation
            windowContainer.translationX = config.marginStartDp * density
            windowContainer.translationY = config.marginTopDp * density
        }
        applyGeometry()

        // Нахождение поля чисел в "WindowGeometry"
        val editWidth = rootView.findViewById<android.widget.EditText>(R.id.input_width_dp)
        val editHeight = rootView.findViewById<android.widget.EditText>(R.id.input_height_dp)
        val editOffsetX = rootView.findViewById<android.widget.EditText>(R.id.input_offset_x)
        val editOffsetY = rootView.findViewById<android.widget.EditText>(R.id.input_offset_y)

        // Заполнение текущими значениями из JSON
        editWidth.setText(config.widthDp.toString())
        editHeight.setText(config.heightDp.toString())
        editOffsetX.setText(config.marginStartDp.toString())
        editOffsetY.setText(config.marginTopDp.toString())

        // Назначение кнопок "-" И "+".
        fun bindStepButtons(
            minusId: Int,
            plusId: Int,
            input: android.widget.EditText,
            step: Int = 2
        ) {
            rootView.findViewById<View>(minusId).setOnClickListener {
                val current = input.text.toString().toIntOrNull() ?: 0
                input.setText((current - step).toString())
            }
            rootView.findViewById<View>(plusId).setOnClickListener {
                val current = input.text.toString().toIntOrNull() ?: 0
                input.setText((current + step).toString())
            }
        }

        bindStepButtons(R.id.btn_width_minus, R.id.btn_width_plus, editWidth)
        bindStepButtons(R.id.btn_height_minus, R.id.btn_height_plus, editHeight)
        bindStepButtons(R.id.btn_x_minus, R.id.btn_x_plus, editOffsetX)
        bindStepButtons(R.id.btn_y_minus, R.id.btn_y_plus, editOffsetY)

        // Кнопка "Применить", записывает значения в JSON.
        rootView.findViewById<View>(R.id.btn_apply_geometry).setOnClickListener {
            config.widthDp = editWidth.text.toString().toIntOrNull() ?: 350
            config.heightDp = editHeight.text.toString().toIntOrNull() ?: 315
            config.marginStartDp = editOffsetX.text.toString().toIntOrNull() ?: 0
            config.marginTopDp = editOffsetY.text.toString().toIntOrNull() ?: 0

            config.save(context)
            applyGeometry()
        }

        // Настройка текста.
        clockView.textSize = config.clockSizeSp
        try {
            val color = config.textColor.toColorInt()
            clockView.setTextColor(color)
            dateView.setTextColor(color)
        } catch (_: Exception) {
            clockView.setTextColor(Color.WHITE)
        }

        val galleryContainer = rootView.findViewById<GridLayout>(R.id.wallpapers_gallery_container)
        val wallpaperImage = rootView.findViewById<ImageView>(R.id.sview_wallpaper_image)
        // Обои.
        applyWallpaper(context, wallpaperImage, config.wallpaperKey)

        // Выборка обоев в настройках.
        galleryContainer.removeAllViews()
        for ((wallKey, resId) in wallpapersMap) {
            val thumb = ImageView(context).apply {
                val thumbParams = GridLayout.LayoutParams().apply {
                    width = (66 * density).toInt()
                    height = (66 * density).toInt()
                    val margin = (6 * density).toInt()
                    setMargins(margin, margin, margin, margin)
                }
                layoutParams = thumbParams
                setBackgroundColor("#80FFFFFF".toColorInt())
                val pad = (2 * density).toInt()
                setPadding(pad, pad, pad, pad)
                scaleType = ImageView.ScaleType.CENTER_CROP
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setImageResource(resId)

                setOnClickListener {
                    config.wallpaperKey = wallKey
                    applyWallpaper(context, wallpaperImage, wallKey)
                    config.save(context)
                }
            }
            galleryContainer.addView(thumb)
        }

        // Собственные обои (вызов MainActivity, и применение).
        val addBtn = TextView(context).apply {
            val btnParams = GridLayout.LayoutParams().apply {
                width = (66 * density).toInt()
                height = (66 * density).toInt()
                val margin = (6 * density).toInt()
                setMargins(margin, margin, margin, margin)
            }
            layoutParams = btnParams
            setBackgroundColor("#66000000".toColorInt())
            text = "+"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER

            setOnClickListener {
                onCloseForPicker()
                val pickIntent = Intent(context, MainActivity::class.java).apply {
                    action = "ACTION_PICK_WALLPAPER"
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(pickIntent)
            }
        }
        galleryContainer.addView(addBtn)

        val notifContainer = rootView.findViewById<LinearLayout>(R.id.notifications_list_container)
        // Уведомления.
        fun renderNotifications() {
            notifContainer.removeAllViews()
            val list = SViewNotificationService.notifList

            if (list.isEmpty()) {
                val emptyView = TextView(context).apply {
                    text = context.getString(R.string.sview_no_notifications)
                    setTextColor("#B3FFFFFF".toColorInt())
                    textSize = 16f
                    gravity = Gravity.CENTER
                    setPadding(0, (40 * density).toInt(), 0, 0)
                }
                notifContainer.addView(emptyView)
                return
            }

            list.forEach { item ->
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundColor("#66000000".toColorInt())
                    val pad = (10 * density).toInt()
                    setPadding(pad, pad, pad, pad)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = (8 * density).toInt()
                    }
                }

                val titleView = TextView(context).apply {
                    text = item.title
                    setTextColor(Color.WHITE)
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                }

                val textView = TextView(context).apply {
                    text = item.text
                    setTextColor("#E6FFFFFF".toColorInt())
                    textSize = 14f
                    maxLines = 3
                }

                card.addView(titleView)
                card.addView(textView)
                notifContainer.addView(card)
                // Удаление уведомлений.
                card.setOnClickListener {
                    SViewNotificationService.dismissNotification(item.key)
                }
            }
        }

        val pulseBpmView = rootView.findViewById<TextView>(R.id.sview_pulse_bpm)
        val pulseStatusView = rootView.findViewById<TextView>(R.id.sview_pulse_status)
        val pulseToggleBtn = rootView.findViewById<android.widget.Button>(R.id.btn_pulse_toggle)
        var isPulseMeasuring = false

        fun isHealthInstalled(pkgName: String): Boolean {
            return try {
                context.packageManager.getPackageInfo(pkgName, 0)
                true
            } catch (_: Exception) {
                false
            }
        }

        fun sendPulseCommand(cmd: String) {
            val targetPkg = "com.openhealth"
            if (!isHealthInstalled(targetPkg)) {
                if (cmd == "START") {
                    pulseStatusView?.text = context.getString(R.string.sview_pulse_app_missing)
                }
                return
            }

            try {
                val intent = Intent().apply {
                    setClassName(targetPkg, "$targetPkg.PulseMeasure")
                    putExtra("cmd", cmd)
                    addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                if (cmd == "START") {
                    pulseStatusView?.text = context.getString(
                        R.string.sview_pulse_error, // добавить в strings.xml
                        e.javaClass.simpleName
                    )
                }
            }
        }

        val pulseResultReceiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent?.action != "com.sviewoverlay.s5.ACTION_PULSE_RESULT") return
                val bpm = intent.getIntExtra("bpm", 0)
                val status = intent.getStringExtra("status") ?: ""
                val measuring = intent.getBooleanExtra("isMeasuring", false)

                isPulseMeasuring = measuring
                pulseStatusView?.text = status
                if (bpm > 0) {
                    pulseBpmView?.text = bpm.toString()
                } else if (measuring) {
                    pulseBpmView?.text = "--"
                }

                if (measuring) {
                    pulseToggleBtn?.text = context.getString(R.string.sview_stop)
                    pulseToggleBtn?.setBackgroundColor("#FFC62828".toColorInt())
                } else {
                    pulseToggleBtn?.text = context.getString(R.string.sview_pulse_start)
                    pulseToggleBtn?.setBackgroundColor("#FF2E7D32".toColorInt())
                }
            }
        }

        rootView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                androidx.core.content.ContextCompat.registerReceiver(
                    context,
                    pulseResultReceiver,
                    android.content.IntentFilter("com.sviewoverlay.s5.ACTION_PULSE_RESULT"),
                    androidx.core.content.ContextCompat.RECEIVER_EXPORTED
                )
            }

            override fun onViewDetachedFromWindow(v: View) {
                if (isPulseMeasuring) {
                    isPulseMeasuring = false
                    sendPulseCommand("STOP")
                }
                try {
                    context.unregisterReceiver(pulseResultReceiver)
                } catch (_: Exception) {
                }

                try {
                    val syncIntent = Intent().apply {
                        setClassName("com.openhealth", "com.openhealth.StepTrackerService")
                        putExtra("cmd", "SYNC_STEPS")
                        addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(syncIntent)
                    } else {
                        context.startService(syncIntent)
                    }
                } catch (_: Exception) {
                }
            }
        })

        pulseToggleBtn?.setOnClickListener {
            sendPulseCommand(if (isPulseMeasuring) "STOP" else "START")
        }

        val stepsTextView = rootView.findViewById<TextView>(R.id.sview_steps_text)

        fun renderSteps(steps: Int) {
            cachedStepsCount = steps.coerceAtLeast(0)
            stepsTextView?.text = context.getString(R.string.sview_steps_format, cachedStepsCount)
        }

        fun requestStepsFromOHealth(context: Context) {
            val targetPkg = "com.openhealth"
            try {
                context.packageManager.getPackageInfo(targetPkg, 0)
            } catch (_: Exception) {
                return
            }

            try {
                val intent = Intent().apply {
                    setClassName(targetPkg, "$targetPkg.StepTrackerService")
                    putExtra("cmd", "SYNC_STEPS")
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
            }
        }
        val stepsReceiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent?.action != "com.sviewoverlay.s5.ACTION_STEPS_UPDATE") return
                val steps = intent.getIntExtra("steps", -1)
                if (steps >= 0) {
                    renderSteps(steps)
                }
            }
        }

        rootView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                val appContext = v.context.applicationContext
                renderSteps(cachedStepsCount)
                androidx.core.content.ContextCompat.registerReceiver(
                    appContext,
                    stepsReceiver,
                    android.content.IntentFilter("com.sviewoverlay.s5.ACTION_STEPS_UPDATE"),
                    androidx.core.content.ContextCompat.RECEIVER_EXPORTED
                )
                requestStepsFromOHealth(appContext)
            }

            override fun onViewDetachedFromWindow(v: View) {
                try {
                    v.context.applicationContext.unregisterReceiver(stepsReceiver)
                } catch (_: Exception) {
                }
            }
        })

        renderNotifications()
        SViewNotificationService.onNotificationsUpdated = {
            rootView.post { renderNotifications() }
        }

        val batteryView = rootView.findViewById<TextView>(R.id.sview_battery_text)
        fun updateBatteryInfo(intent: Intent?) {
            if (batteryView == null || intent == null) return
            val level = intent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1)
            val status = intent.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1)

            if (level >= 0 && scale > 0) {
                val pct = (level * 100) / scale
                val isCharging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == android.os.BatteryManager.BATTERY_STATUS_FULL

                batteryClipDrawable.level = pct * 100

                // 2. Меняем цвет шкалы в зависимости от состояния
                val fillColor = when {
                    isCharging -> "#FF4CAF50".toColorInt() // Зелёный при зарядке.
                    pct <= 15 -> "#FFF44336".toColorInt()  // Красный при низкой.
                    else -> "#FFFFFFFF".toColorInt()       // Белый при обычной.
                }
                batteryFillView?.setColorFilter(fillColor)

                // 3. Обновляем текстовую подпись
                batteryView.text = if (isCharging) {
                    context.getString(R.string.sview_battery_charging, pct, context.getString(R.string.sview_charging))
                } else {
                    context.getString(R.string.sview_battery_percent, pct)
                }
            }
        }

        // Регистрация статуса батареи, Только при активном Overlay.
        val batteryReceiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                updateBatteryInfo(intent)
            }
        }

        rootView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                val stickyIntent = context.registerReceiver(
                    batteryReceiver,
                    android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                )
                updateBatteryInfo(stickyIntent)
            }

            override fun onViewDetachedFromWindow(v: View) {
                try {
                    context.unregisterReceiver(batteryReceiver)
                } catch (_: Exception) {
                }
            }
        })

        val musicContainer = rootView.findViewById<LinearLayout>(R.id.sview_music_container)
        val musicTitleView = rootView.findViewById<TextView>(R.id.sview_music_title)
        val btnMusicPrev = rootView.findViewById<ImageView>(R.id.btn_music_prev)
        val btnMusicPlayPause = rootView.findViewById<ImageView>(R.id.btn_music_play_pause)
        val btnMusicNext = rootView.findViewById<ImageView>(R.id.btn_music_next)

        // Включаем бегущую строку для длинных названий песен
        musicTitleView?.isSelected = true

        val mediaSessionManager =
            context.getSystemService(Context.MEDIA_SESSION_SERVICE) as android.media.session.MediaSessionManager
        val listenerComponent = android.content.ComponentName(context, SViewNotificationService::class.java)
        var activeController: android.media.session.MediaController? = null
        var lastTrackTitle = ""
        var hasAlbumArt = false

        fun updateMusicUI() {
            if (musicContainer == null) return
            val controller = activeController
            val state = controller?.playbackState?.state
            val isMediaSessionActive = state == PlaybackState.STATE_PLAYING ||
                    state == PlaybackState.STATE_PAUSED
            val isSystemMusicPlaying = audioManager.isMusicActive

            // Если в уведомлениях нет аудио, Убираем плеер и обложку.
            if (!isMediaSessionActive && !isSystemMusicPlaying) {
                musicContainer.visibility = View.GONE
                if (hasAlbumArt) {
                    hasAlbumArt = false
                    lastTrackTitle = ""
                    applyWallpaper(context, wallpaperImage, config.wallpaperKey)
                }
                return
            }

            musicContainer.visibility = View.VISIBLE

            if (controller != null && isMediaSessionActive) {
                val meta = controller.metadata
                val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
                val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""

                // Если метаданные после переключения трека, Ещё не доступны, То оставляем обложку.
                if (meta == null && title.isEmpty()) return

                musicTitleView?.text = when {
                    artist.isNotEmpty() && title.isNotEmpty() -> "$artist — $title"
                    title.isNotEmpty() -> title
                    else -> "Music"
                }

                val isPlaying = state == PlaybackState.STATE_PLAYING
                btnMusicPlayPause?.setImageResource(
                    if (isPlaying) R.drawable.music_control_btn_pause_normal else R.drawable.music_control_btn_play_normal
                )

                val albumArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)

                if (albumArt != null) {
                    wallpaperImage.setImageBitmap(albumArt)
                    hasAlbumArt = true
                    lastTrackTitle = title
                } else {
                    val artUriStr = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                        ?: meta?.getString(MediaMetadata.METADATA_KEY_ART_URI)
                    if (!artUriStr.isNullOrEmpty()) {
                        try {
                            wallpaperImage.setImageURI(artUriStr.toUri())
                            hasAlbumArt = true
                            lastTrackTitle = title
                        } catch (_: Exception) {
                            if (hasAlbumArt) {
                                hasAlbumArt = false
                                applyWallpaper(context, wallpaperImage, config.wallpaperKey)
                            }
                        }
                    } else if (title.isNotEmpty() && title != lastTrackTitle) {
                        // Аудио загруженно, Но обложки нет - Ставим обои.
                        lastTrackTitle = title
                        if (hasAlbumArt) {
                            hasAlbumArt = false
                            applyWallpaper(context, wallpaperImage, config.wallpaperKey)
                        }
                    }
                }
            } else {
                musicTitleView?.text = context.getString(R.string.sview_unknown_audio)
                btnMusicPlayPause?.setImageResource(
                    if (isSystemMusicPlaying) R.drawable.music_control_btn_pause_normal else R.drawable.music_control_btn_play_normal
                )
            }
        }

        val controllerCallback = object : android.media.session.MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                rootView.post { updateMusicUI() }
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                rootView.post { updateMusicUI() }
            }
        }

        fun bindActiveSession(controllers: List<android.media.session.MediaController>?) {
            activeController?.unregisterCallback(controllerCallback)
            activeController = controllers?.firstOrNull()
            activeController?.registerCallback(controllerCallback)
            rootView.post { updateMusicUI() }
        }

        val sessionsListener =
            android.media.session.MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
                bindActiveSession(controllers)
            }

        try {
            mediaSessionManager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
            bindActiveSession(mediaSessionManager.getActiveSessions(listenerComponent))
        } catch (_: SecurityException) {
            // Если не выдано разрешение "Доступ к уведомлениям", плеер просто не отображается
            musicContainer?.visibility = View.GONE
        }

        // Отписываемся от слушателя при закрытии окна чехла, чтобы не было утечек памяти
        rootView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) {
                try {
                    activeController?.unregisterCallback(controllerCallback)
                    mediaSessionManager.removeOnActiveSessionsChangedListener(sessionsListener)
                } catch (_: Exception) {
                }
            }
        })

        // Обработчики кнопок управления плеером
        btnMusicPrev?.setOnClickListener {
            activeController?.transportControls?.skipToPrevious()
        }
        btnMusicPlayPause?.setOnClickListener {
            val isPlaying =
                activeController?.playbackState?.state == PlaybackState.STATE_PLAYING
            if (isPlaying) {
                activeController?.transportControls?.pause()
            } else {
                activeController?.transportControls?.play()
            }
        }
        btnMusicNext?.setOnClickListener {
            activeController?.transportControls?.skipToNext()
        }

        val callStatusView = rootView.findViewById<TextView>(R.id.sview_call_status)
        val callerTextView = rootView.findViewById<TextView>(R.id.sview_caller_number)
        val callerPhotoView = rootView.findViewById<ImageView>(R.id.sview_caller_photo)
        val answerBtn = rootView.findViewById<View>(R.id.btn_call_answer)
        val speakerBtn = rootView.findViewById<ImageView>(R.id.btn_call_speaker)
        val muteBtn = rootView.findViewById<ImageView>(R.id.btn_call_mute)
        val rejectBtn = rootView.findViewById<View>(R.id.btn_call_reject)
        val callTimerView = rootView.findViewById<android.widget.Chronometer>(R.id.sview_call_timer)
        var isSpeakerActive = audioManager.isSpeakerphoneOn
        var isMuteActive = audioManager.isMicrophoneMute
        var cachedCallerNumber = ""
        var cachedContactInfo: ContactInfo? = null

        fun updateCallUI() {
            val active = SViewService.isRinging || SViewService.isOffhook
            if (active) {
                val rawNumber = SViewService.currentCallerNumber
                if (rawNumber.isNotEmpty()) {
                    // Читаем фото только раз, При поступающем звонке.
                    if (rawNumber != cachedCallerNumber || cachedContactInfo == null) {
                        cachedCallerNumber = rawNumber
                        cachedContactInfo = getContactInfo(context, rawNumber)
                    }
                    val info = cachedContactInfo!!
                    callerTextView.text = info.name
                    if (info.photo != null) {
                        callerPhotoView.setImageBitmap(info.photo)
                    } else {
                        callerPhotoView.setImageResource(R.drawable.call_unknown_person)
                    }
                } else {
                    cachedCallerNumber = ""
                    cachedContactInfo = null
                    callerTextView.text = context.getString(R.string.sview_unknown_number)
                    callerPhotoView.setImageResource(R.drawable.call_unknown_person)
                }

                if (SViewService.isRinging) {
                    // Принятие звонка: Показываем статус.
                    callStatusView.visibility = View.VISIBLE
                    callStatusView.text = context.getString(R.string.sview_incoming_call)
                    callTimerView.stop()
                    callTimerView.visibility = View.GONE

                    answerBtn.visibility = View.VISIBLE
                    speakerBtn.visibility = View.GONE
                    muteBtn.visibility = View.GONE
                } else {
                    // Идёт разговор (OFFHOOK): прячем текст и запускаем таймер.
                    callStatusView.visibility = View.GONE
                    callTimerView.visibility = View.VISIBLE
                    callTimerView.base = if (SViewService.callStartTime > 0L) {
                        SViewService.callStartTime
                    } else {
                        android.os.SystemClock.elapsedRealtime()
                    }
                    callTimerView.start()

                    answerBtn.visibility = View.GONE
                    speakerBtn.visibility = View.VISIBLE
                    muteBtn.visibility = View.VISIBLE
                }
                viewFlipper.displayedChild = 5
            } else {
                // Сбрасываем кэш и останавливаем таймер при завершении звонка.
                cachedCallerNumber = ""
                cachedContactInfo = null
                callTimerView.stop()
                if (viewFlipper.displayedChild == 5) {
                    viewFlipper.displayedChild = 0
                }
            }
        }

        updateCallUI()
        SViewService.onCallStateChanged = { updateCallUI() }

        fun updateAudioIcons() {
            speakerBtn.setImageResource(
                if (isSpeakerActive) R.drawable.call_btn_speaker_normal_on
                else R.drawable.call_btn_speaker_normal
            )
            muteBtn.setImageResource(
                if (isMuteActive) R.drawable.call_btn_mute_normal_on
                else R.drawable.call_btn_mute_normal
            )
        }
        // Переключение громкой связи
        speakerBtn.setOnClickListener {
            isSpeakerActive = !isSpeakerActive
            audioManager.isSpeakerphoneOn = isSpeakerActive
            updateAudioIcons()
        }

        // Переключение микрофона с защитой от сброса
        muteBtn.setOnClickListener {
            isMuteActive = !isMuteActive
            audioManager.isMicrophoneMute = isMuteActive
            updateAudioIcons()

            // Если динамик был включен - То ждём, И принудительно опять включаем его.
            if (isSpeakerActive) {
                rootView.postDelayed({
                    audioManager.isSpeakerphoneOn = false
                    audioManager.isSpeakerphoneOn = true
                }, 80L)
            }
        }

        // Принять вызов.
        answerBtn.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    val telecom =
                        context.getSystemService(Context.TELECOM_SERVICE) as android.telecom.TelecomManager
                    telecom.acceptRingingCall()
                } catch (_: SecurityException) {
                }
            }
        }

        // Отклонить или завершить вызов.
        rejectBtn.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    val telecom =
                        context.getSystemService(Context.TELECOM_SERVICE) as android.telecom.TelecomManager
                    telecom.endCall()
                } catch (_: SecurityException) {
                }
            } else {
                // Резервный сброс для ранних API.
                Thread {
                    try {
                        Runtime.getRuntime().exec(arrayOf("su", "-c", "input keyevent 6")).waitFor()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }.start()
            }
        }


        // Применение шрифта.
        applyFont(context, config.fontKey, clockView, dateView, batteryView, stepsTextView, weatherView)

        val fontsListContainer = rootView.findViewById<LinearLayout>(R.id.fonts_list_container)

        fun renderFontsList() {
            if (fontsListContainer == null) return
            fontsListContainer.removeAllViews()

            val availableFonts = mutableListOf<Pair<String, String>>()

            // 1. Автоматически читаем все файлы из app/src/main/assets/fonts/
            try {
                val assetFiles = context.assets.list("fonts")
                assetFiles?.filter {
                    it.endsWith(".ttf", ignoreCase = true) || it.endsWith(".otf", ignoreCase = true)
                }?.forEach { fileName ->
                    availableFonts.add("asset:$fileName" to fileName.substringBeforeLast("."))
                }
            } catch (_: Exception) {
            }

            // 2. Системные контрольные шрифты (чтобы сразу видеть разницу)
            availableFonts.add("serif" to "System Serif (С засечками)")
            availableFonts.add("monospace" to "System Monospace (Цифровой)")

            // 3. Пользовательские шрифты из папки /sdcard/Android/data/.../files/fonts/
            val baseDir = context.getExternalFilesDir(null) ?: context.filesDir
            val fontsDir = File(baseDir, "fonts")
            if (fontsDir.exists()) {
                fontsDir.listFiles()?.filter {
                    it.name.endsWith(".ttf", ignoreCase = true) || it.name.endsWith(
                        ".otf",
                        ignoreCase = true
                    )
                }?.forEach { file ->
                    availableFonts.add(file.name to file.name)
                }
            }

            for ((key, label) in availableFonts) {
                val itemView = TextView(context).apply {
                    text = label
                    textSize = 16f
                    // Выделение текущего шрифта цветом.
                    setTextColor(if (config.fontKey == key) "#FF4FC3F7".toColorInt() else Color.WHITE)
                    val pad = (12 * density).toInt()
                    setPadding(pad, pad, pad, pad)
                    setBackgroundColor("#44000000".toColorInt())
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = (6 * density).toInt()
                    }

                    // Предпросмотр шрифта в списке.
                    applyFont(context, key, this)

                    setOnClickListener {
                        config.fontKey = key
                        config.save(context)
                        val targets = listOfNotNull(
                            clockView,
                            dateView,
                            batteryView,
                            stepsTextView,
                            weatherView
                        ).toTypedArray()
                        applyFont(context, key, *targets)
                        renderFontsList()
                    }
                }
                fontsListContainer.addView(itemView)
            }
        }
        renderFontsList()

        // Кнопка, Для вызова MainActivity.
        rootView.findViewById<View>(R.id.btn_pick_custom_font)?.setOnClickListener {
            onCloseForPicker()
            val pickFontIntent = Intent(context, MainActivity::class.java).apply {
                action = "ACTION_PICK_FONT"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(pickFontIntent)
        }

        // Переход на окно с часами.
        listOf(R.id.btn_back_to_clock, R.id.btn_extra_back).forEach { id ->
            rootView.findViewById<View>(id)?.setOnClickListener { viewFlipper.displayedChild = 0 }
        }

        // Переход в настройки.
        listOf(
            R.id.btn_open_settings,
            R.id.btn_wallpaper_back,
            R.id.btn_geometry_back
        ).forEach { id ->
            rootView.findViewById<View>(id)?.setOnClickListener { viewFlipper.displayedChild = 2 }
        }

        // Переход в под-пункты настроек.
        rootView.findViewById<View>(R.id.menu_item_wallpapers)
            ?.setOnClickListener { viewFlipper.displayedChild = 3 }
        rootView.findViewById<View>(R.id.menu_item_geometry)
            ?.setOnClickListener { viewFlipper.displayedChild = 4 }
        // Открытие "Другое", И его под-пункты.
        listOf(R.id.btn_open_extra, R.id.btn_notif_back, R.id.btn_fonts_back, R.id.btn_pulse_back).forEach { id ->
            rootView.findViewById<View>(id)?.setOnClickListener {
                if (isPulseMeasuring) {
                    isPulseMeasuring = false
                    sendPulseCommand("STOP")
                }
                viewFlipper.displayedChild = 6 }
        }
        rootView.findViewById<View>(R.id.menu_item_notifications)
            ?.setOnClickListener { viewFlipper.displayedChild = 1 }
        rootView.findViewById<View>(R.id.menu_item_fonts)
            ?.setOnClickListener { viewFlipper.displayedChild = 7 }
        rootView.findViewById<View>(R.id.menu_item_pulse)
            ?.setOnClickListener { viewFlipper.displayedChild = 8 }
    }

    data class ContactInfo(
        val name: String,
        val photo: android.graphics.Bitmap?
    )

    private fun resolveIsDaytime(
        sunriseMillis: Long,
        sunsetMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (sunriseMillis in 1..<sunsetMillis) {
            return nowMillis in sunriseMillis until sunsetMillis
        }
        val hour = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
            .get(java.util.Calendar.HOUR_OF_DAY)
        return hour in 7 until 20
    }
    private fun resolveWeatherIcon(weatherCode: Int, isDay: Boolean = true): Int {
        return when (weatherCode) {
            0, 1 -> if (isDay) R.drawable.weather_icon_s_01 else R.drawable.weather_icon_s_18
            2 -> if (isDay) R.drawable.weather_icon_s_02 else R.drawable.weather_icon_s_19
            3 -> R.drawable.weather_icon_s_03
            45, 48 -> if (isDay) R.drawable.weather_icon_s_05 else R.drawable.weather_icon_s_17
            51, 53, 55, 61, 63, 65 -> if (isDay) R.drawable.weather_icon_s_04 else R.drawable.weather_icon_s_21
            56, 57, 66, 67 -> R.drawable.weather_icon_s_13
            71, 73, 75, 77 -> R.drawable.weather_icon_s_12
            80, 81, 82 -> if (isDay) R.drawable.weather_icon_s_06 else R.drawable.weather_icon_s_21
            85, 86 -> if (isDay) R.drawable.weather_icon_s_11 else R.drawable.weather_icon_s_20
            95 -> if (isDay) R.drawable.weather_icon_s_08 else R.drawable.weather_icon_s_22
            96, 99 -> R.drawable.weather_icon_s_10
            else -> R.drawable.weather_icon_s_03
        }
    }

    private fun bindWeatherWidget(
        context: Context,
        rootView: View,
        onTextViewReady: (TextView?) -> Unit
    ) {
        val weatherText = rootView.findViewById<TextView>(R.id.sview_weather_text)
        val weatherIcon = rootView.findViewById<ImageView>(R.id.sview_weather_icon)
        onTextViewReady(weatherText)

        fun render(
            tempText: String,
            weatherCode: Int,
            sunriseMillis: Long = 0L,
            sunsetMillis: Long = 0L
        ) {
            weatherText?.text = tempText
            val isDay = resolveIsDaytime(sunriseMillis, sunsetMillis)
            weatherIcon?.setImageResource(resolveWeatherIcon(weatherCode, isDay))
        }

        // Вывод последних прогнозов, Бывавших в кэше.
        WeatherRepository.getCachedWeather(context)?.let { cached ->
            render(cached.tempText, cached.weatherCode, cached.sunriseMillis, cached.sunsetMillis)
        }

        WeatherRepository.refreshWeather(context, force = false) { latest ->
            if (latest != null) {
                render(latest.tempText, latest.weatherCode, latest.sunriseMillis, latest.sunsetMillis)
            }
        }
    }
    private fun getContactInfo(context: Context, phoneNumber: String): ContactInfo {
        if (phoneNumber.isEmpty()) return ContactInfo("", null)
        try {
            val lookupUri = Uri.withAppendedPath(
                android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            val projection = arrayOf(
                android.provider.ContactsContract.PhoneLookup._ID,
                android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME
            )

            context.contentResolver.query(lookupUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val contactId = cursor.getLong(0)
                    val displayName = cursor.getString(1) ?: phoneNumber

                    // Пытаемся загрузить полную фотографию контакта по его ID
                    val contactUri = android.content.ContentUris.withAppendedId(
                        android.provider.ContactsContract.Contacts.CONTENT_URI,
                        contactId
                    )
                    val photoStream =
                        android.provider.ContactsContract.Contacts.openContactPhotoInputStream(
                            context.contentResolver,
                            contactUri,
                            true // true = запрашиваем фото высокого качества, если оно есть
                        )
                    val bitmap = photoStream?.use { BitmapFactory.decodeStream(it) }
                    return ContactInfo(displayName, bitmap)
                }
            }
        } catch (_: Exception) {
            // Если нет разрешения READ_CONTACTS — возвращаем только номер без фото
        }
        return ContactInfo(phoneNumber, null)
    }

    fun applyWallpaper(context: Context, wallpaperImage: ImageView, key: String) {
        if (key == "custom") {
            val targetDir = context.getExternalFilesDir(null) ?: context.filesDir
            val file = File(targetDir, "custom_wallpaper.jpg")
            if (file.exists()) {
                val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                val bitmap = BitmapFactory.decodeFile(file.absolutePath, options)
                if (bitmap != null) {
                    wallpaperImage.setImageBitmap(bitmap)
                    return
                }
            }
        }
        val resId = wallpapersMap[key] ?: R.drawable.sview_wallpaper_default_000
        wallpaperImage.setImageResource(resId)
    }

    fun applyFont(context: Context, fontKey: String, vararg textViews: TextView) {
        val typeface: Typeface = try {
            when {
                // Шрифты встроенные в приложение.
                fontKey.startsWith("asset:") -> {
                    val fileName = fontKey.removePrefix("asset:")
                    Typeface.createFromAsset(context.assets, "fonts/$fileName")
                }
                // Моноширные системные шрифты.
                fontKey == "monospace" -> Typeface.MONOSPACE
                fontKey == "serif" -> Typeface.SERIF
                // Пользовательские ttf/otf Шрифты, Из папки сервиса.
                else -> {
                    val baseDir = context.getExternalFilesDir(null) ?: context.filesDir
                    val fontFile = File(File(baseDir, "fonts"), fontKey)
                    if (fontFile.exists()) {
                        Typeface.createFromFile(fontFile)
                    } else {
                        Typeface.DEFAULT
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Typeface.DEFAULT
        }

        for (tv in textViews) {
            // Сбрасываем fontFamily и принудительно ставим новый Typeface
            tv.typeface = typeface
        }
    }

}
