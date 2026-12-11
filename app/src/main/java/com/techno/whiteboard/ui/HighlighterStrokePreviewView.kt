package com.techno.whiteboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.techno.whiteboard.model.PenStyle
import kotlin.math.max
import kotlin.math.sin

class HighlighterStrokePreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var isLaserMode: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    var lineStyle: PenStyle = PenStyle.NORMAL
        set(value) {
            field = value
            invalidate()
        }

    var strokeThickness: Float = 32f
        set(value) {
            field = value.coerceIn(4f, 100f)
            invalidate()
        }

    var strokeColor: Int = Color.parseColor("#FACC15")
        set(value) {
            field = value
            invalidate()
        }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.parseColor("#334155")
    }

    private val sampleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = 14f * resources.displayMetrics.density
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.05f
    }

    private val sampleLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.parseColor("#1E293B")
    }

    private val highlighterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val laserGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val laserCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val laserCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val laserDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val bgRect = RectF()
    private val strokePath = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        bgRect.set(2f, 2f, w - 2f, h - 2f)
        val cornerRadius = 12f * resources.displayMetrics.density
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, bgPaint)
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, borderPaint)

        val centerY = h / 2f
        val padX = 28f * resources.displayMetrics.density
        val startX = padX
        val endX = w - padX

        // 1. Draw underlying note lines & text (so highlighter transparency is obvious)
        canvas.drawLine(startX, centerY - 10f, endX, centerY - 10f, sampleLinePaint)
        canvas.drawLine(startX, centerY + 10f, endX, centerY + 10f, sampleLinePaint)
        canvas.drawText("Whiteboard Note Sample", w / 2f, centerY + 5f, sampleTextPaint)

        // 2. Build S-curve path for the stroke
        val spanX = endX - startX
        val waveAmplitude = 8f * resources.displayMetrics.density

        strokePath.reset()
        strokePath.moveTo(startX, centerY)
        strokePath.cubicTo(
            startX + spanX * 0.28f, centerY - waveAmplitude,
            startX + spanX * 0.72f, centerY + waveAmplitude,
            endX, centerY
        )

        if (!isLaserMode) {
            // HIGHLIGHTER: Wide semi-transparent marker
            highlighterPaint.color = strokeColor
            highlighterPaint.alpha = 115
            highlighterPaint.strokeWidth = strokeThickness

            if (lineStyle == PenStyle.WAVY) {
                // Multi-crest sinusoidal wavy ribbon across the sample text
                val wavyPath = Path()
                val spanW = endX - startX
                val wavelength = 36f * resources.displayMetrics.density
                val amplitude = 6f * resources.displayMetrics.density
                val step = 3f
                var isFirst = true
                val numSteps = max(1, (spanW / step).toInt())
                for (s in 0..numSteps) {
                    val x = startX + (s.toFloat() / numSteps) * spanW
                    val y = centerY + amplitude * sin(2.0 * Math.PI * (x - startX) / wavelength).toFloat()
                    if (isFirst) {
                        wavyPath.moveTo(x, y)
                        isFirst = false
                    } else {
                        wavyPath.lineTo(x, y)
                    }
                }
                highlighterPaint.pathEffect = null
                canvas.drawPath(wavyPath, highlighterPaint)
            } else if (lineStyle == PenStyle.DOTTED) {
                // Round dots with DashPathEffect
                val dotInterval = max(strokeThickness * 2.2f, 16f)
                highlighterPaint.pathEffect = DashPathEffect(floatArrayOf(0.1f, dotInterval), 0f)
                canvas.drawPath(strokePath, highlighterPaint)
                highlighterPaint.pathEffect = null
            } else {
                // Simple straight/gentle line
                highlighterPaint.pathEffect = null
                canvas.drawPath(strokePath, highlighterPaint)
            }
        } else {
            // LASER PEN: Intense glowing beam with white core
            val laserColor = strokeColor
            val baseWidth = strokeThickness.coerceIn(8f, 24f)

            // Outer neon glow
            laserGlowPaint.color = laserColor
            laserGlowPaint.alpha = 120
            laserGlowPaint.strokeWidth = baseWidth * 2.4f
            canvas.drawPath(strokePath, laserGlowPaint)

            // Core beam
            laserCorePaint.color = laserColor
            laserCorePaint.alpha = 255
            laserCorePaint.strokeWidth = baseWidth * 1.0f
            canvas.drawPath(strokePath, laserCorePaint)

            // Hot white center line
            laserCenterPaint.color = Color.WHITE
            laserCenterPaint.alpha = 230
            laserCenterPaint.strokeWidth = baseWidth * 0.38f
            canvas.drawPath(strokePath, laserCenterPaint)

            // Glowing tip spark
            laserDotPaint.color = laserColor
            laserDotPaint.alpha = 130
            canvas.drawCircle(endX, centerY, baseWidth * 1.6f, laserDotPaint)

            laserDotPaint.alpha = 255
            canvas.drawCircle(endX, centerY, baseWidth * 0.9f, laserDotPaint)

            laserDotPaint.color = Color.WHITE
            laserDotPaint.alpha = 240
            canvas.drawCircle(endX, centerY, baseWidth * 0.4f, laserDotPaint)
        }
    }
}
