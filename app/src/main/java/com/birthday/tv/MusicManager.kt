package com.birthday.tv

import android.content.Context
import android.media.MediaPlayer

class MusicManager(
    private val context: Context,
    private val config: CelebrationConfig,
    private val media: MediaManager
) {

    private var player: MediaPlayer? = null
    private var index = 0
    private var volume = config.musicVolume
    private var released = false

    private val countdownName =
        config.music.optString(
            "countdownTrack",
            "countdown.mp3"
        )

    private val tracks = media.music.filterNot {
        config.music.optBoolean(
            "excludeCountdownTrackFromPlaylist", true
        ) && it.substringAfterLast("/") == countdownName
    }.ifEmpty { media.music }

    fun startCountdown() {

        if (!config.music.optBoolean("enabled", true)) return

        val track = media.music.firstOrNull {
            it.substringAfterLast("/") == countdownName
        } ?: media.music.firstOrNull()

        if (track != null) {
            play(track, true, 1)
        }
    }

    fun startPlaylist() {

        if (!config.music.optBoolean("enabled", true)) return
        if (tracks.isEmpty()) return

        index = 0
        playNext()
    }

    private fun playNext(attempts: Int = tracks.size) {

        if (released || tracks.isEmpty() || attempts <= 0) return

        if (index >= tracks.size) {

            if (!config.music.optBoolean(
                    "loopPlaylist", true
                )
            ) return

            index = 0
        }

        play(tracks[index++], false, attempts)
    }

    private fun play(
        path: String,
        loop: Boolean,
        attempts: Int
    ) {

        if (released) return

        releasePlayer()

        try {

            val mp = MediaPlayer()
            player = mp

            context.assets.openFd(path).use { fd ->

                mp.setDataSource(
                    fd.fileDescriptor,
                    fd.startOffset,
                    fd.length
                )
            }

            mp.isLooping = loop
            mp.setVolume(volume, volume)

            mp.setOnPreparedListener {
                if (player === it && !released) {
                    it.start()
                }
            }

            mp.setOnCompletionListener {
                if (player === it && !loop) playNext()
            }

            mp.setOnErrorListener { failed, _, _ ->

                if (player === failed) {
                    releasePlayer()
                    if (!loop) playNext(attempts - 1)
                }

                true
            }

            mp.prepareAsync()

        } catch (e: Exception) {

            releasePlayer()

            if (!loop) playNext(attempts - 1)
        }
    }

    fun lowerForVideo() {
        setVolume(config.videoMusicVolume)
    }

    fun restoreVolume() {
        setVolume(config.musicVolume)
    }

    fun setVolume(value: Float) {

        volume = value.coerceIn(0f, 1f)

        try {
            player?.setVolume(volume, volume)
        } catch (_: Exception) {
        }
    }

    private fun releasePlayer() {

        try {
            player?.release()
        } catch (_: Exception) {
        }

        player = null
    }

    fun stop() {
        released = true
        releasePlayer()
    }
}
    