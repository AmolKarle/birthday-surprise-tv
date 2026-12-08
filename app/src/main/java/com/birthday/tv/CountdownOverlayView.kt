package com.birthday.tv

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class CountdownOverlayView(
    context: Context,
    private val targetTime: Long,
    private val config: CelebrationConfig,
    private val onFinished: () -> Unit
) : LinearLayout(context) {

    private val handler =
        Handler(Looper.getMainLooper())

    private val theme =
        ThemeManager.getTheme(
            config.selectedTheme
        )

    private var finished = false

    private val timer = TextView(context)

    private val heart = TextView(context)

    private fun dp(value: Int): Int {

        return (
            value *
            resources.displayMetrics.density
        ).toInt()
    }

    init {

        orientation = VERTICAL

        gravity = Gravity.CENTER

        setPadding(
            dp(18),
            dp(10),
            dp(18),
            dp(10)
        )

        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                theme.background,
                theme.gradient
            )
        ).apply {

            cornerRadius = dp(14).toFloat()

            setStroke(
                dp(1),
                theme.primary
            )

            alpha = (
                config.countdownOpacity * 255
            ).toInt()
        }

        if (config.countdownShowTitle) {

            addView(
                TextView(context).apply {

                    text = config.countdownTitle

                    textSize = 12f

                    gravity = Gravity.CENTER

                    setTextColor(theme.primary)
                }
            )
        }

        timer.apply {

            textSize = when (
                config.countdownSize
            ) {

                "small" -> 28f

                "large" -> 54f

                else -> 40f
            }

            gravity = Gravity.CENTER

            typeface = Typeface.MONOSPACE

            setTextColor(theme.text)
        }

        addView(timer)

        if (config.countdownShowHearts) {

            heart.apply {

                text = "♡  ♥  ♡"

                textSize = 16f

                gravity = Gravity.CENTER

                setTextColor(theme.secondary)
            }

            addView(heart)
        }
    }

    private val tick = object : Runnable {

        override fun run() {

            if (finished) return

            val remainingMs = (
                targetTime -
                    System.currentTimeMillis()
            ).coerceAtLeast(0L)

            val seconds =
                (remainingMs + 999L) / 1000L

            val hours = seconds / 3600

            val minutes =
                (seconds % 3600) / 60

            val secs = seconds % 60

            timer.text = if (hours > 0) {

                String.format(
                    Locale.US,
                    "%02d:%02d:%02d",
                    hours,
                    minutes,
                    secs
                )

            } else {

                String.format(
                    Locale.US,
                    "%02d:%02d",
                    minutes,
                    secs
                )
            }

            if (
                seconds <=
                config.heartbeatLastSeconds
            ) {

                timer.setTextColor(
                    Color.parseColor("#FF9EBB")
                )

                val scale = if (
                    remainingMs % 1000 < 500
                ) {
                    1.08f
                } else {
                    1f
                }

                timer.scaleX = scale

                timer.scaleY = scale
            }

            if (remainingMs <= 0) {

                finished = true

                onFinished()

                return
            }

            handler.postDelayed(this, 100L)
        }
    }

    fun start() {

        handler.removeCallbacks(tick)

        finished = false

        handler.post(tick)
    }

    fun stop() {

        finished = true

        handler.removeCallbacks(tick)
    }

    override fun onDetachedFromWindow() {

        stop()

        super.onDetachedFromWindow()
    }
}
