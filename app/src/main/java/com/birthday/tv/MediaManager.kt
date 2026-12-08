package com.birthday.tv

import android.content.Context
import org.json.JSONObject
import kotlin.random.Random

enum class SceneType {
    PHOTO,
    VIDEO,
    QUOTE
}

data class CelebrationScene(
    val type: SceneType,
    val path: String = "",
    val durationMs: Long,
    val quote: JSONObject? = null
)

class MediaManager(
    private val context: Context,
    private val config: CelebrationConfig
) {

    private val storage = StorageManager(context)

    private fun getFiles(
        folder: String,
        extensions: Set<String>,
        shuffle: Boolean
    ): List<String> {

        val files = storage.listFiles(
            folder,
            extensions
        )

        return if (shuffle) {
            files.shuffled()
        } else {
            files
        }
    }

    val photos: List<String> = getFiles(

        config.photos.optString(
            "folder",
            "photos"
        ),

        setOf(
            "jpg",
            "jpeg",
            "png",
            "webp"
        ),

        config.photos.optBoolean(
            "shuffle",
            false
        )
    )

    val videos: List<String> = getFiles(

        config.videos.optString(
            "folder",
            "videos"
        ),

        setOf(
            "mp4",
            "m4v",
            "webm"
        ),

        config.videos.optBoolean(
            "shuffle",
            false
        )
    )

    val music: List<String> = getFiles(

        config.music.optString(
            "folder",
            "music"
        ),

        setOf(
            "mp3",
            "m4a",
            "aac",
            "wav",
            "ogg"
        ),

        config.music.optBoolean(
            "shuffle",
            false
        )
    )

    fun buildScenes(): List<CelebrationScene> {

        val scenes =
            mutableListOf<CelebrationScene>()

        val quotes = config.quoteList()

        var photoIndex = 0
        var videoIndex = 0
        var quoteIndex = 0

        val repeatQuotes =
            config.quotesConfig.optBoolean(
                "repeatQuotes",
                false
            )

        fun addQuote() {

            if (quotes.isEmpty()) return

            if (quoteIndex >= quotes.size) {

                if (!repeatQuotes) return

                quoteIndex = 0
            }

            val quote = quotes[quoteIndex++]

            val duration = quote.optInt(
                "durationSeconds",
                7
            ).coerceIn(1, 120)

            scenes.add(
                CelebrationScene(
                    type = SceneType.QUOTE,
                    durationMs = duration * 1000L,
                    quote = quote
                )
            )
        }

        while (
            photoIndex < photos.size ||
            videoIndex < videos.size
        ) {

            var addedPhotos = 0

            repeat(config.photosBetweenVideos) {

                if (photoIndex < photos.size) {

                    val duration =
                        if (
                            config.photos.optBoolean(
                                "randomDuration",
                                true
                            )
                        ) {
                            Random.nextInt(
                                config.photoMin,
                                config.photoMax + 1
                            )
                        } else {
                            config.photoMin
                        }

                    scenes.add(
                        CelebrationScene(
                            type = SceneType.PHOTO,
                            path = photos[photoIndex++],
                            durationMs = duration * 1000L
                        )
                    )

                    addedPhotos++
                }
            }

            if (addedPhotos > 0) {
                addQuote()
            }

            if (videoIndex < videos.size) {

                scenes.add(
                    CelebrationScene(
                        type = SceneType.VIDEO,
                        path = videos[videoIndex++],
                        durationMs =
                            config.videoSeconds * 1000L
                    )
                )

                addQuote()
            }
        }

        while (quoteIndex < quotes.size) {

            val quote = quotes[quoteIndex++]

            scenes.add(
                CelebrationScene(
                    type = SceneType.QUOTE,
                    durationMs = quote.optInt(
                        "durationSeconds",
                        7
                    ).coerceIn(1, 120) * 1000L,
                    quote = quote
                )
            )
        }

        return scenes
    }

    fun estimatedDuration(): Long {

        val scenes = buildScenes()

        return scenes.sumOf {
            it.durationMs
        } +
            config.openingSeconds * 1000L +
            config.finaleSeconds * 1000L
    }
}
