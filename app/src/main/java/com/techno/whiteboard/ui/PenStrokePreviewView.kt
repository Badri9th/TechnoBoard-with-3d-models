package com.techno.whiteboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import com.techno.whiteboard.model.DrawingPoint
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.PenStyle
import com.techno.whiteboard.model.ToolType
import kotlin.math.max

class PenStrokePreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var penStyle: PenStyle = PenStyle.NORMAL
        set(value) {
            field = value
            invalidate()
        }

    var strokeThickness: Float = 8f
        set(value) {
            field = value.coerceIn(1f, 80f)
            invalidate()
        }

    var strokeColor: Int = Color.WHITE
        set(value) {
            field = value
            invalidate()
        }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val bgRect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        bgRect.set(2f, 2f, w - 2f, h - 2f)

        // Adaptive background for high contrast
        val lum = ColorUtils.calculateLuminance(strokeColor)
        val isStrokeDark = lum < 0.25
        if (isStrokeDark) {
            bgPaint.color = Color.parseColor("#F1F5F9") // Light slate for dark ink
            borderPaint.color = Color.parseColor("#CBD5E1")
        } else {
            bgPaint.color = Color.parseColor("#0F172A") // Deep navy for light/vibrant ink
            borderPaint.color = Color.parseColor("#334155")
        }

        val cornerRadius = 12f * resources.displayMetrics.density
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, bgPaint)
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, borderPaint)

        // Generate sample S-curve points across preview area
        val padX = 24f * resources.displayMetrics.density
        val startX = padX
        val endX = w - padX
        val spanX = endX - startX
        val centerY = h / 2f
        val waveAmplitude = (h * 0.18f).coerceAtMost(16f * resources.displayMetrics.density)

        val samplePoints = listOf(
            DrawingPoint(startX, centerY),
            DrawingPoint(startX + spanX * 0.20f, centerY - waveAmplitude),
            DrawingPoint(startX + spanX * 0.45f, centerY + waveAmplitude * 0.5f),
            DrawingPoint(startX + spanX * 0.75f, centerY - waveAmplitude * 0.7f),
            DrawingPoint(endX, centerY)
        )

        val previewStroke = DrawingStroke(
            points = samplePoints.toMutableList(),
            color = strokeColor,
            strokeWidth = strokeThickness,
            toolType = ToolType.PEN,
            penStyle = penStyle
        )

        strokePaint.color = strokeColor
        strokePaint.strokeWidth = strokeThickness

        if (penStyle == PenStyle.DOTTED) {
            val dotSpacing = max(strokeThickness * 2.5f, 14f)
            strokePaint.strokeCap = Paint.Cap.ROUND
            strokePaint.pathEffect = DashPathEffect(floatArrayOf(0.1f, dotSpacing), 0f)
        } else {
            strokePaint.strokeCap = Paint.Cap.ROUND
            strokePaint.pathEffect = null
        }

        canvas.drawPath(previewStroke.getPath(), strokePaint)
        strokePaint.pathEffect = null
    }
}
