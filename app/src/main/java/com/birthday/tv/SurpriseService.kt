package com.birthday.tv

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager

class SurpriseService : Service() {

    private var windowManager: WindowManager? = null
    private var celebrationView: CelebrationView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        val manager = getSystemService(
            NOTIFICATION_SERVICE
        ) as NotificationManager

        manager.createNotificationChannel(
            NotificationChannel(
                "birthday_surprise",
                "Birthday Surprise",
                NotificationManager.IMPORTANCE_LOW
            )
        )

        val notification = Notification.Builder(
            this,
            "birthday_surprise"
        )
            .setContentTitle("Birthday Surprise TV")
            .setContentText("Celebration is active")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()

        startForeground(101, notification)

        if (!Settings.canDrawOverlays(this)) {

            ScheduleManager.markError(
                this,
                "Overlay permission is missing."
            )

            stopSelf()

            return START_NOT_STICKY
        }

        if (celebrationView != null) {
            return START_NOT_STICKY
        }

        val targetTime = intent?.getLongExtra(
            "celebrationTime",
            System.currentTimeMillis()
        ) ?: System.currentTimeMillis()

        try {

            windowManager = getSystemService(
                WINDOW_SERVICE
            ) as WindowManager

            val view = CelebrationView(
                this,
                targetTime
            ) {

                ScheduleManager.markCompleted(this)

                stopSelf()
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT
            )

            params.gravity = Gravity.CENTER

            windowManager?.addView(view, params)

            celebrationView = view

            view.requestFocus()

            ScheduleManager.markOverlayStarted(this)

            view.start()

        } catch (e: Exception) {

            ScheduleManager.markError(
                this,
                e.message ?: "Unable to display celebration"
            )

            stopSelf()
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {

        celebrationView?.let { view ->

            view.stop()

            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }

        celebrationView = null

        stopForeground(STOP_FOREGROUND_REMOVE)

        super.onDestroy()
    }
}
