package com.birthday.tv

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.LinearGradient
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.sin
import kotlin.math.cos
import kotlin.random.Random

class AnimatedBackgroundView(
    context: Context,
    private var theme: CelebrationTheme
) : View(context) {

    private val paint = Paint(
        Paint.ANTI_ALIAS_FLAG
    )

    private data class Particle(
        var x: Float,
        var y: Float,
        val size: Float,
        val speed: Float,
        val alpha: Int,
        val phase: Float
    )

    private val particles = List(55) {

        Particle(
            x = Random.nextFloat(),
            y = Random.nextFloat(),
            size = 8f + Random.nextFloat() * 28f,
            speed = 0.025f +
                Random.nextFloat() * 0.055f,
            alpha = Random.nextInt(45, 170),
            phase = Random.nextFloat() * 6.28f
        )
    }

    private var gradient: LinearGradient? = null

    private var lastFrame = 0L

    fun setTheme(value: CelebrationTheme) {

        theme = value

        updateGradient()

        invalidate()
    }

    private fun updateGradient() {

        if (width <= 0 || height <= 0) return

        gradient = LinearGradient(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            theme.background,
            theme.gradient,
            Shader.TileMode.CLAMP
        )
    }

    override fun onSizeChanged(
        w: Int,
        h: Int,
        oldw: Int,
        oldh: Int
    ) {

        super.onSizeChanged(w, h, oldw, oldh)

        updateGradient()
    }

    override fun onDraw(canvas: Canvas) {

        super.onDraw(canvas)

        val now = SystemClock.uptimeMillis()

        val dt = if (lastFrame == 0L) {
            0f
        } else {
            ((now - lastFrame) / 1000f)
                .coerceIn(0f, 0.05f)
        }

        lastFrame = now

        paint.alpha = 255
        paint.shader = gradient

        canvas.drawRect(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            paint
        )

        paint.shader = null

        val scale =
            (height / 1080f).coerceAtLeast(0.4f)

        particles.forEachIndexed { index, p ->

            val falling =
                theme.particle == "petal" ||
                theme.particle == "confetti"

            p.y += if (falling) {
                p.speed * dt
            } else {
                -p.speed * dt
            }

            if (p.y < -0.1f) p.y = 1.1f

            if (p.y > 1.1f) p.y = -0.1f

            val wave = sin(
                now / 1800.0 + p.phase
            ).toFloat()

            val x =
                p.x * width + wave * 25f * scale

            val y = p.y * height

            val size = p.size * scale

            paint.color = if (index % 3 == 0) {
                theme.primary
            } else {
                theme.secondary
            }

            paint.alpha = p.alpha

            when (theme.particle) {

                "heart" -> {
                    drawHeart(canvas, x, y, size)
                }

                "star" -> {
                    drawStar(canvas, x, y, size)
                }

                "petal" -> {

                    canvas.save()

                    canvas.rotate(
                        wave * 60f,
                        x,
                        y
                    )

                    canvas.drawOval(
                        x - size / 2,
                        y - size,
                        x + size / 2,
                        y + size,
                        paint
                    )

                    canvas.restore()
                }

                "confetti" -> {

                    canvas.save()

                    canvas.rotate(
                        wave * 180f,
                        x,
                        y
                    )

                    canvas.drawRect(
                        x,
                        y,
                        x + size / 2,
                        y + size,
                        paint
                    )

                    canvas.restore()
                }

                else -> {

                    canvas.drawCircle(
                        x,
                        y,
                        size / 5,
                        paint
                    )
                }
            }
        }

        paint.alpha = 255

        if (isShown && isAttachedToWindow) {
            postInvalidateOnAnimation()
        }
    }

    private fun drawHeart(
        canvas: Canvas,
        x: Float,
        y: Float,
        size: Float
    ) {

        val path = Path()

        path.moveTo(x, y + size)

        path.cubicTo(
            x - size * 2,
            y - size * 0.2f,
            x - size,
            y - size * 1.6f,
            x,
            y - size * 0.6f
        )

        path.cubicTo(
            x + size,
            y - size * 1.6f,
            x + size * 2,
            y - size * 0.2f,
            x,
            y + size
        )

        path.close()

        canvas.drawPath(path, paint)
    }

    private fun drawStar(
        canvas: Canvas,
        x: Float,
        y: Float,
        size: Float
    ) {

        val path = Path()

        for (i in 0 until 10) {

            val angle =
                Math.PI * i / 5 - Math.PI / 2

            val radius = if (i % 2 == 0) {
                size
            } else {
                size / 2.5f
            }

            val px = x +
                cos(angle).toFloat() * radius

            val py = y +
                sin(angle).toFloat() * radius

            if (i == 0) {
                path.moveTo(px, py)
            } else {
                path.lineTo(px, py)
            }
        }

        path.close()

        canvas.drawPath(path, paint)
    }

    override fun onAttachedToWindow() {

        super.onAttachedToWindow()

        lastFrame = 0L

        invalidate()
    }
}
