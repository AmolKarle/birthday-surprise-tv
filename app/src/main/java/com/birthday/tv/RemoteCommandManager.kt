package com.birthday.tv

import android.content.Context
import android.content.Intent
import android.provider.Settings
import org.json.JSONObject
import java.time.Instant

class RemoteCommandManager(context: Context) {

    private val appContext = context.applicationContext

    private val prefs = appContext.getSharedPreferences(
        "birthday_remote",
        Context.MODE_PRIVATE
    )

    private fun parseTime(value: String): Long? {
        return try {
            Instant.parse(value).toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }

    private fun updateStatus(status: String) {
        prefs.edit()
            .putString("command_status", status)
            .putLong(
                "last_command_time",
                System.currentTimeMillis()
            )
            .apply()
    }

    fun process(command: JSONObject) {

        if (!command.optBoolean("enabled", false)) {
            return
        }

        if (
            command.optString("deviceId") !=
            "sony-tv-01"
        ) {
            return
        }

        val action = command.optString("action")

        if (action == "idle") return

        val commandId = command.optString("commandId")

        if (commandId.isBlank()) return

        val processed = prefs.getStringSet(
            "processed_commands",
            emptySet()
        ).orEmpty()

        if (commandId in processed) return

        val issuedAt = parseTime(
            command.optString("issuedAt")
        ) ?: return

        val expiresAt = parseTime(
            command.optString("expiresAt")
        ) ?: return

        val now = System.currentTimeMillis()

        if (
            issuedAt > now + 30000L ||
            expiresAt <= now ||
            expiresAt <= issuedAt ||
            expiresAt - issuedAt > 900000L
        ) {
            return
        }

        val lastIssuedAt = prefs.getLong(
            "last_issued_at",
            0L
        )

        if (issuedAt <= lastIssuedAt) return

        val supportedActions = setOf(
            "start_countdown",
            "start_now",
            "schedule",
            "cancel",
            "stop",
            "refresh_config"
        )

        if (action !in supportedActions) return

        val updated = processed.toMutableSet()
        updated.add(commandId)

        val saved = prefs.edit()
            .putStringSet(
                "processed_commands",
                updated
            )
            .putLong(
                "last_issued_at",
                issuedAt
            )
            .putString(
                "last_command_id",
                commandId
            )
            .commit()

        if (!saved) return

        try {

            val config = CelebrationConfig(appContext)

            when (action) {

                "start_countdown" -> {

                    val duration = command.optInt(
                        "countdownSeconds",
                        config.countdownSeconds
                    ).coerceIn(1, 86400)

                    startCelebration(duration)
                }

                "start_now" -> {
                    startCelebration(0)
                }

                "schedule" -> {

                    val target = parseTime(
                        command.optString(
                            "scheduledTime"
                        )
                    ) ?: error(
                        "Invalid scheduled time"
                    )

                    val duration = command.optInt(
                        "countdownSeconds",
                        config.countdownSeconds
                    ).coerceIn(0, 86400)

                    val result = ScheduleManager.schedule(
                        appContext,
                        target,
                        duration
                    )

                    result.getOrThrow()
                }

                "cancel" -> {

                    ScheduleManager.cancel(appContext)

                    appContext.stopService(
                        Intent(
                            appContext,
                            CountdownOverlayService::class.java
                        )
                    )
                }

                "stop" -> {
                    stopCelebration()
                }

                "refresh_config" -> {
                    // Configuration is refreshed
                    // by RemoteMonitorService.
                }
            }

            updateStatus(
                "Executed: $action"
            )

        } catch (e: Exception) {

            updateStatus(
                "Failed: ${e.message}"
            )

            ScheduleManager.markError(
                appContext,
                e.message ?: "Remote command failed"
            )
        }
    }

    private fun startCelebration(
        countdownSeconds: Int
    ) {

        check(
            Settings.canDrawOverlays(appContext)
        ) {
            "Overlay permission is missing"
        }

        val errors = StorageManager(
            appContext
        ).validateStorage()

        check(errors.isEmpty()) {
            errors.joinToString("\n")
        }

        stopCelebration()

        val config = CelebrationConfig(appContext)

        val targetTime =
            System.currentTimeMillis() +
                countdownSeconds * 1000L

        val service = if (
            countdownSeconds > 0 &&
            config.countdownMode == "corner"
        ) {
            CountdownOverlayService::class.java
        } else {
            SurpriseService::class.java
        }

        val intent = Intent(
            appContext,
            service
        ).apply {

            putExtra(
                "celebrationTime",
                targetTime
            )

            putExtra(
                "countdownSeconds",
                countdownSeconds
            )

            putExtra(
                "quickTest",
                false
            )
        }

        appContext.startForegroundService(intent)
    }

    private fun stopCelebration() {

        ScheduleManager.cancel(appContext)

        appContext.stopService(
            Intent(
                appContext,
                CountdownOverlayService::class.java
            )
        )

        appContext.stopService(
            Intent(
                appContext,
                SurpriseService::class.java
            )
        )
    }
}
