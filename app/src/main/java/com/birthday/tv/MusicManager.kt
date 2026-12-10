package com.birthday.tv

import android.content.Context
import android.media.MediaPlayer
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper

class MusicManager(
    private val context: Context,
    private val config: CelebrationConfig
) {

    private val storage =
        StorageManager(context)

    private val media =
        MediaManager(context, config)

    private val handler =
        Handler(Looper.getMainLooper())

    private var player: MediaPlayer? = null

    private var playlist = emptyList<String>()

    private var index = 0

    private var generation = 0
    private var slotMs = 0L
    private val advance = Runnable { playNext() }

    private var currentVolume =
        config.musicVolume

    private var enabled =
        config.music.optBoolean(
            "enabled",
            true
        )

    private fun countdownTrack(): String? {

        val name = config.music.optString(
            "countdownTrack",
            "countdown.mp3"
        )

        return media.music.firstOrNull {

            it.substringAfterLast("/")
                .equals(
                    name,
                    ignoreCase = true
                )

        } ?: if (
            config.music.optBoolean(
                "fallbackToFirstTrack",
                true
            )
        ) {

            media.music.firstOrNull()

        } else {
            null
        }
    }

    fun playCountdown() {

        stop()

        if (!enabled) return

        val track = countdownTrack()
            ?: return

        currentVolume =
            config.musicVolume

        playTrack(
            track,
            true
        )
    }

    fun startCountdown() {
        playCountdown()
    }

    fun playPlaylist(showDurationMs: Long = 0L) {

        stop()

        if (!enabled) return

        val countdown = media.music.firstOrNull { it.substringAfterLast("/").equals(config.music.optString("countdownTrack", "countdown.mp3"), true) }

        val tracks = if (
            config.music.optBoolean(
                "excludeCountdownTrackFromPlaylist",
                true
            )
        ) {

            media.music.filter {
                it != countdown
            }

        } else {
            media.music
        }

        playlist = tracks.ifEmpty {
            media.music
        }

        if (
            config.music.optBoolean(
                "shuffle",
                false
            )
        ) {

            playlist = playlist.shuffled()
        }

        if (playlist.isEmpty()) return

        index = 0

        currentVolume =
            config.musicVolume

        playNext()
    }

    fun startPlaylist(showDurationMs: Long = 0L) {
        playPlaylist(showDurationMs)
    }

    private fun playNext(
        failedCount: Int = 0
    ) {

        if (playlist.isEmpty()) return

        if (failedCount >= playlist.size) {
            releasePlayer()
            return
        }

        if (index >= playlist.size) {

            if (
                !config.music.optBoolean(
                    "loopPlaylist",
                    true
                )
            ) {
                releasePlayer()
                return
            }

            index = 0
        }

        val path = playlist[index++]

        playTrack(
            path,
            slotMs > 0L,
            onComplete = {
                playNext()
            },
            onError = {
                playNext(failedCount + 1)
            }
        )
    }

    private fun playTrack(
        path: String,
        loop: Boolean,
        onComplete: () -> Unit = {},
        onError: () -> Unit = {}
    ) {

        releasePlayer()

        val token = generation

        try {

            val descriptor =
                storage.openMediaDescriptor(path)
                    ?: error(
                        "Cannot open $path"
                    )

            val mp = MediaPlayer()

            player = mp

            descriptor.use { afd ->

                if (afd.declaredLength >= 0L) {

                    mp.setDataSource(
                        afd.fileDescriptor,
                        afd.startOffset,
                        afd.declaredLength
                    )

                } else {

                    mp.setDataSource(
                        afd.fileDescriptor
                    )
                }
            }

            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(
                        AudioAttributes.USAGE_MEDIA
                    )
                    .setContentType(
                        AudioAttributes.CONTENT_TYPE_MUSIC
                    )
                    .build()
            )

            mp.isLooping = loop

            mp.setOnPreparedListener {

                if (
                    player === mp &&
                    generation == token
                ) {

                    mp.setVolume(
                        currentVolume,
                        currentVolume
                    )

                    mp.start()
                    if (slotMs > 0L) handler.postDelayed(advance, slotMs)
                }
            }

            mp.setOnCompletionListener {

                if (
                    player === mp &&
                    generation == token
                ) {
                    onComplete()
                }
            }

            mp.setOnErrorListener { _, _, _ ->

                if (
                    player === mp &&
                    generation == token
                ) {

                    releasePlayer()

                    val nextToken = generation

                    handler.post {

                        if (
                            generation == nextToken
                        ) {
                            onError()
                        }
                    }
                }

                true
            }

            mp.prepareAsync()

        } catch (_: Exception) {

            releasePlayer()

            val nextToken = generation

            handler.post {

                if (
                    generation == nextToken
                ) {
                    onError()
                }
            }
        }
    }

    fun lowerForVideo() {

        setVolume(
            config.videoMusicVolume
        )
    }

    fun restoreVolume() {

        setVolume(
            config.musicVolume
        )
    }

    fun setVolume(value: Float) {

        currentVolume =
            value.coerceIn(0f, 1f)

        try {

            player?.setVolume(
                currentVolume,
                currentVolume
            )

        } catch (_: Exception) {
        }
    }

    private fun releasePlayer() {

        handler.removeCallbacks(advance)
        generation++

        val oldPlayer = player

        player = null

        try {

            oldPlayer?.release()

        } catch (_: Exception) {
        }
    }

    fun stop() {

        handler.removeCallbacksAndMessages(null)

        releasePlayer()

        playlist = emptyList()

        index = 0
    }
}
