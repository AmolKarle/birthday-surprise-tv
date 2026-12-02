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

        val prefs = context.getSharedPreferences(
            "birthday",
            Context.MODE_PRIVATE
        )

        prefs.edit()
            .remove("scheduledTime")
            .putLong(
                "lastTriggered",
                System.currentTimeMillis()
            )
            .apply()

        val serviceIntent = Intent(
            context,
            SurpriseService::class.java
        )

        try {
            context.startForegroundService(serviceIntent)
        } catch (e: Exception) {
            Log.e(
                "BirthdayTV",
                "Unable to start surprise service",
                e
            )
        }
    }
}
