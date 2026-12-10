package com.birthday.tv

import android.content.Context
import android.graphics.*
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.*
import android.graphics.drawable.GradientDrawable
import kotlin.random.Random

class CelebrationView(
    context: Context,
    private val targetTime: Long,
    private val onFinished: () -> Unit
) : FrameLayout(context) {

    private val handler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
    private var focusHeld = false
    private val audioFocusRequest = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
            .build())
        .setOnAudioFocusChangeListener({ change ->
            if (change == android.media.AudioManager.AUDIOFOCUS_LOSS ||
                change == android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                music.setVolume(0f)
                runCatching { videoPlayer?.setVolume(0f, 0f) }
            } else if (change == android.media.AudioManager.AUDIOFOCUS_GAIN) {
                if (videoPlayer != null) music.lowerForVideo() else music.restoreVolume()
                val volume = if (config.videos.optBoolean("originalAudio", true)) 1f else 0f
                runCatching { videoPlayer?.setVolume(volume, volume) }
            }
        }, handler)
        .build()

    private fun acquireAudioFocus() {
        if (focusHeld) return
        focusHeld = runCatching {
            audioManager.requestAudioFocus(audioFocusRequest) == android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }.getOrDefault(false)
    }

    private fun releaseAudioFocus() {
        if (!focusHeld) return
        runCatching { audioManager.abandonAudioFocusRequest(audioFocusRequest) }
        focusHeld = false
    }

    private val config = CelebrationConfig(context)
    private val media = MediaManager(context, config)
    private val music = MusicManager(context, config)

    private val scenes = media.buildScenes()

    private val prefs = context.getSharedPreferences(
        "birthday", Context.MODE_PRIVATE
    )

    private val message = prefs.getString(
        "message", "Happy Birthday My Love!"
    ) ?: "Happy Birthday My Love!"

    private var sceneIndex = 0
    private var stopped = false
    private var exitDeadline = 0L
    private var exitPrompt: TextView? = null
    private val dismissExitPrompt = Runnable { clearExitPrompt() }

    private var videoPlayer: MediaPlayer? = null

    private val content = FrameLayout(context)

    private val activeTheme = ThemeManager.getTheme(config.selectedTheme)
    private val burgundy get() = activeTheme.gradient
    private val dark get() = activeTheme.background
    private val ivory get() = activeTheme.text
    private val gold get() = activeTheme.primary
    private val rose get() = activeTheme.secondary

    init {

        setBackgroundColor(dark)

        addView(
            content,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT
            )
        )

        isFocusable = true
        isFocusableInTouchMode = true

        requestFocus()
    }

    fun start() {

        if (stopped) return
        acquireAudioFocus()

        if (targetTime > System.currentTimeMillis()) {
            if (config.fullscreen.optBoolean("playMusic", true)) music.startCountdown()
            showCountdown()
        } else {
            showOpening()
        }
    }

    private fun background(
        first: Int = dark,
        second: Int = burgundy
    ): GradientDrawable {

        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(first, second)
        )
    }

    private fun clearScene() {

        releaseVideo()
        content.removeAllViews()
        content.background = background()
        content.addView(CinematicLightView(context, activeTheme), LayoutParams(-1, -1))
    }

    private fun text(
        value: String,
        size: Float,
        color: Int = ivory
    ): TextView {

        return TextView(context).apply {

            text = value
            textSize = size
            setTextColor(color)

            gravity = Gravity.CENTER

            typeface = Typeface.create(
                "serif",
                Typeface.NORMAL
            )

            setShadowLayer(5f, 0f, 2f, Color.argb(150, 25, 8, 18))
            setPadding(24, 8, 24, 8)
        }
    }

    private fun centerLayout(): LinearLayout {

        val layout = LinearLayout(context).apply {

            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 24, 48, 24)
        }

        content.addView(
            layout,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT
            )
        )

        return layout
    }

    private fun fade(view: View) {

        view.alpha = 0f

        view.animate()
            .alpha(1f)
            .setDuration(900)
            .start()
    }

    private fun addParticles() {

        if (!config.theme.optBoolean("backgroundAnimation", true)) return
        content.addView(
            AnimatedBackgroundView(context, activeTheme),
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT
            )
        )
    }

    private fun showCountdown() {

        clearScene()
        if (config.fullscreen.optBoolean("showParticles", true)) addParticles()

        val layout = centerLayout()

        layout.addView(
            text(
                config.fullscreen.optString("title", "A BEAUTIFUL MOMENT IS COMING"),
                20f,
                gold
            )
        )

        val timer = text("", 90f, gold).apply {
            setShadowLayer(18f, 0f, 0f, rose)
            typeface = Typeface.create("serif", Typeface.BOLD)
        }

        layout.addView(timer)

        if (config.fullscreen.optBoolean("showHearts", true)) layout.addView(text("♡", 56f, rose))

        layout.addView(
            text(config.fullscreen.optString("subtitle", "Our Beautiful Journey"), 28f, gold)
        )

        fun tick() {

            if (stopped) return

            val remaining =
                targetTime - System.currentTimeMillis()

            if (remaining <= 0L) {
                showOpening()
                return
            }

            val seconds = (remaining + 999) / 1000

            timer.text = String.format(
                java.util.Locale.US,
                "%02d:%02d",
                seconds / 60,
                seconds % 60
            )

            val pulse = if (seconds <= config.heartbeatLastSeconds) (1f + 0.06f * kotlin.math.sin(remaining / 100.0).toFloat()) else 1f
            timer.scaleX = pulse
            timer.scaleY = pulse
            handler.postDelayed({ tick() }, 100)
        }

        tick()
    }

    private fun showOpening() {

        if (stopped) return

        clearScene()
        val duration = scenes.sumOf { scene ->
            if (scene.type == SceneType.VIDEO) mediaReader.getVideoDuration(scene.path)?.takeIf { it > 0L } ?: scene.durationMs
            else scene.durationMs
        } + config.openingSeconds * 1000L + maxOf(config.finaleSeconds * 1000L, ((media.photos.size + 3) / 4) * 4500L + 4000L) + scenes.size * 300L
        music.startPlaylist(duration)

        addParticles()

        val layout = centerLayout()

        layout.addView(text("♡", 72f, rose))

        val title = text(config.celebration.optString("title", message), 46f, gold).apply {
            setShadowLayer(12f, 0f, 0f, rose)
        }

        layout.addView(title)

        layout.addView(
            text(
                "Every memory. Every smile. Every moment.",
                24f
            )
        )

        layout.addView(
            text("Today is all about you ♡", 28f, rose)
        )

        for (i in 0 until layout.childCount) {
            if (i == 1) continue
            val child = layout.getChildAt(i)
            child.alpha = 0f
            child.translationY = 45f
            child.animate().alpha(1f).translationY(0f).setStartDelay(i * 220L).setDuration(1000L).start()
        }
        title.scaleX = 0.7f
        title.scaleY = 0.7f
        title.alpha = 0f

        title.animate()
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(1800)
            .start()

        handler.postDelayed(
            { nextScene() },
            config.openingSeconds * 1000L
        )
    }

    private fun nextScene() {
        if (stopped) return
        content.animate().cancel()
        content.animate().alpha(0f).setDuration(300L).withEndAction {
            if (!stopped) {
                renderNextScene()
                content.alpha = 0f
                content.animate().alpha(1f).setDuration(450L).start()
            }
        }.start()
    }

    private fun renderNextScene() {

        if (stopped) return

        if (sceneIndex >= scenes.size) {
            showFinale()
            return
        }

        val scene = scenes[sceneIndex++]

        clearScene()

        when (scene.type) {

            SceneType.PHOTO -> showPhoto(scene)

            SceneType.VIDEO -> showVideo(scene)

            SceneType.QUOTE -> showQuote(scene)
        }
    }

    private val mediaReader = MediaReader(context)

    private fun decodePhoto(path: String): Bitmap? =
        mediaReader.loadBitmap(path)

    private fun showPhoto(scene: CelebrationScene) {

        val bitmap = decodePhoto(scene.path)

        if (bitmap == null) {
            handler.post { nextScene() }
            return
        }

        val backdrop = ImageView(context).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 0.14f
        }

        content.addView(
            backdrop,
            LayoutParams(-1, -1)
        )

        val image = ImageView(context).apply {

            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_CENTER

            setPadding(28, 20, 28, 20)
        }

        val frame = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                setColor((activeTheme.background and 0x00FFFFFF) or (100 shl 24))
                setStroke(2, gold)
                cornerRadius = 12f
            }
            setPadding(8, 8, 8, 8)
        }
        content.addView(frame, LayoutParams(-1, -1).apply {
            setMargins(48, 24, 48, 24)
        })
        frame.addView(image, LayoutParams(-1, -1))

        when (Random.nextInt(7)) {

            0 -> fade(image)

            1 -> {

                image.alpha = 0f

                image.animate()
                    .alpha(1f)
                    .scaleX(1.07f)
                    .scaleY(1.07f)
                    .setDuration(scene.durationMs)
                    .start()
            }

            2 -> {

                image.translationX = 180f
                image.alpha = 0f

                image.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(1000)
                    .start()
            }

            3 -> {
                image.translationY = 100f
                image.alpha = 0f
                image.animate().translationY(0f).alpha(1f).setDuration(1100L).start()
            }
            4 -> {
                image.scaleX = 1.12f
                image.scaleY = 1.12f
                image.animate().scaleX(1f).scaleY(1f).setDuration(scene.durationMs).start()
            }
            5 -> {
                image.translationX = -140f
                image.alpha = 0f
                image.animate().translationX(0f).alpha(1f).setDuration(1000L).start()
            }
            else -> {

                image.scaleX = 0.85f
                image.scaleY = 0.85f

                image.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(1000)
                    .start()
            }
        }

        handler.postDelayed(
            { nextScene() },
            scene.durationMs
        )
    }

    private fun showQuote(scene: CelebrationScene) {

        val quote = scene.quote

        val theme = quote?.optString("theme", "burgundy")

        val light = false

        if (light) {
            content.background = background(
                ivory,
                Color.parseColor("#EBC8D2")
            )
        }

        if (!light) addParticles()

        val layout = centerLayout()

        layout.addView(
            text("♡", 54f, if (light) burgundy else gold)
        )

        val quoteText = text(
            quote?.optString("text") ?: "",
            34f,
            if (light) burgundy else ivory
        )

        layout.addView(quoteText)

        layout.addView(
            text(
                quote?.optString("subtitle") ?: "",
                20f,
                if (light) burgundy else gold
            )
        )

        when (quote?.optString("animation")) {

            "typewriter" -> {
                val fullText = quoteText.text.toString()
                val points = fullText.codePointCount(0, fullText.length)
                quoteText.text = ""
                val steps = minOf(points, 60).coerceAtLeast(1)
                val interval = minOf(45L, (scene.durationMs / 2 / steps).coerceAtLeast(1L))
                for (step in 1..steps) {
                    handler.postDelayed({
                        if (!stopped) quoteText.text = fullText.substring(0, fullText.offsetByCodePoints(0, points * step / steps))
                    }, step * interval)
                }
            }
            "slideUp" -> {

                quoteText.translationY = 80f

                quoteText.animate()
                    .translationY(0f)
                    .setDuration(1200)
                    .start()
            }

            "zoomIn" -> {

                quoteText.scaleX = 0.7f
                quoteText.scaleY = 0.7f

                quoteText.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(1200)
                    .start()
            }

            else -> fade(quoteText)
        }

        handler.postDelayed(
            { nextScene() },
            scene.durationMs
        )
    }

    private fun showVideo(scene: CelebrationScene) {

        if (config.videos.optBoolean("originalAudio", true)) music.lowerForVideo() else music.restoreVolume()

        val texture = TextureView(context)

        var finished = false
        var prepared = false
        var surface: Surface? = null

        val finishClip: () -> Unit = {

            if (!finished && !stopped) {

                finished = true

                releaseVideo()

                surface?.release()
                surface = null

                music.restoreVolume()

                handler.post { nextScene() }
            }
        }

        texture.surfaceTextureListener =
            object : TextureView.SurfaceTextureListener {

                override fun onSurfaceTextureAvailable(
                    st: SurfaceTexture,
                    width: Int,
                    height: Int
                ) {

                    if (finished || stopped) return

                    try {

                        val player = MediaPlayer()

                        videoPlayer = player

                        surface = Surface(st)

                        player.setSurface(surface)

                        mediaReader.setVideoSource(player, scene.path)

                        if (!config.videos.optBoolean(
                                "originalAudio", true
                            )
                        ) {
                            player.setVolume(0f, 0f)
                        }

                        player.setOnPreparedListener { mp ->

                            if (finished || stopped ||
                                videoPlayer !== mp
                            ) return@setOnPreparedListener

                            val vw = mp.videoWidth
                            val vh = mp.videoHeight

                            if (vw > 0 && vh > 0) {

                                val ratio = minOf(
                                    width.toFloat() / vw,
                                    height.toFloat() / vh
                                )

                                texture.layoutParams =
                                    LayoutParams(
                                        (vw * ratio).toInt(),
                                        (vh * ratio).toInt(),
                                        Gravity.CENTER
                                    )
                            }

                            mp.start()
                            prepared = true

                            fade(texture)

                            // Full video playback: advance only on completion or error.
                        }

                        player.setOnCompletionListener {
                            finishClip()
                        }

                        player.setOnErrorListener { _, what, extra ->
                            android.util.Log.w("BirthdayVideo", "Playback failed: ${scene.path} ($what/$extra)")
                            finishClip()
                            true
                        }

                        player.prepareAsync()

                    } catch (e: Exception) {
                        android.util.Log.w("BirthdayVideo", "Cannot play ${scene.path}", e)
                        finishClip()
                    }
                }

                override fun onSurfaceTextureSizeChanged(
                    st: SurfaceTexture,
                    w: Int,
                    h: Int
                ) {}

                override fun onSurfaceTextureUpdated(
                    st: SurfaceTexture
                ) {}

                override fun onSurfaceTextureDestroyed(
                    st: SurfaceTexture
                ): Boolean {

                    surface?.release()
                    surface = null

                    return true
                }
            }

        content.addView(texture, LayoutParams(-1, -1, Gravity.CENTER))
        handler.postDelayed({
            if (!finished && !stopped && !prepared) {
                android.util.Log.w("BirthdayVideo", "Preparation timeout: ${scene.path}")
                finishClip()
            }
        }, 30000)
    }

    private fun showFinale() {

        if (stopped) return

        clearScene()
        addParticles()

        val layout = centerLayout()

        val photos = media.photos.shuffled()
        val perPage = 4
        val pages = photos.chunked(perPage)
        val pageMs = 4500L
        val film = FrameLayout(context)
        val filmHeight = (resources.displayMetrics.heightPixels * 0.34f).toInt()
        if (pages.isNotEmpty()) {
            layout.addView(film, LinearLayout.LayoutParams(-1, filmHeight))
        }

        fun showFilmPage(index: Int) {
            if (stopped || index >= pages.size) return
            film.removeAllViews()
            val strip = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(activeTheme.gradient)
                setPadding(8, 4, 8, 4)
            }
            fun sprockets(): LinearLayout = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                repeat(20) {
                    addView(View(context).apply {
                        setBackgroundColor(gold)
                    }, LinearLayout.LayoutParams(0, 9, 1f).apply {
                        setMargins(5, 4, 5, 4)
                    })
                }
            }
            strip.addView(sprockets())
            val row = LinearLayout(context).apply { gravity = Gravity.CENTER }
            strip.addView(row, LinearLayout.LayoutParams(-1, 0, 1f))
            pages[index].forEach { path ->
                val image = ImageView(context).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setBackgroundColor(Color.BLACK)
                    decodePhoto(path)?.let { setImageBitmap(it) }
                }
                row.addView(image, LinearLayout.LayoutParams(0, -1, 1f).apply {
                    setMargins(5, 4, 5, 4)
                })
            }
            strip.addView(sprockets())
            film.addView(strip, LayoutParams(-1, -1))
            strip.translationX = resources.displayMetrics.widthPixels * 0.35f
            strip.alpha = 0f
            strip.animate().translationX(0f).alpha(1f).setDuration(850L).start()
            if (index + 1 < pages.size) {
                handler.postDelayed({
                    if (!stopped) {
                        strip.animate().translationX(-resources.displayMetrics.widthPixels * 0.25f)
                            .alpha(0f).setDuration(550L).start()
                    }
                }, pageMs - 550L)
                handler.postDelayed({ showFilmPage(index + 1) }, pageMs)
            }
        }
        if (pages.isNotEmpty()) showFilmPage(0)

        layout.addView(
            text(
                config.finale.optString(
                    "title", "Forever & Always"
                ),
                40f,
                gold
            )
        )

        layout.addView(
            text(
                config.finale.optString(
                    "message",
                    "My favourite journey is with you."
                ),
                24f
            )
        )

        layout.addView(
            text(
                config.finale.optString(
                    "marathiMessage", ""
                ),
                24f,
                rose
            )
        )

        layout.addView(text(config.celebration.optString("title", message), 32f, gold))
        layout.addView(text(config.finale.optString("signature", "With All My Love"), 18f, rose))

        val duration = maxOf(config.finaleSeconds * 1000L, pages.size * pageMs + 4000L)

        handler.postDelayed({

            if (!stopped) {

                repeat(20) { step ->

                    handler.postDelayed({

                        music.setVolume(
                            config.musicVolume *
                                (1f - (step + 1) / 20f)
                        )

                    }, step * 200L)
                }
            }

        }, (duration - 4000L).coerceAtLeast(0L))

        handler.postDelayed({

            stop()
            onFinished()

        }, duration)
    }

    private fun releaseVideo() {

        try {
            videoPlayer?.release()
        } catch (_: Exception) {
        }

        videoPlayer = null
    }

    fun stop() {

        if (stopped) return
        stopped = true
        visibility = View.GONE
        content.animate().cancel()
        clearExitPrompt()

        handler.removeCallbacksAndMessages(null)

        releaseVideo()
        music.stop()
        releaseAudioFocus()

        content.removeAllViews()
    }

    private fun clearExitPrompt() {
        handler.removeCallbacks(dismissExitPrompt)
        exitPrompt?.let { removeView(it) }
        exitPrompt = null
        exitDeadline = 0L
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled && !stopped) {
            val now = android.os.SystemClock.elapsedRealtime()
            if (exitPrompt != null && now < exitDeadline) {
                stop()
                onFinished()
            } else {
                clearExitPrompt()
                exitDeadline = now + 5000L
                val prompt = text("Press Back again to exit the celebration", 20f, Color.WHITE).apply {
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#E6291521"))
                        cornerRadius = 16f * resources.displayMetrics.density
                    }
                    isFocusable = false
                    isClickable = false
                }
                exitPrompt = prompt
                addView(prompt, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                    bottomMargin = (32 * resources.displayMetrics.density).toInt()
                })
                handler.postDelayed(dismissExitPrompt, 5000L)
            }
        }
        return true
    }

    private class CinematicLightView(context: Context, private val theme: CelebrationTheme) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (width == 0 || height == 0) return
            val w = width.toFloat()
            val h = height.toFloat()
            paint.shader = RadialGradient(w * 0.22f, h * 0.18f, w * 0.65f,
                intArrayOf((theme.secondary and 0x00FFFFFF) or (70 shl 24), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = RadialGradient(w * 0.5f, h * 0.5f, w * 0.62f,
                intArrayOf(Color.TRANSPARENT, (theme.background and 0x00FFFFFF) or (125 shl 24)), floatArrayOf(0.45f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
        }
    }

    private class ParticleView(
        context: Context
    ) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        private val particles = List(65) {
            FloatArray(4) {
                Random.nextFloat()
            }
        }

        override fun onDraw(canvas: Canvas) {

            super.onDraw(canvas)

            particles.forEach { p ->

                paint.color = Color.rgb(233, 201, 139)
                paint.alpha = (60 + p[2] * 150).toInt()

                canvas.drawCircle(
                    p[0] * width,
                    p[1] * height,
                    1f + p[2] * 4f,
                    paint
                )

                p[1] -= 0.0007f + p[3] * 0.0015f

                if (p[1] < 0f) p[1] = 1f
            }

            postInvalidateDelayed(33)
        }
    }
}
