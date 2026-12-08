package com.birthday.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent?
    ) {

        val prefs = context.getSharedPreferences(
            "birthday",
            Context.MODE_PRIVATE
        )

        val targetTime = prefs.getLong(
            "celebrationTime",
            0L
        )

        val countdownSeconds = prefs.getInt(
            "countdownSeconds",
            120
        )

        val quickTest = prefs.getBoolean(
            "quickTest",
            false
        )

        if (targetTime <= 0L) return

        if (
            prefs.getString(
                "scheduleStatus",
                ""
            ) != "SCHEDULED"
        ) {
            return
        }

        ScheduleManager.markTriggered(context)

        try {

            val config =
                CelebrationConfig(context)

            val serviceClass = if (
                config.countdownMode == "corner" &&
                countdownSeconds > 0
            ) {

                CountdownOverlayService::class.java

            } else {

                SurpriseService::class.java
            }

            val serviceIntent = Intent(
                context,
                serviceClass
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
                    quickTest
                )
            }

            context.startForegroundService(
                serviceIntent
            )

        } catch (e: Exception) {

            ScheduleManager.markError(
                context,
                e.message ?: "Alarm execution failed"
            )
        }
    }
}
