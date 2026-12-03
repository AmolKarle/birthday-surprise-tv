package com.birthday.tv

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.WindowManager

class SurpriseActivity : Activity() {

    private var celebrationView: CelebrationView? = null

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        val countdown = intent.getIntExtra(
            "previewCountdown", 5
        )

        val view = CelebrationView(
            this,
            System.currentTimeMillis() +
                countdown * 1000L
        ) {
            finish()
        }

        celebrationView = view

        setContentView(view)

        view.requestFocus()

        view.start()
    }

    override fun onDestroy() {

        celebrationView?.stop()

        celebrationView = null

        super.onDestroy()
    }
}
