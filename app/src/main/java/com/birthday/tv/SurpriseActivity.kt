package com.birthday.tv

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class SurpriseActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )

        val prefs = getSharedPreferences(
            "birthday",
            MODE_PRIVATE
        )

        val message = prefs.getString(
            "message",
            "Happy Birthday My Love!"
        )

        val layout = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER

            setPadding(48, 32, 48, 32)

            setBackgroundColor(
                Color.parseColor("#FFF0EB")
            )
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

            text = "Every moment with you is a beautiful memory."

            textSize = 24f
            gravity = Gravity.CENTER

            setTextColor(
                Color.parseColor("#87596A")
            )
        }

        val previewLabel = TextView(this).apply {
            text = "Birthday Screen Preview"
            textSize = 18f
            gravity = Gravity.CENTER

            setTextColor(
                Color.parseColor("#27864A")
            )

            setPadding(0, 24, 0, 24)
        }

        val closeButton = Button(this).apply {
            text = "Back to Settings"
            isAllCaps = false
            textSize = 18f

            setOnClickListener {
                finish()
            }
        }

        layout.addView(cake)
        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(previewLabel)
        layout.addView(closeButton)

        setContentView(layout)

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
    }
}
