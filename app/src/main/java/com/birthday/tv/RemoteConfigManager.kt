package com.birthday.tv

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class RemoteConfigManager(context: Context) {

    private val appContext =
        context.applicationContext

    private val storage =
        StorageManager(appContext)

    companion object {

        const val CONFIG_URL =
            "https://raw.githubusercontent.com/" +
            "AmolKarle/birthday-surprise-config/" +
            "main/config.json"

        const val COMMAND_URL =
            "https://raw.githubusercontent.com/" +
            "AmolKarle/birthday-surprise-config/" +
            "main/command.json"
        
        const val QUOTES_URL =
            "https://raw.githubusercontent.com/" +
            "AmolKarle/birthday-surprise-config/" +
            "main/quotes.json"
    }

    data class ConfigResult(
        val json: JSONObject,
        val source: String
    )

    private fun parseJson(
        content: String?
    ): JSONObject? {

        return try {

            if (content.isNullOrBlank()) null
            else JSONObject(content)

        } catch (_: Exception) {
            null
        }
    }

    private fun downloadJson(
        address: String
    ): JSONObject? {

        var connection: HttpURLConnection? = null

        return try {

            val url = URL(
                "$address?t=${System.currentTimeMillis()}"
            )

            connection =
                url.openConnection() as HttpURLConnection

            connection.requestMethod = "GET"

            connection.connectTimeout = 8000
            connection.readTimeout = 8000

            connection.useCaches = false

            connection.setRequestProperty(
                "Cache-Control",
                "no-cache"
            )

            if (connection.responseCode != 200) {

                return null
            }

            val content = connection.inputStream
                .bufferedReader()
                .use { reader ->
                    reader.readText()
                }

            parseJson(content)

        } catch (_: Exception) {

            null

        } finally {

            connection?.disconnect()
        }
    }

    private fun validConfig(
        json: JSONObject?
    ): Boolean {

        return json != null &&
            json.optString("appName") ==
                "Birthday Surprise TV" &&
            json.optJSONObject("countdown") != null &&
            json.optJSONObject("photos") != null &&
            json.optJSONObject("videos") != null
    }

    fun loadConfig(): ConfigResult {

        val online = downloadJson(CONFIG_URL)

        if (online != null && validConfig(online)) {

            return ConfigResult(
                online,
                "GITHUB"
            )
        }

        if (storage.isUsbSelected()) {

            val usb = parseJson(
                storage.readText("config.json")
            )

            if (usb != null && validConfig(usb)) {

                return ConfigResult(
                    usb,
                    "USB"
                )
            }
        }

        val builtIn = try {

            appContext.assets.open("config.json")
                .bufferedReader()
                .use { reader ->
                    JSONObject(reader.readText())
                }

        } catch (_: Exception) {

            JSONObject()
        }

        return ConfigResult(
            builtIn,
            "BUILT_IN"
        )
    }

    fun loadCommand(): JSONObject? {

        return downloadJson(COMMAND_URL)
    }

    fun loadQuotes(): JSONObject? {

        val quotes = downloadJson(QUOTES_URL)
            ?: return null

        if (quotes.optJSONArray("quotes") == null) {
            return null
        }

        return quotes
    }
}
