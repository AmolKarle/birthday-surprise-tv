package com.birthday.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {

        if (intent.action != Intent.ACTION_BOOT_COMPLETED) {
            return
        }

        val prefs = context.getSharedPreferences(
            "birthday",
            Context.MODE_PRIVATE
        )

        if (
            prefs.getString("scheduleStatus", "") !=
                "SCHEDULED"
        ) return

        val celebrationTime =
            prefs.getLong("celebrationTime", 0L)

        val countdown =
            prefs.getInt("countdownSeconds", 120)

        val quickTest =
            prefs.getBoolean("quickTest", false)

        if (quickTest) {

            ScheduleManager.cancel(context)

            return
        }

        if (
            celebrationTime - countdown * 1000L >
                System.currentTimeMillis()
        ) {

            ScheduleManager.schedule(
                context,
                celebrationTime,
                countdown
            ).onFailure {

                ScheduleManager.markError(
                    context,
                    it.message ?: "Schedule restoration failed"
                )
            }

        } else {

            ScheduleManager.markError(
                context,
                "Scheduled countdown time has passed."
            )
        }
    }
}
