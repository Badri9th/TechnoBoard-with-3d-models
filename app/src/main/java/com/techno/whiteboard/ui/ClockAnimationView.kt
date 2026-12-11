package com.techno.whiteboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Animated Analog Clock Face for the Floating Timer.
 * Features a circular dial with hour ticks, static hour/minute hands,
 * and an animated sweeping second hand that syncs with stopwatch/countdown progress.
 */
class ClockAnimationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density

    // Paints
    private val dialBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#0B1329")
    }

    private val dialRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = Color.parseColor("#2A3B53")
    }

    private val tickMajorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#64748B")
    }

    private val tickMinorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#475569")
    }

    private val hourHandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#94A3B8")
    }

    private val minuteHandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#CBD5E1")
    }

    private val secondHandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#38BDF8") // Cyan default for stopwatch
    }

    private val centerHubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#38BDF8")
    }

    private val activeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        color = Color.parseColor("#4438BDF8")
    }

    // State
    var secondHandAngle: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    var isRunning: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    var accentColor: Int = Color.parseColor("#38BDF8")
        set(value) {
            field = value
            secondHandPaint.color = value
            centerHubPaint.color = value
            activeGlowPaint.color = Color.argb(60, Color.red(value), Color.green(value), Color.blue(value))
            invalidate()
        }

    fun updateTime(elapsedOrRemainingMs: Long, running: Boolean, isCountdown: Boolean = false) {
        isRunning = running
        val secondsProgress = (elapsedOrRemainingMs % 60000L).toFloat() / 60000f
        secondHandAngle = if (isCountdown) {
            (1f - secondsProgress) * 360f
        } else {
            secondsProgress * 360f
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val cx = width / 2f
        val cy = height / 2f
        val radius = (min(width, height) / 2f) - (3f * density)
        if (radius <= 0) return

        // 1. Draw Dial Background & Outer Ring
        canvas.drawCircle(cx, cy, radius, dialBgPaint)
        canvas.drawCircle(cx, cy, radius, dialRingPaint)

        // If running, draw subtle animated accent ring
        if (isRunning) {
            canvas.drawCircle(cx, cy, radius - (1f * density), activeGlowPaint)
        }

        // 2. Draw 12 Hour Ticks
        for (i in 0 until 12) {
            val angleDeg = i * 30.0 - 90.0
            val angleRad = Math.toRadians(angleDeg)
            val isMajor = (i % 3 == 0)

            if (isMajor) {
                val startR = radius - (6f * density)
                val endR = radius - (2f * density)
                val x1 = (cx + startR * cos(angleRad)).toFloat()
                val y1 = (cy + startR * sin(angleRad)).toFloat()
                val x2 = (cx + endR * cos(angleRad)).toFloat()
                val y2 = (cy + endR * sin(angleRad)).toFloat()
                canvas.drawLine(x1, y1, x2, y2, tickMajorPaint)
            } else {
                val dotR = radius - (4f * density)
                val dotX = (cx + dotR * cos(angleRad)).toFloat()
                val dotY = (cy + dotR * sin(angleRad)).toFloat()
                canvas.drawCircle(dotX, dotY, 1.2f * density, tickMinorPaint)
            }
        }

        // 3. Hour Hand (pointing roughly at 10 o'clock)
        val hourAngleRad = Math.toRadians(300.0 - 90.0)
        val hourLen = radius * 0.42f
        canvas.drawLine(
            cx, cy,
            (cx + hourLen * cos(hourAngleRad)).toFloat(),
            (cy + hourLen * sin(hourAngleRad)).toFloat(),
            hourHandPaint
        )

        // 4. Minute Hand (pointing roughly at 2 o'clock)
        val minAngleRad = Math.toRadians(60.0 - 90.0)
        val minLen = radius * 0.62f
        canvas.drawLine(
            cx, cy,
            (cx + minLen * cos(minAngleRad)).toFloat(),
            (cy + minLen * sin(minAngleRad)).toFloat(),
            minuteHandPaint
        )

        // 5. Dynamic Second Hand (sweeps with timer progress)
        val secRad = Math.toRadians((secondHandAngle - 90.0).toDouble())
        val secLen = radius * 0.78f
        val tailLen = radius * 0.18f

        // Draw counter-tail
        val tailX = (cx - tailLen * cos(secRad)).toFloat()
        val tailY = (cy - tailLen * sin(secRad)).toFloat()
        val tipX = (cx + secLen * cos(secRad)).toFloat()
        val tipY = (cy + secLen * sin(secRad)).toFloat()

        canvas.drawLine(tailX, tailY, tipX, tipY, secondHandPaint)

        // 6. Center Hub Dot
        canvas.drawCircle(cx, cy, 3.2f * density, centerHubPaint)
    }
}
