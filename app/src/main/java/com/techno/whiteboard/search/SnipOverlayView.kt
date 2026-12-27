package com.techno.whiteboard.search

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min

class SnipOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var isSnipActive = false
        set(value) {
            field = value
            visibility = if (value) VISIBLE else GONE
            selectedRect = null
            invalidate()
        }

    var selectedRect: RectF? = null
        private set

    var onSnipAreaSelected: ((RectF) -> Unit)? = null

    private var startX = 0f
    private var startY = 0f

    private val density = resources.displayMetrics.density

    private val dimPaint = Paint().apply {
        color = Color.parseColor("#99000000") // 60% black dim
        style = Paint.Style.FILL
    }

    private val hintBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E60F172A")
        style = Paint.Style.FILL
    }

    private val hintBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6638BDF8")
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8") // Bright blue
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        pathEffect = DashPathEffect(floatArrayOf(10f * density, 8f * density), 0f)
    }

    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F8FAFC")
        textSize = 12f * density
        isFakeBoldText = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isSnipActive) return false

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                selectedRect = RectF(startX, startY, startX, startY)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val l = min(startX, event.x)
                val t = min(startY, event.y)
                val r = max(startX, event.x)
                val b = max(startY, event.y)
                selectedRect = RectF(l, t, r, b)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                selectedRect?.let { r ->
                    if (r.width() > 30 && r.height() > 30) {
                        onSnipAreaSelected?.invoke(r)
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!isSnipActive) return

        val r = selectedRect
        if (r == null || r.width() < 10) {
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
            drawWrappedHint(canvas, "Drag to crop any area to insert")
        } else {
            // Dim 4 sides around the selected rectangle
            canvas.drawRect(0f, 0f, width.toFloat(), r.top, dimPaint)
            canvas.drawRect(0f, r.bottom, width.toFloat(), height.toFloat(), dimPaint)
            canvas.drawRect(0f, r.top, r.left, r.bottom, dimPaint)
            canvas.drawRect(r.right, r.top, width.toFloat(), r.bottom, dimPaint)
            canvas.drawRect(r, borderPaint)
        }
    }

    internal fun drawWrappedHint(canvas: Canvas, message: String) {
        if (width <= 0 || height <= 0) return
        val outerMargin = 16f * density
        val padH = 14f * density
        val padV = 9f * density
        val maxTextWidth = (width - (outerMargin + padH) * 2f).toInt().coerceAtLeast(1)

        // Adapt text size gently on very narrow windows
        textPaint.textSize = (if (width < (260f * density)) 10.5f else 12f) * density

        val measuredLine = textPaint.measureText(message)
        val layoutWidth = min(measuredLine.toInt() + 2, maxTextWidth).coerceAtLeast(1)
        val layout = StaticLayout.Builder
            .obtain(message, 0, message.length, textPaint, layoutWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(2f * density, 1f)
            .setIncludePad(false)
            .build()

        val pillW = layout.width + padH * 2f
        val pillH = layout.height + padV * 2f
        val left = (width - pillW) / 2f
        val top = (height - pillH) / 2f
        val radius = 12f * density
        val pillRect = RectF(left, top, left + pillW, top + pillH)

        canvas.drawRoundRect(pillRect, radius, radius, hintBgPaint)
        canvas.drawRoundRect(pillRect, radius, radius, hintBorderPaint)

        canvas.save()
        canvas.translate(left + padH, top + padV)
        layout.draw(canvas)
        canvas.restore()
    }
}
