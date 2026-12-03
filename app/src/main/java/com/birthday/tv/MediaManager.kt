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

    private fun files(
        folder: String,
        extensions: Set<String>
    ): List<String> {

        return try {
            context.assets.list(folder)
                .orEmpty()
                .filter {
                    it.substringAfterLast(".")
                        .lowercase() in extensions
                }
                .sorted()
                .map { "$folder/$it" }
        } catch (e: Exception) {
            emptyList()
        }
    }

    val photos = files(
        config.photos.optString("folder", "photos"),
        setOf("jpg", "jpeg", "png", "webp")
    )

    val videos = files(
        config.videos.optString("folder", "videos"),
        setOf("mp4", "m4v", "webm")
    )

    val music = files(
        config.music.optString("folder", "music"),
        setOf("mp3", "m4a", "aac", "wav", "ogg")
    )

    fun buildScenes(): List<CelebrationScene> {

        val scenes = mutableListOf<CelebrationScene>()

        val photoList =
            if (config.photos.optBoolean("shuffle"))
                photos.shuffled()
            else photos

        val videoList =
            if (config.videos.optBoolean("shuffle"))
                videos.shuffled()
            else videos

        val quotes = config.quoteList

        var photoIndex = 0
        var videoIndex = 0
        var quoteIndex = 0

        fun addQuote() {

            if (quotes.isEmpty()) return

            if (quoteIndex >= quotes.size) {
                if (!config.quotesConfig.optBoolean(
                        "repeatQuotes", false
                    )
                ) return

                quoteIndex = 0
            }

            val quote = quotes[quoteIndex++]

            scenes.add(
                CelebrationScene(
                    SceneType.QUOTE,
                    durationMs = quote.optInt(
                        "durationSeconds", 7
                    ).coerceAtLeast(1) * 1000L,
                    quote = quote
                )
            )
        }

        while (
            photoIndex < photoList.size ||
            videoIndex < videoList.size
        ) {

            var addedPhotos = 0

            repeat(config.photosBetweenVideos) {

                if (photoIndex < photoList.size) {

                    val seconds = Random.nextInt(
                        config.photoMin,
                        config.photoMax + 1
                    )

                    scenes.add(
                        CelebrationScene(
                            SceneType.PHOTO,
                            photoList[photoIndex++],
                            seconds * 1000L
                        )
                    )

                    addedPhotos++
                }
            }

            if (addedPhotos > 0) addQuote()

            if (videoIndex < videoList.size) {

                scenes.add(
                    CelebrationScene(
                        SceneType.VIDEO,
                        videoList[videoIndex++],
                        config.videoSeconds * 1000L
                    )
                )

                if (config.quotes.optBoolean(
                        "showBetweenVideos", true
                    )
                ) addQuote()
            }
        }

        return scenes
    }

    fun estimatedDuration(): Long {
        return buildScenes().sumOf { it.durationMs } +
            config.openingSeconds * 1000L +
            config.finaleSeconds * 1000L
    }
}
