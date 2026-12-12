package com.techno.whiteboard.shapes

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws a crisp miniature preview icon for any ShapePackEntry ID.
 */
class ShapeThumbnailView(
    context: Context,
    private val shapeId: String
) : View(context) {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 3f * resources.displayMetrics.density
        val l = pad
        val t = pad
        val r = width - pad
        val b = height - pad
        if (r <= l || b <= t) return
        val cx = (l + r) / 2f
        val cy = (t + b) / 2f
        val rx = (r - l) / 2f
        val ry = (b - t) / 2f
        val rad = minOf(rx, ry)

        strokePaint.pathEffect = null
        path.reset()

        when (shapeId) {
            "LINE" -> canvas.drawLine(l, b, r, t, strokePaint)
            "DASHED_LINE" -> {
                strokePaint.pathEffect = DashPathEffect(floatArrayOf(6f, 4f), 0f)
                canvas.drawLine(l, cy, r, cy, strokePaint)
            }
            "DOTTED_LINE" -> {
                strokePaint.pathEffect = DashPathEffect(floatArrayOf(2f, 5f), 0f)
                canvas.drawLine(l, cy, r, cy, strokePaint)
            }
            "RAY", "ARROW", "BLOCK_ARROW_RIGHT" -> {
                canvas.drawLine(l, cy, r - 3f, cy, strokePaint)
                path.moveTo(r - 8f, cy - 5f)
                path.lineTo(r, cy)
                path.lineTo(r - 8f, cy + 5f)
                canvas.drawPath(path, strokePaint)
            }
            "DOUBLE_ARROW", "CURVED_DOUBLE_ARROW" -> {
                canvas.drawLine(l + 2f, cy, r - 2f, cy, strokePaint)
                path.moveTo(l + 7f, cy - 4f); path.lineTo(l, cy); path.lineTo(l + 7f, cy + 4f)
                path.moveTo(r - 7f, cy - 4f); path.lineTo(r, cy); path.lineTo(r - 7f, cy + 4f)
                canvas.drawPath(path, strokePaint)
            }
            "CURVED_ARROW", "RETURN_ARROW" -> {
                path.moveTo(l, b - 2f)
                path.quadTo(cx, t - 2f, r - 2f, cy)
                canvas.drawPath(path, strokePaint)
                canvas.drawLine(r - 7f, cy - 4f, r - 2f, cy, strokePaint)
                canvas.drawLine(r - 7f, cy + 4f, r - 2f, cy, strokePaint)
            }
            "ZIGZAG_LINE" -> {
                path.moveTo(l, b); path.lineTo(l + (r - l) * 0.33f, t)
                path.lineTo(l + (r - l) * 0.66f, b); path.lineTo(r, t)
                canvas.drawPath(path, strokePaint)
            }
            "WAVE_LINE" -> {
                path.moveTo(l, cy)
                path.quadTo(l + (r - l) * 0.25f, t, cx, cy)
                path.quadTo(l + (r - l) * 0.75f, b, r, cy)
                canvas.drawPath(path, strokePaint)
            }
            "CIRCLE", "INFO_CIRCLE" -> canvas.drawCircle(cx, cy, rad, strokePaint)
            "OVAL", "CAPSULE", "FLOW_TERMINATOR" -> {
                rect.set(l, t + ry * 0.2f, r, b - ry * 0.2f)
                canvas.drawRoundRect(rect, ry, ry, strokePaint)
            }
            "SEMICIRCLE" -> {
                rect.set(l, t, r, b + ry * 0.4f)
                canvas.drawArc(rect, 180f, 180f, true, strokePaint)
            }
            "QUARTER_CIRCLE" -> {
                rect.set(l - rx, t, r, b + ry)
                canvas.drawArc(rect, 270f, 90f, true, strokePaint)
            }
            "TRIANGLE", "ISOSCELES_TRIANGLE", "OBTUSE_TRIANGLE", "WARNING_TRIANGLE" -> {
                path.moveTo(cx, t); path.lineTo(r, b); path.lineTo(l, b); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "RIGHT_TRIANGLE" -> {
                path.moveTo(l, t); path.lineTo(l, b); path.lineTo(r, b); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "SQUARE", "ROUNDED_SQUARE" -> {
                rect.set(cx - rad, cy - rad, cx + rad, cy + rad)
                val cr = if (shapeId == "ROUNDED_SQUARE") 4f else 0f
                canvas.drawRoundRect(rect, cr, cr, strokePaint)
            }
            "RECTANGLE", "ROUNDED_RECTANGLE", "FLOW_PROCESS", "FLOW_SUBROUTINE" -> {
                rect.set(l, t + 2f, r, b - 2f)
                val cr = if (shapeId == "ROUNDED_RECTANGLE") 5f else 0f
                canvas.drawRoundRect(rect, cr, cr, strokePaint)
            }
            "DIAMOND", "FLOW_DECISION", "KITE" -> {
                path.moveTo(cx, t); path.lineTo(r, cy); path.lineTo(cx, b); path.lineTo(l, cy); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "PARALLELOGRAM", "FLOW_DATA" -> {
                val off = (r - l) * 0.2f
                path.moveTo(l + off, t); path.lineTo(r, t); path.lineTo(r - off, b); path.lineTo(l, b); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "TRAPEZOID" -> {
                val off = (r - l) * 0.2f
                path.moveTo(l + off, t); path.lineTo(r - off, t); path.lineTo(r, b); path.lineTo(l, b); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "PENTAGON" -> drawPolygon(canvas, cx, cy, rad, 5)
            "HEXAGON", "FLOW_PREPARATION" -> drawPolygon(canvas, cx, cy, rad, 6)
            "HEPTAGON" -> drawPolygon(canvas, cx, cy, rad, 7)
            "OCTAGON" -> drawPolygon(canvas, cx, cy, rad, 8)
            "NONAGON" -> drawPolygon(canvas, cx, cy, rad, 9)
            "DECAGON" -> drawPolygon(canvas, cx, cy, rad, 10)
            "STAR_4" -> drawStar(canvas, cx, cy, rad, rad * 0.4f, 4)
            "STAR" -> drawStar(canvas, cx, cy, rad, rad * 0.45f, 5)
            "STAR_6" -> drawStar(canvas, cx, cy, rad, rad * 0.5f, 6)
            "STAR_8", "STARBURST" -> drawStar(canvas, cx, cy, rad, rad * 0.55f, 8)
            "HEART" -> {
                path.moveTo(cx, b)
                path.cubicTo(l - 2f, cy, l, t, cx, cy - ry * 0.25f)
                path.cubicTo(r, t, r + 2f, cy, cx, b)
                canvas.drawPath(path, strokePaint)
            }
            "CHECKMARK" -> {
                path.moveTo(l + 2f, cy); path.lineTo(cx - 1f, b - 2f); path.lineTo(r - 1f, t + 2f)
                canvas.drawPath(path, strokePaint)
            }
            "CROSS_MARK" -> {
                canvas.drawLine(cx - rad, cy - rad, cx + rad, cy + rad, strokePaint)
                canvas.drawLine(cx + rad, cy - rad, cx - rad, cy + rad, strokePaint)
            }
            "PLUS_SIGN" -> {
                canvas.drawLine(cx, t, cx, b, strokePaint)
                canvas.drawLine(l, cy, r, cy, strokePaint)
            }
            "CUBE_3D", "CUBOID_3D" -> {
                val d = rad * 0.35f
                rect.set(cx - rad + d, cy - rad + d, cx + rad, cy + rad)
                canvas.drawRect(rect, strokePaint)
                canvas.drawRect(cx - rad, cy - rad, cx + rad - d, cy + rad - d, strokePaint)
                canvas.drawLine(cx - rad, cy - rad, rect.left, rect.top, strokePaint)
                canvas.drawLine(cx + rad - d, cy - rad, rect.right, rect.top, strokePaint)
                canvas.drawLine(cx - rad, cy + rad - d, rect.left, rect.bottom, strokePaint)
                canvas.drawLine(cx + rad - d, cy + rad - d, rect.right, rect.bottom, strokePaint)
            }
            "CYLINDER_3D", "FLOW_DATABASE" -> {
                rect.set(cx - rad, t, cx + rad, t + ry * 0.6f)
                canvas.drawOval(rect, strokePaint)
                canvas.drawLine(rect.left, rect.centerY(), rect.left, b - ry * 0.3f, strokePaint)
                canvas.drawLine(rect.right, rect.centerY(), rect.right, b - ry * 0.3f, strokePaint)
                rect.set(cx - rad, b - ry * 0.6f, cx + rad, b)
                canvas.drawArc(rect, 0f, 180f, false, strokePaint)
            }
            "CONE_3D" -> {
                canvas.drawLine(cx, t, cx - rad, b - ry * 0.25f, strokePaint)
                canvas.drawLine(cx, t, cx + rad, b - ry * 0.25f, strokePaint)
                rect.set(cx - rad, b - ry * 0.55f, cx + rad, b)
                canvas.drawOval(rect, strokePaint)
            }
            "PYRAMID_3D" -> {
                path.moveTo(cx, t); path.lineTo(r - 2f, b - 2f); path.lineTo(l + 2f, b); path.close()
                canvas.drawPath(path, strokePaint)
                canvas.drawLine(cx, t, cx + 2f, b, strokePaint)
            }
            "AXES_2D" -> {
                canvas.drawLine(l + 3f, t, l + 3f, b - 2f, strokePaint)
                canvas.drawLine(l + 3f, b - 2f, r, b - 2f, strokePaint)
            }
            else -> {
                rect.set(l + 2f, t + 2f, r - 2f, b - 2f)
                canvas.drawRoundRect(rect, 4f, 4f, strokePaint)
            }
        }
    }

    private fun drawPolygon(canvas: Canvas, cx: Float, cy: Float, rad: Float, sides: Int) {
        for (i in 0 until sides) {
            val angle = -PI / 2.0 + 2.0 * PI * i / sides
            val px = cx + (rad * cos(angle)).toFloat()
            val py = cy + (rad * sin(angle)).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        canvas.drawPath(path, strokePaint)
    }

    private fun drawStar(canvas: Canvas, cx: Float, cy: Float, outerR: Float, innerR: Float, points: Int) {
        val total = points * 2
        for (i in 0 until total) {
            val r = if (i % 2 == 0) outerR else innerR
            val angle = -PI / 2.0 + PI * i / points
            val px = cx + (r * cos(angle)).toFloat()
            val py = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        canvas.drawPath(path, strokePaint)
    }
}
