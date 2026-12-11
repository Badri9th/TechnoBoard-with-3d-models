package com.techno.whiteboard.search

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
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

    private val dimPaint = Paint().apply {
        color = Color.parseColor("#99000000") // 60% black dim
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8") // Bright blue
        style = Paint.Style.STROKE
        strokeWidth = 4f
        pathEffect = DashPathEffect(floatArrayOf(15f, 15f), 0f)
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 36f
        textAlign = Paint.Align.CENTER
        setShadowLayer(4f, 2f, 2f, Color.BLACK)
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
            // Draw dim over entire screen with hint
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
            canvas.drawText("Drag your finger to crop any area to insert", width / 2f, height / 2f, textPaint)
        } else {
            // Dim 4 sides around the selected rectangle
            canvas.drawRect(0f, 0f, width.toFloat(), r.top, dimPaint) // Top
            canvas.drawRect(0f, r.bottom, width.toFloat(), height.toFloat(), dimPaint) // Bottom
            canvas.drawRect(0f, r.top, r.left, r.bottom, dimPaint) // Left
            canvas.drawRect(r.right, r.top, width.toFloat(), r.bottom, dimPaint) // Right

            // Border around selected box
            canvas.drawRect(r, borderPaint)
        }
    }
}
