package com.birthday.tv

import android.content.Context
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class OnlineScheduleManager(context: Context) {

    private val appContext =
        context.applicationContext

    private val prefs =
        appContext.getSharedPreferences(
            "birthday_remote",
            Context.MODE_PRIVATE
        )

    fun sync(config: CelebrationConfig) {

        val schedule =
            config.root.optJSONObject("schedule")
                ?: return

        if (!schedule.optBoolean("enabled", false)) {
            return
        }

        try {

            val date = LocalDate.parse(
                schedule.optString("date")
            )

            val time = LocalTime.parse(
                schedule.optString("time")
            )

            val zone = ZoneId.of(
                schedule.optString(
                    "timezone",
                    "Asia/Kolkata"
                )
            )

            val target = date.atTime(time)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()

            val countdown =
                config.countdownSeconds

            val trigger =
                target - countdown * 1000L

            if (
                trigger <=
                System.currentTimeMillis()
            ) {
                return
            }

            val scheduleId =
                "$target-$countdown"

            val previous = prefs.getString(
                "last_online_schedule",
                ""
            )

            if (scheduleId == previous) {
                return
            }

            ScheduleManager.schedule(
                appContext,
                target,
                countdown
            ).getOrThrow()

            prefs.edit()
                .putString(
                    "last_online_schedule",
                    scheduleId
                )
                .putString(
                    "online_schedule_status",
                    "Scheduled successfully"
                )
                .apply()

        } catch (e: Exception) {

            prefs.edit()
                .putString(
                    "online_schedule_status",
                    e.message ?: "Scheduling failed"
                )
                .apply()
        }
    }
}
