package com.birthday.tv

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class SurpriseService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        createNotificationChannel()

        val notification = Notification.Builder(
            this,
            "birthday_surprise"
        )
            .setContentTitle("Birthday Surprise TV")
            .setContentText("Birthday celebration is active")
            .setSmallIcon(
                android.R.drawable.ic_dialog_info
            )
            .setOngoing(true)
            .build()

        startForeground(101, notification)

        if (Settings.canDrawOverlays(this)) {
            showBirthdayOverlay()
        } else {
            Toast.makeText(
                this,
                "Overlay permission is required",
                Toast.LENGTH_LONG
            ).show()

            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {

        val channel = NotificationChannel(
            "birthday_surprise",
            "Birthday Surprise",
            NotificationManager.IMPORTANCE_LOW
        )

        val manager = getSystemService(
            NOTIFICATION_SERVICE
        ) as NotificationManager

        manager.createNotificationChannel(channel)
    }

    private fun showBirthdayOverlay() {

        if (overlayView != null) return

        windowManager = getSystemService(
            WINDOW_SERVICE
        ) as WindowManager

        val prefs = getSharedPreferences(
            "birthday",
            MODE_PRIVATE
        )

        val message = prefs.getString(
            "message",
            "Happy Birthday My Love!"
        )

        val layout = object : LinearLayout(
            this@SurpriseService
        ) {
            override fun dispatchKeyEvent(
                event: KeyEvent
            ): Boolean {

                if (
                    event.keyCode == KeyEvent.KEYCODE_BACK &&
                    event.action == KeyEvent.ACTION_UP
                ) {
                    stopSelf()
                    return true
                }

                return super.dispatchKeyEvent(event)
            }
        }.apply {

            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER

            setBackgroundColor(
                Color.parseColor("#FFF0EB")
            )

            setPadding(48, 32, 48, 32)

            isFocusable = true
            isFocusableInTouchMode = true
        }

        val cake = TextView(this).apply {
            text = "🎂"
            textSize = 72f
            gravity = Gravity.CENTER
        }

        val title = TextView(this).apply {
            text = message
            textSize = 42f
            gravity = Gravity.CENTER

            setTextColor(
                Color.parseColor("#A33E60")
            )

            setPadding(0, 20, 0, 20)
        }

        val subtitle = TextView(this).apply {
            text = "You make every day beautiful."
            textSize = 24f
            gravity = Gravity.CENTER

            setTextColor(
                Color.parseColor("#87596A")
            )
        }

        val success = TextView(this).apply {
            text = "Scheduled Surprise Test Successful!"
            textSize = 18f
            gravity = Gravity.CENTER

            setTextColor(
                Color.parseColor("#27864A")
            )

            setPadding(0, 24, 0, 24)
        }

        val closeButton = Button(this).apply {
            text = "Close Celebration"
            isAllCaps = false
            textSize = 18f
            isFocusable = true

            setOnClickListener {
                stopSelf()
            }
        }

        layout.addView(cake)
        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(success)
        layout.addView(closeButton)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.CENTER

        try {

            windowManager?.addView(layout, params)
            overlayView = layout

            closeButton.requestFocus()

            title.alpha = 0f
            title.scaleX = 0.8f
            title.scaleY = 0.8f

            title.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(1500)
                .start()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "TV blocked the birthday overlay",
                Toast.LENGTH_LONG
            ).show()

            stopSelf()
        }
    }

    override fun onDestroy() {

        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }

        overlayView = null

        stopForeground(STOP_FOREGROUND_REMOVE)

        super.onDestroy()
    }
}
