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
import com.techno.whiteboard.model.EraserMode
import kotlin.math.max

class EraserPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var eraserMode: EraserMode = EraserMode.PIXEL
        set(value) {
            field = value
            invalidate()
        }

    var eraserRadius: Float = 35f
        set(value) {
            field = value.coerceIn(8f, 150f)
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

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = 12f * resources.displayMetrics.density
        textAlign = Paint.Align.CENTER
    }

    private val bgRect = RectF()
    private val pathLeft = Path()
    private val pathRight = Path()
    private val lassoPath = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        bgRect.set(2f, 2f, w - 2f, h - 2f)
        val density = resources.displayMetrics.density
        val cornerRadius = 12f * density
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, bgPaint)
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, borderPaint)

        val cx = w / 2f
        val cy = h / 2f - 8f * density
        val previewRadius = (eraserRadius * density * 0.45f).coerceIn(12f * density, (h * 0.36f))

        when (eraserMode) {
            EraserMode.PIXEL -> {
                // Draw a cyan stroke cut in the middle by the eraser circle
                strokePaint.color = Color.parseColor("#38BDF8")
                strokePaint.strokeWidth = 10f * density
                strokePaint.pathEffect = null

                pathLeft.reset()
                pathLeft.moveTo(24f * density, cy)
                pathLeft.lineTo(cx - previewRadius - 4f, cy)
                canvas.drawPath(pathLeft, strokePaint)

                pathRight.reset()
                pathRight.moveTo(cx + previewRadius + 4f, cy)
                pathRight.lineTo(w - 24f * density, cy)
                canvas.drawPath(pathRight, strokePaint)

                // Draw dashed translucent pixel eraser circle
                fillPaint.color = Color.parseColor("#2238BDF8")
                canvas.drawCircle(cx, cy, previewRadius, fillPaint)

                ringPaint.color = Color.parseColor("#38BDF8")
                ringPaint.strokeWidth = 2f * density
                ringPaint.pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
                canvas.drawCircle(cx, cy, previewRadius, ringPaint)

                // Center crosshair dot
                fillPaint.color = Color.parseColor("#38BDF8")
                canvas.drawCircle(cx, cy, 3f * density, fillPaint)

                textPaint.color = Color.parseColor("#38BDF8")
                canvas.drawText("Pixel Mode: Erases parts under cursor", cx, h - 10f * density, textPaint)
            }
            EraserMode.ELEMENT -> {
                // Draw full stroke highlighted in amber with delete aura
                strokePaint.color = Color.parseColor("#F59E0B")
                strokePaint.strokeWidth = 10f * density
                strokePaint.pathEffect = null
                canvas.drawLine(24f * density, cy, w - 24f * density, cy, strokePaint)

                // Draw Element delete ring around center
                fillPaint.color = Color.parseColor("#25F59E0B")
                canvas.drawCircle(cx, cy, previewRadius, fillPaint)

                ringPaint.color = Color.parseColor("#F59E0B")
                ringPaint.strokeWidth = 2.5f * density
                ringPaint.pathEffect = null
                canvas.drawCircle(cx, cy, previewRadius, ringPaint)

                // Center delete lightning/X mark
                val xSize = previewRadius * 0.45f
                ringPaint.color = Color.parseColor("#FCD34D")
                ringPaint.strokeWidth = 3f * density
                canvas.drawLine(cx - xSize, cy - xSize, cx + xSize, cy + xSize, ringPaint)
                canvas.drawLine(cx + xSize, cy - xSize, cx - xSize, cy + xSize, ringPaint)

                textPaint.color = Color.parseColor("#F59E0B")
                canvas.drawText("Element Mode: Deletes whole stroke on touch", cx, h - 10f * density, textPaint)
            }
            EraserMode.SELECTION -> {
                // Draw two strokes inside a lasso loop
                strokePaint.color = Color.parseColor("#94A3B8")
                strokePaint.strokeWidth = 6f * density
                strokePaint.pathEffect = null
                canvas.drawLine(cx - 50f * density, cy - 12f * density, cx + 50f * density, cy - 12f * density, strokePaint)
                canvas.drawLine(cx - 35f * density, cy + 12f * density, cx + 40f * density, cy + 12f * density, strokePaint)

                // Draw lasso oval/polygon with red dashed boundary
                val lassoW = max(previewRadius * 1.5f, 40f * density)
                val lassoH = max(previewRadius * 1.1f, 26f * density)
                val lassoRect = RectF(cx - lassoW, cy - lassoH, cx + lassoW, cy + lassoH)

                fillPaint.color = Color.parseColor("#25EF4444")
                canvas.drawRoundRect(lassoRect, 18f * density, 18f * density, fillPaint)

                ringPaint.color = Color.parseColor("#EF4444")
                ringPaint.strokeWidth = 2.5f * density
                ringPaint.pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
                canvas.drawRoundRect(lassoRect, 18f * density, 18f * density, ringPaint)

                textPaint.color = Color.parseColor("#EF4444")
                canvas.drawText("Selection Mode: Enclose any area to wipe", cx, h - 10f * density, textPaint)
            }
        }
    }
}
