package com.birthday.tv

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager

class CountdownOverlayService : Service() {

    private lateinit var windowManager:
        WindowManager

    private var countdownView:
        CountdownOverlayView? = null

    private var celebrationTarget = 0L

    companion object {

        const val CHANNEL_ID =
            "birthday_countdown"

        const val NOTIFICATION_ID = 2101
    }

    override fun onBind(
        intent: Intent?
    ): IBinder? = null

    override fun onCreate() {

        super.onCreate()

        windowManager = getSystemService(
            Context.WINDOW_SERVICE
        ) as WindowManager

        val manager = getSystemService(
            NotificationManager::class.java
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Birthday Countdown",
                NotificationManager.IMPORTANCE_LOW
            )
        )
    }

    private fun notification(): Notification {

        return Notification.Builder(
            this,
            CHANNEL_ID
        )
            .setContentTitle(
                "Celebration countdown"
            )
            .setContentText(
                "Your special moment is approaching"
            )
            .setSmallIcon(
                android.R.drawable.ic_lock_idle_alarm
            )
            .setOngoing(true)
            .build()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        startForeground(
            NOTIFICATION_ID,
            notification()
        )

        if (!Settings.canDrawOverlays(this)) {

            ScheduleManager.markError(
                this,
                "Overlay permission unavailable"
            )

            stopSelf()

            return START_NOT_STICKY
        }

        val config = CelebrationConfig(this)

        val targetTime = intent?.getLongExtra(
            "celebrationTime",
            0L
        ) ?: 0L

        if (targetTime <= 0L) {

            stopSelf()

            return START_NOT_STICKY
        }

        val errors =
            StorageManager(this).validateStorage()

        if (errors.isNotEmpty()) {

            ScheduleManager.markError(
                this,
                errors.joinToString("\n")
            )

            stopSelf()

            return START_NOT_STICKY
        }

        removeCountdown()
        celebrationTarget = targetTime
        val total = intent?.getIntExtra("countdownSeconds", config.countdownSeconds) ?: config.countdownSeconds
        val full = minOf(config.fullscreenSeconds, if (intent?.getBooleanExtra("quickTest", false) == true) total / 2 else total)
        val cornerEnd = targetTime - full * 1000L

        if (
            cornerEnd <=
            System.currentTimeMillis()
        ) {

            launchCelebration()

            return START_NOT_STICKY
        }

        val view = CountdownOverlayView(
            this,
            cornerEnd,
            config
        ) {

            launchCelebration()
        }

        countdownView = view

        val position = when (
            config.countdownPosition
        ) {

            "top-left" ->
                Gravity.TOP or Gravity.LEFT

            "bottom-left" ->
                Gravity.BOTTOM or Gravity.LEFT

            "bottom-right" ->
                Gravity.BOTTOM or Gravity.RIGHT

            else ->
                Gravity.TOP or Gravity.RIGHT
        }

        val params = WindowManager.LayoutParams(

            WindowManager.LayoutParams.WRAP_CONTENT,

            WindowManager.LayoutParams.WRAP_CONTENT,

            WindowManager.LayoutParams
                .TYPE_APPLICATION_OVERLAY,

            WindowManager.LayoutParams
                .FLAG_NOT_FOCUSABLE or

                WindowManager.LayoutParams
                    .FLAG_NOT_TOUCHABLE or

                WindowManager.LayoutParams
                    .FLAG_LAYOUT_IN_SCREEN,

            PixelFormat.TRANSLUCENT
        )

        params.gravity = position

        val margin = (
            20 *
                resources.displayMetrics.density
            ).toInt()

        params.x = margin

        params.y = margin

        try {

            windowManager.addView(
                view,
                params
            )

            view.start()

        } catch (e: Exception) {

            ScheduleManager.markError(
                this,
                e.message ?: "Countdown overlay failed"
            )

            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun launchCelebration() {

        removeCountdown()

        try {

            val intent = Intent(
                this,
                SurpriseService::class.java
            ).apply {

                putExtra(
                    "celebrationTime",
                    celebrationTarget
                )

                putExtra(
                    "countdownSeconds",
                    0
                )

                putExtra(
                    "quickTest",
                    false
                )
            }

            startForegroundService(intent)

        } catch (e: Exception) {

            ScheduleManager.markError(
                this,
                e.message ?: "Celebration start failed"
            )
        }

        stopSelf()
    }

    private fun removeCountdown() {

        countdownView?.let { view ->

            view.stop()

            try {

                windowManager.removeView(view)

            } catch (_: Exception) {
            }
        }

        countdownView = null
    }

    override fun onDestroy() {

        removeCountdown()

        super.onDestroy()
    }
}
