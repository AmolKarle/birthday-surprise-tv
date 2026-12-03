package com.birthday.tv

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ScheduleManager {

    private const val PREFS = "birthday"
    private const val REQUEST_CODE = 100

    private fun prefs(context: Context) =
        context.getSharedPreferences(
            PREFS,
            Context.MODE_PRIVATE
        )

    private fun alarmManager(context: Context) =
        context.getSystemService(
            Context.ALARM_SERVICE
        ) as AlarmManager

    fun hasAlarmPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < 31 ||
            alarmManager(context).canScheduleExactAlarms()
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    private fun alarmIntent(
        context: Context
    ): PendingIntent {

        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun showIntent(
        context: Context
    ): PendingIntent {

        return PendingIntent.getActivity(
            context,
            101,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(
        context: Context,
        celebrationTime: Long,
        countdownSeconds: Int = 120,
        quickTest: Boolean = false
    ): Result<Long> {

        return runCatching {

            val now = System.currentTimeMillis()

            val countdown = countdownSeconds
                .coerceIn(0, 3600)

            val triggerTime =
                celebrationTime - countdown * 1000L

            require(celebrationTime > now) {
                "Please select a future celebration time."
            }

            require(triggerTime > now) {
                "Select a time more than $countdown seconds ahead."
            }

            check(hasAlarmPermission(context)) {
                "Exact alarm permission is required."
            }

            check(hasOverlayPermission(context)) {
                "Overlay permission is required."
            }

            val manager = alarmManager(context)
            val pendingIntent = alarmIntent(context)

            manager.cancel(pendingIntent)

            val saved = prefs(context).edit()
                .putLong("celebrationTime", celebrationTime)
                .putLong("scheduledTime", triggerTime)
                .putInt("countdownSeconds", countdown)
                .putBoolean("quickTest", quickTest)
                .putString("scheduleStatus", "SCHEDULED")
                .remove("lastError")
                .remove("lastTriggered")
                .remove("lastOverlayStarted")
                .commit()

            check(saved) {
                "Unable to save schedule."
            }

            try {

                if (quickTest) {

                    manager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerTime,
                        pendingIntent
                    )

                } else {

                    val alarmInfo =
                        AlarmManager.AlarmClockInfo(
                            triggerTime,
                            showIntent(context)
                        )

                    manager.setAlarmClock(
                        alarmInfo,
                        pendingIntent
                    )
                }

            } catch (e: Exception) {

                prefs(context).edit()
                    .remove("scheduledTime")
                    .putString("scheduleStatus", "FAILED")
                    .putString(
                        "lastError",
                        e.message ?: "Alarm scheduling failed"
                    )
                    .apply()

                throw e
            }

            triggerTime
        }
    }

    fun quickTest(
        context: Context,
        delaySeconds: Int = 30,
        countdownSeconds: Int = 10
    ): Result<Long> {

        val celebrationTime =
            System.currentTimeMillis() +
                (delaySeconds + countdownSeconds) * 1000L

        return schedule(
            context,
            celebrationTime,
            countdownSeconds,
            true
        )
    }

    fun cancel(context: Context) {

        alarmManager(context).cancel(
            alarmIntent(context)
        )

        prefs(context).edit()
            .remove("scheduledTime")
            .remove("celebrationTime")
            .putString("scheduleStatus", "CANCELLED")
            .apply()
    }

    fun saveSelectedTime(
        context: Context,
        time: Long
    ) {
        prefs(context).edit()
            .putLong("selectedDateTime", time)
            .apply()
    }

    fun getSelectedTime(context: Context): Long {

        val defaultTime =
            ((System.currentTimeMillis() / 60000L) + 1) *
                60000L

        return prefs(context).getLong(
            "selectedDateTime",
            defaultTime
        )
    }

    fun markTriggered(context: Context) {

        prefs(context).edit()
            .putLong(
                "lastTriggered",
                System.currentTimeMillis()
            )
            .putString("scheduleStatus", "TRIGGERED")
            .apply()
    }

    fun markOverlayStarted(context: Context) {

        prefs(context).edit()
            .putLong(
                "lastOverlayStarted",
                System.currentTimeMillis()
            )
            .remove("scheduledTime")
            .putString("scheduleStatus", "PLAYING")
            .apply()
    }

    fun markCompleted(context: Context) {

        prefs(context).edit()
            .remove("scheduledTime")
            .putLong(
                "lastCompleted",
                System.currentTimeMillis()
            )
            .putString("scheduleStatus", "COMPLETED")
            .apply()
    }

    fun markError(
        context: Context,
        message: String
    ) {

        prefs(context).edit()
            .remove("scheduledTime")
            .putString("scheduleStatus", "FAILED")
            .putString("lastError", message)
            .apply()
    }

    fun formatTime(time: Long): String {

        if (time <= 0L) return "Not available"

        return SimpleDateFormat(
            "dd MMM yyyy, hh:mm:ss a",
            Locale.getDefault()
        ).format(Date(time))
    }

    fun getStatus(context: Context): String {

        val p = prefs(context)

        val status = p.getString(
            "scheduleStatus",
            "NOT SCHEDULED"
        )

        val scheduledTime =
            p.getLong("scheduledTime", 0L)

        val celebrationTime =
            p.getLong("celebrationTime", 0L)

        val lastTriggered =
            p.getLong("lastTriggered", 0L)

        val lastOverlay =
            p.getLong("lastOverlayStarted", 0L)

        val error = p.getString("lastError", null)

        return buildString {

            append("Status: $status")

            if (celebrationTime > 0L) {
                append("\nCelebration: ")
                append(formatTime(celebrationTime))
            }

            if (scheduledTime > 0L) {
                append("\nCountdown starts: ")
                append(formatTime(scheduledTime))
            }

            if (lastTriggered > 0L) {
                append("\nAlarm received: ")
                append(formatTime(lastTriggered))
            }

            if (lastOverlay > 0L) {
                append("\nOverlay started: ")
                append(formatTime(lastOverlay))
            }

            if (!error.isNullOrBlank()) {
                append("\nError: $error")
            }
        }
    }
}
