package com.birthday.tv

import android.content.Context
import org.json.JSONObject

class CelebrationConfig(private val context: Context) {

    private fun loadJson(file: String): JSONObject {
        return try {
            context.assets.open(file)
                .bufferedReader()
                .use { reader ->
                    JSONObject(reader.readText())
                }
        } catch (e: Exception) {
            JSONObject()
        }
    }

    val root = loadJson("config.json")

    val theme = root.optJSONObject("theme") ?: JSONObject()
    val celebration = root.optJSONObject("celebration") ?: JSONObject()
    val photos = root.optJSONObject("photos") ?: JSONObject()
    val videos = root.optJSONObject("videos") ?: JSONObject()
    val music = root.optJSONObject("music") ?: JSONObject()
    val media = root.optJSONObject("media") ?: JSONObject()
    val finale = root.optJSONObject("finale") ?: JSONObject()

    val quotesConfig = root.optJSONObject("quotes") ?: JSONObject()

    val quotes = loadJson(
        quotesConfig.optString("file", "quotes.json")
    )

    val countdownSeconds =
        celebration.optInt("countdownSeconds", 120)

    val openingSeconds =
        celebration.optInt("openingDurationSeconds", 12)

    val finaleSeconds =
        celebration.optInt("finaleDurationSeconds", 20)

    val photoMin =
        photos.optInt("minDurationSeconds", 5).coerceAtLeast(1)

    val photoMax =
        photos.optInt("maxDurationSeconds", 7)
            .coerceAtLeast(photoMin)

    val videoSeconds =
        videos.optInt("maxDurationSeconds", 10)
            .coerceAtLeast(1)

    val photosBetweenVideos =
        media.optInt("photosBetweenVideos", 4)
            .coerceAtLeast(1)

    val musicVolume =
        music.optDouble("volume", 0.65).toFloat()
            .coerceIn(0f, 1f)

    val videoMusicVolume =
        music.optDouble("volumeDuringVideo", 0.12)
            .toFloat().coerceIn(0f, 1f)

    val quoteList: List<JSONObject>
        get() {
            if (!quotesConfig.optBoolean("enabled", true) ||
                !quotes.optBoolean("enabled", true)
            ) return emptyList()

            val array = quotes.optJSONArray("quotes")
                ?: return emptyList()

            val result = (0 until array.length())
                .mapNotNull { array.optJSONObject(it) }

            return if (quotes.optBoolean("shuffle", false))
                result.shuffled()
            else result
        }
}
