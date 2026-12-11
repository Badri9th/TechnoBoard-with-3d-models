package com.techno.whiteboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ComposeShader
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class ColorWheelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val wheelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.parseColor("#334155")
    }

    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var cx = 0f
    private var cy = 0f
    private var radius = 0f

    private var selectorX = 0f
    private var selectorY = 0f

    private var currentHue = 0f
    private var currentSat = 0f
    var brightness = 1.0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            updateCurrentColor()
            invalidate()
        }

    var currentColor = Color.RED
        private set

    var onColorChanged: ((Int) -> Unit)? = null

    private var shaderNeedUpdate = true

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        cx = w / 2f
        cy = h / 2f
        radius = min(cx, cy) - 14f
        shaderNeedUpdate = true
        updateSelectorFromColor()
    }

    private fun updateShader() {
        if (radius <= 0f) return

        val sweepColors = intArrayOf(
            Color.RED,
            Color.YELLOW,
            Color.GREEN,
            Color.CYAN,
            Color.BLUE,
            Color.MAGENTA,
            Color.RED
        )
        val sweepGradient = SweepGradient(cx, cy, sweepColors, null)
        val radialGradient = RadialGradient(
            cx, cy, radius,
            Color.WHITE, Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        wheelPaint.shader = ComposeShader(sweepGradient, radialGradient, PorterDuff.Mode.SRC_OVER)
        shaderNeedUpdate = false
    }

    fun setColor(color: Int) {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        currentHue = hsv[0]
        if (hsv[2] >= 0.15f) {
            currentSat = hsv[1]
        }
        // Do not force brightness to 0; keep full brightness (1.0f) by default so wheel is always colorful
        currentColor = color
        updateSelectorFromColor()
        invalidate()
    }

    private fun updateSelectorFromColor() {
        if (radius <= 0f) return
        val angleRad = Math.toRadians(currentHue.toDouble())
        val dist = currentSat * radius
        selectorX = (cx + dist * cos(angleRad)).toFloat()
        selectorY = (cy + dist * sin(angleRad)).toFloat()
    }

    private fun updateCurrentColor() {
        val hsv = floatArrayOf(currentHue, currentSat, brightness)
        currentColor = Color.HSVToColor(hsv)
        onColorChanged?.invoke(currentColor)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (radius <= 0f) return

        if (shaderNeedUpdate || wheelPaint.shader == null) {
            updateShader()
        }

        // 1. Draw Hue-Saturation Wheel
        canvas.drawCircle(cx, cy, radius, wheelPaint)

        // 2. Dim if brightness < 1.0f
        if (brightness < 1.0f) {
            darkPaint.color = Color.BLACK
            darkPaint.alpha = ((1f - brightness) * 255).toInt()
            canvas.drawCircle(cx, cy, radius, darkPaint)
        }

        // 3. Draw Border
        canvas.drawCircle(cx, cy, radius, borderPaint)

        // 4. Draw Selector Thumb
        // Outer white ring
        thumbPaint.style = Paint.Style.STROKE
        thumbPaint.strokeWidth = 3.5f
        thumbPaint.color = Color.WHITE
        canvas.drawCircle(selectorX, selectorY, 11f, thumbPaint)

        // Black outer ring
        thumbPaint.strokeWidth = 1.5f
        thumbPaint.color = Color.BLACK
        canvas.drawCircle(selectorX, selectorY, 13f, thumbPaint)

        // Inner color fill
        thumbPaint.style = Paint.Style.FILL
        thumbPaint.color = currentColor
        canvas.drawCircle(selectorX, selectorY, 8f, thumbPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)

                val dx = event.x - cx
                val dy = event.y - cy
                val dist = sqrt(dx * dx + dy * dy)
                val angleRad = atan2(dy.toDouble(), dx.toDouble())
                val angleDeg = (Math.toDegrees(angleRad).toFloat() + 360f) % 360f

                currentHue = angleDeg
                currentSat = (dist / radius).coerceIn(0f, 1f)

                val clampedDist = dist.coerceAtMost(radius)
                selectorX = (cx + clampedDist * cos(angleRad)).toFloat()
                selectorY = (cy + clampedDist * sin(angleRad)).toFloat()

                updateCurrentColor()
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
