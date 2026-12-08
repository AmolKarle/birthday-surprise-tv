package com.birthday.tv

import android.content.Context
import org.json.JSONObject
import org.json.JSONArray

class CelebrationConfig(
    private val context: Context
) {

    private val storage = StorageManager(context)

    private val prefs = context.getSharedPreferences(
        "birthday_remote",
        Context.MODE_PRIVATE
    )

    private fun parse(content: String?): JSONObject? {
        return try {
            if (content.isNullOrBlank()) null
            else JSONObject(content)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadBuiltIn(path: String): JSONObject {
        return try {
            context.assets.open(path)
                .bufferedReader()
                .use { reader ->
                    JSONObject(reader.readText())
                }
        } catch (_: Exception) {
            JSONObject()
        }
    }

    private fun merge(
        base: JSONObject,
        override: JSONObject
    ): JSONObject {

        val result = JSONObject(base.toString())

        val keys = override.keys()

        while (keys.hasNext()) {

            val key = keys.next()

            val oldValue = result.opt(key)
            val newValue = override.opt(key)

            if (
                oldValue is JSONObject &&
                newValue is JSONObject
            ) {
                result.put(
                    key,
                    merge(oldValue, newValue)
                )
            } else {
                result.put(key, newValue)
            }
        }

        return result
    }

    val root: JSONObject = run {

        val defaults = loadBuiltIn("config.json")

        val local = parse(
            storage.readText("config.json")
        )

        val localConfig = if (local != null) {
            merge(defaults, local)
        } else {
            defaults
        }

        val onlineAvailable = prefs.getBoolean(
            "online_available",
            false
        )

        val online = if (onlineAvailable) {
            parse(
                prefs.getString(
                    "online_config",
                    null
                )
            )
        } else {
            null
        }

        if (online != null) {
            merge(localConfig, online)
        } else {
            localConfig
        }
    }

    val theme =
        root.optJSONObject("theme") ?: JSONObject()

    val celebration =
        root.optJSONObject("celebration") ?: JSONObject()

    val countdown =
        root.optJSONObject("countdown") ?: JSONObject()

    val photos =
        root.optJSONObject("photos") ?: JSONObject()

    val videos =
        root.optJSONObject("videos") ?: JSONObject()

    val music =
        root.optJSONObject("music") ?: JSONObject()

    val media =
        root.optJSONObject("media") ?: JSONObject()

    val finale =
        root.optJSONObject("finale") ?: JSONObject()

    val effects =
        root.optJSONObject("effects") ?: JSONObject()

    val remote =
        root.optJSONObject("remote") ?: JSONObject()

    val quotesConfig =
        root.optJSONObject("quotes") ?: JSONObject()

    val quotes: JSONObject = run {

        val path = quotesConfig.optString(
            "file",
            "quotes.json"
        )

        val onlineQuotes = if (
            prefs.getBoolean(
                "online_available",
                false
            )
        ) {

            parse(
                prefs.getString(
                    "online_quotes",
                    null
                )
            )

        } else {
            null
        }

        onlineQuotes?.takeIf {
            it.optJSONArray("quotes") != null
        }
            ?: parse(storage.readText(path))
            ?: loadBuiltIn(path)
    }

    val countdownSeconds: Int
        get() = countdown.optInt(
            "durationSeconds",
            celebration.optInt(
                "countdownSeconds",
                120
            )
        ).coerceIn(0, 86400)

    val countdownMode: String
        get() = countdown.optString(
            "displayMode",
            "corner"
        )

    val countdownPosition: String
        get() = countdown.optString(
            "position",
            "top-right"
        )

    val countdownSize: String
        get() = countdown.optString(
            "size",
            "medium"
        )

    val countdownOpacity: Float
        get() = countdown.optDouble(
            "opacity",
            0.95
        ).toFloat().coerceIn(0.2f, 1f)

    val countdownTitle: String
        get() = countdown.optString(
            "title",
            "A Special Moment"
        )

    val countdownShowTitle: Boolean
        get() = countdown.optBoolean(
            "showTitle",
            true
        )

    val countdownShowHearts: Boolean
        get() = countdown.optBoolean(
            "showHearts",
            true
        )

    val heartbeatLastSeconds: Int
        get() = countdown.optInt(
            "heartbeatLastSeconds",
            10
        ).coerceIn(0, 60)

    val openingSeconds: Int
        get() = celebration.optInt(
            "openingDurationSeconds",
            12
        ).coerceIn(1, 120)

    val finaleSeconds: Int
        get() = celebration.optInt(
            "finaleDurationSeconds",
            20
        ).coerceIn(1, 120)

    val photoMin: Int
        get() = photos.optInt(
            "minDurationSeconds",
            5
        ).coerceIn(1, 120)

    val photoMax: Int
        get() = photos.optInt(
            "maxDurationSeconds",
            7
        ).coerceIn(photoMin, 120)

    val videoSeconds: Int
        get() = videos.optInt(
            "maxDurationSeconds",
            10
        ).coerceIn(1, 600)

    val photosBetweenVideos: Int
        get() = media.optInt(
            "photosBetweenVideos",
            4
        ).coerceIn(1, 100)

    val musicVolume: Float
        get() = music.optDouble(
            "volume",
            0.65
        ).toFloat().coerceIn(0f, 1f)

    val videoMusicVolume: Float
        get() = music.optDouble(
            "volumeDuringVideo",
            0.12
        ).toFloat().coerceIn(0f, 1f)

    val selectedTheme: String
        get() = theme.optString(
            "selected",
            "romantic_hearts"
        )

    val mixedTheme: Boolean
        get() = theme.optBoolean(
            "automaticMixedTheme",
            false
        )

    val remoteEnabled: Boolean
        get() = remote.optBoolean(
            "enabled",
            true
        )

    val pollIntervalSeconds: Int
        get() = remote.optInt(
            "pollIntervalSeconds",
            15
        ).coerceIn(15, 300)

    fun quoteList(): List<JSONObject> {

        if (!quotesConfig.optBoolean(
                "enabled",
                true
            )
        ) {
            return emptyList()
        }

        if (!quotes.optBoolean("enabled", true)) {
            return emptyList()
        }

        val array = quotes.optJSONArray("quotes")
            ?: JSONArray()

        val result = mutableListOf<JSONObject>()

        for (i in 0 until array.length()) {

            val quote = array.optJSONObject(i)

            if (
                quote != null &&
                quote.optString("text").isNotBlank()
            ) {
                result.add(quote)
            }
        }

        return if (
            quotes.optBoolean("shuffle", false)
        ) {
            result.shuffled()
        } else {
            result
        }
    }
}
