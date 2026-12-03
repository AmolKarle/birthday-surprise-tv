package com.birthday.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {

        ScheduleManager.markTriggered(context)

        val prefs = context.getSharedPreferences(
            "birthday",
            Context.MODE_PRIVATE
        )

        val celebrationTime = prefs.getLong(
            "celebrationTime",
            System.currentTimeMillis()
        )

        val countdownSeconds = prefs.getInt(
            "countdownSeconds",
            0
        )

        val quickTest = prefs.getBoolean(
            "quickTest",
            false
        )

        val serviceIntent = Intent(
            context,
            SurpriseService::class.java
        ).apply {

            putExtra(
                "celebrationTime",
                celebrationTime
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

        try {

            context.startForegroundService(
                serviceIntent
            )

        } catch (e: Exception) {

            val error =
                e.message ?: "Unable to start celebration"

            ScheduleManager.markError(
                context,
                error
            )

            Log.e(
                "BirthdayTV",
                "Unable to start surprise service",
                e
            )
        }
    }
}
