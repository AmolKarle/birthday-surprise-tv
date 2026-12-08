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
import android.view.WindowManager

class SurpriseService : Service() {

    companion object {

        const val CHANNEL_ID =
            "birthday_celebration"

        const val NOTIFICATION_ID = 2103
    }

    private lateinit var windowManager:
        WindowManager

    private var celebrationView:
        CelebrationView? = null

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
                "Birthday Celebration",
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
                "Birthday Surprise"
            )
            .setContentText(
                "Celebration is running"
            )
            .setSmallIcon(
                android.R.drawable.ic_media_play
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
                "Overlay permission missing"
            )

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

        if (celebrationView != null) {

            return START_NOT_STICKY
        }

        val targetTime =
            intent?.getLongExtra(
                "celebrationTime",
                System.currentTimeMillis()
            ) ?: System.currentTimeMillis()

        try {

            val view = CelebrationView(
                this,
                targetTime
            ) {

                ScheduleManager.markCompleted(
                    this
                )

                stopSelf()
            }

            celebrationView = view

            val params =
                WindowManager.LayoutParams(

                    WindowManager.LayoutParams.MATCH_PARENT,

                    WindowManager.LayoutParams.MATCH_PARENT,

                    WindowManager.LayoutParams
                        .TYPE_APPLICATION_OVERLAY,

                    WindowManager.LayoutParams
                        .FLAG_LAYOUT_IN_SCREEN or

                        WindowManager.LayoutParams
                            .FLAG_KEEP_SCREEN_ON,

                    PixelFormat.TRANSLUCENT
                )

            windowManager.addView(
                view,
                params
            )

            view.isFocusableInTouchMode = true

            view.requestFocus()

            ScheduleManager.markOverlayStarted(
                this
            )

            view.start()

        } catch (e: Exception) {

            ScheduleManager.markError(
                this,
                e.message ?: "Celebration failed"
            )

            stopSelf()
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {

        celebrationView?.let { view ->

            view.stop()

            try {

                windowManager.removeView(view)

            } catch (_: Exception) {
            }
        }

        celebrationView = null

        super.onDestroy()
    }
}
