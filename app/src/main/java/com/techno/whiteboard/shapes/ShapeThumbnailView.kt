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
 * Draws a distinct miniature preview icon for all 100 ShapePackEntry IDs.
 */
class ShapeThumbnailView(
    context: Context,
    private var shapeId: String
) : View(context) {

    fun setShape(newShapeId: String, accentColor: Int = Color.parseColor("#38BDF8")) {
        shapeId = newShapeId
        strokePaint.color = accentColor
        fillPaint.color = accentColor
        invalidate()
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.FILL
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
        val w = r - l
        val h = b - t
        val cx = (l + r) / 2f
        val cy = (t + b) / 2f
        val rx = w / 2f
        val ry = h / 2f
        val rad = minOf(rx, ry)

        strokePaint.pathEffect = null
        path.reset()

        when (shapeId) {
            // 1. Basic Lines & Arrows (13)
            "LINE" -> canvas.drawLine(l, b, r, t, strokePaint)
            "DASHED_LINE" -> {
                strokePaint.pathEffect = DashPathEffect(floatArrayOf(6f, 4f), 0f)
                canvas.drawLine(l, cy, r, cy, strokePaint)
            }
            "DOTTED_LINE" -> {
                strokePaint.pathEffect = DashPathEffect(floatArrayOf(2f, 5f), 0f)
                canvas.drawLine(l, cy, r, cy, strokePaint)
            }
            "RAY" -> {
                canvas.drawCircle(l + 2f, cy, 2f, fillPaint)
                canvas.drawLine(l + 2f, cy, r - 2f, cy, strokePaint)
                drawArrowHead(canvas, r, cy, 0f)
            }
            "ARROW" -> {
                canvas.drawLine(l, cy, r - 2f, cy, strokePaint)
                drawArrowHead(canvas, r, cy, 0f)
            }
            "DOUBLE_ARROW" -> {
                canvas.drawLine(l + 2f, cy, r - 2f, cy, strokePaint)
                drawArrowHead(canvas, l, cy, 180f)
                drawArrowHead(canvas, r, cy, 0f)
            }
            "CURVED_ARROW" -> {
                path.moveTo(l, b - 1f)
                path.quadTo(cx, t - 2f, r - 2f, cy)
                canvas.drawPath(path, strokePaint)
                drawArrowHead(canvas, r - 1f, cy, 35f)
            }
            "CURVED_DOUBLE_ARROW" -> {
                path.moveTo(l + 2f, b - 2f)
                path.quadTo(cx, t - 2f, r - 2f, b - 2f)
                canvas.drawPath(path, strokePaint)
                drawArrowHead(canvas, l + 2f, b - 2f, 135f)
                drawArrowHead(canvas, r - 2f, b - 2f, 45f)
            }
            "RETURN_ARROW" -> {
                path.moveTo(l + 3f, t + 2f)
                path.lineTo(r - 4f, t + 2f)
                path.quadTo(r, cy, r - 4f, b - 2f)
                path.lineTo(l + 2f, b - 2f)
                canvas.drawPath(path, strokePaint)
                drawArrowHead(canvas, l + 1f, b - 2f, 180f)
            }
            "ZIGZAG_LINE" -> {
                path.moveTo(l, b); path.lineTo(l + w * 0.33f, t)
                path.lineTo(l + w * 0.66f, b); path.lineTo(r, t)
                canvas.drawPath(path, strokePaint)
            }
            "WAVE_LINE" -> {
                path.moveTo(l, cy)
                path.quadTo(l + w * 0.25f, t, cx, cy)
                path.quadTo(l + w * 0.75f, b, r, cy)
                canvas.drawPath(path, strokePaint)
            }
            "ELBOW_CONNECTOR" -> {
                path.moveTo(l, t + 2f); path.lineTo(cx, t + 2f)
                path.lineTo(cx, b - 2f); path.lineTo(r, b - 2f)
                canvas.drawPath(path, strokePaint)
            }
            "STEP_ARROW" -> {
                path.moveTo(l, b - 2f); path.lineTo(cx, b - 2f)
                path.lineTo(cx, t + 2f); path.lineTo(r - 2f, t + 2f)
                canvas.drawPath(path, strokePaint)
                drawArrowHead(canvas, r, t + 2f, 0f)
            }

            // 2. Polygons & Curves (24)
            "CIRCLE" -> canvas.drawCircle(cx, cy, rad, strokePaint)
            "OVAL" -> {
                rect.set(l, t + ry * 0.25f, r, b - ry * 0.25f)
                canvas.drawOval(rect, strokePaint)
            }
            "SEMICIRCLE" -> {
                rect.set(l, t, r, b + ry * 0.45f)
                canvas.drawArc(rect, 180f, 180f, true, strokePaint)
            }
            "QUARTER_CIRCLE" -> {
                rect.set(l - rx, t, r, b + ry)
                canvas.drawArc(rect, 270f, 90f, true, strokePaint)
            }
            "CRESCENT" -> {
                path.addArc(RectF(cx - rad, cy - rad, cx + rad, cy + rad), 45f, 270f)
                path.arcTo(RectF(cx - rad * 0.4f, cy - rad * 0.85f, cx + rad * 1.1f, cy + rad * 0.85f), 295f, -230f, false)
                path.close()
                canvas.drawPath(path, strokePaint)
            }
            "TRIANGLE" -> {
                path.moveTo(cx, t); path.lineTo(r, b); path.lineTo(l, b); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "RIGHT_TRIANGLE" -> {
                path.moveTo(l + 2f, t); path.lineTo(l + 2f, b); path.lineTo(r - 2f, b); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "ISOSCELES_TRIANGLE" -> {
                path.moveTo(cx, t); path.lineTo(cx + rad * 0.7f, b); path.lineTo(cx - rad * 0.7f, b); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "OBTUSE_TRIANGLE" -> {
                path.moveTo(l + w * 0.25f, t + 2f); path.lineTo(r, b); path.lineTo(l, b); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "SQUARE" -> {
                rect.set(cx - rad, cy - rad, cx + rad, cy + rad)
                canvas.drawRect(rect, strokePaint)
            }
            "ROUNDED_SQUARE" -> {
                rect.set(cx - rad, cy - rad, cx + rad, cy + rad)
                canvas.drawRoundRect(rect, 4f, 4f, strokePaint)
            }
            "RECTANGLE" -> {
                rect.set(l, t + 2f, r, b - 2f)
                canvas.drawRect(rect, strokePaint)
            }
            "ROUNDED_RECTANGLE" -> {
                rect.set(l, t + 2f, r, b - 2f)
                canvas.drawRoundRect(rect, 5f, 5f, strokePaint)
            }
            "DIAMOND" -> {
                path.moveTo(cx, t); path.lineTo(r, cy); path.lineTo(cx, b); path.lineTo(l, cy); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "PARALLELOGRAM" -> {
                val off = w * 0.22f
                path.moveTo(l + off, t + 1f); path.lineTo(r, t + 1f); path.lineTo(r - off, b - 1f); path.lineTo(l, b - 1f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "TRAPEZOID" -> {
                val off = w * 0.22f
                path.moveTo(l + off, t + 1f); path.lineTo(r - off, t + 1f); path.lineTo(r, b - 1f); path.lineTo(l, b - 1f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "KITE" -> {
                path.moveTo(cx, t); path.lineTo(cx + rad * 0.8f, cy - ry * 0.2f)
                path.lineTo(cx, b); path.lineTo(cx - rad * 0.8f, cy - ry * 0.2f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "PENTAGON" -> drawPolygon(canvas, cx, cy, rad, 5)
            "HEXAGON" -> drawPolygon(canvas, cx, cy, rad, 6)
            "HEPTAGON" -> drawPolygon(canvas, cx, cy, rad, 7)
            "OCTAGON" -> drawPolygon(canvas, cx, cy, rad, 8)
            "NONAGON" -> drawPolygon(canvas, cx, cy, rad, 9)
            "DECAGON" -> drawPolygon(canvas, cx, cy, rad, 10)
            "CAPSULE" -> {
                rect.set(l, t + 3f, r, b - 3f)
                canvas.drawRoundRect(rect, ry, ry, strokePaint)
            }

            // 3. Stars & Badges (12)
            "STAR_4" -> drawStar(canvas, cx, cy, rad, rad * 0.35f, 4)
            "STAR" -> drawStar(canvas, cx, cy, rad, rad * 0.45f, 5)
            "STAR_6" -> drawStar(canvas, cx, cy, rad, rad * 0.52f, 6)
            "STAR_8" -> drawStar(canvas, cx, cy, rad, rad * 0.52f, 8)
            "STARBURST" -> drawStar(canvas, cx, cy, rad, rad * 0.68f, 10)
            "HEART" -> {
                path.moveTo(cx, b)
                path.cubicTo(l - 2f, cy, l, t, cx, cy - ry * 0.25f)
                path.cubicTo(r, t, r + 2f, cy, cx, b)
                canvas.drawPath(path, strokePaint)
            }
            "SHIELD" -> {
                path.moveTo(l + 3f, t); path.lineTo(r - 3f, t)
                path.lineTo(r - 3f, cy); path.quadTo(r - 4f, b - 2f, cx, b)
                path.quadTo(l + 4f, b - 2f, l + 3f, cy); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "RIBBON" -> {
                path.moveTo(l, t + 2f); path.lineTo(r, t + 2f)
                path.lineTo(r - 4f, cy); path.lineTo(r, b - 2f)
                path.lineTo(l, b - 2f); path.lineTo(l + 4f, cy); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "CROWN" -> {
                path.moveTo(l + 1f, b - 1f); path.lineTo(l + 1f, t + 3f)
                path.lineTo(l + w * 0.28f, cy); path.lineTo(cx, t + 1f)
                path.lineTo(l + w * 0.72f, cy); path.lineTo(r - 1f, t + 3f)
                path.lineTo(r - 1f, b - 1f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "DROPLET" -> {
                path.moveTo(cx, t)
                path.cubicTo(r, cy, cx + rad, b, cx, b)
                path.cubicTo(cx - rad, b, l, cy, cx, t)
                canvas.drawPath(path, strokePaint)
            }
            "LEAF" -> {
                path.moveTo(l + 2f, b - 1f)
                path.quadTo(l + 2f, t, r - 2f, t + 1f)
                path.quadTo(r - 2f, b, l + 2f, b - 1f)
                canvas.drawPath(path, strokePaint)
                canvas.drawLine(l + 2f, b - 1f, r - 4f, t + 3f, strokePaint)
            }
            "CLOUD" -> {
                path.moveTo(l + 5f, b - 2f); path.lineTo(r - 5f, b - 2f)
                path.quadTo(r + 1f, b - 2f, r - 2f, cy)
                path.quadTo(r - 4f, t, cx + 1f, t + 2f)
                path.quadTo(l + 3f, t, l + 3f, cy)
                path.quadTo(l - 1f, b - 2f, l + 5f, b - 2f)
                canvas.drawPath(path, strokePaint)
            }

            // 4. Flowchart & Diagram (12)
            "FLOW_PROCESS" -> {
                rect.set(l, t + 2f, r, b - 2f)
                canvas.drawRect(rect, strokePaint)
            }
            "FLOW_DECISION" -> {
                path.moveTo(cx, t); path.lineTo(r, cy); path.lineTo(cx, b); path.lineTo(l, cy); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "FLOW_TERMINATOR" -> {
                rect.set(l, t + 3f, r, b - 3f)
                canvas.drawRoundRect(rect, ry, ry, strokePaint)
            }
            "FLOW_DATA" -> {
                val off = w * 0.2f
                path.moveTo(l + off, t + 1f); path.lineTo(r, t + 1f); path.lineTo(r - off, b - 1f); path.lineTo(l, b - 1f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "FLOW_DOCUMENT" -> {
                path.moveTo(l, t + 2f); path.lineTo(r, t + 2f); path.lineTo(r, b - 3f)
                path.quadTo(l + w * 0.75f, b + 1f, cx, b - 3f)
                path.quadTo(l + w * 0.25f, b - 7f, l, b - 3f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "FLOW_DATABASE" -> {
                rect.set(cx - rad, t, cx + rad, t + ry * 0.55f)
                canvas.drawOval(rect, strokePaint)
                canvas.drawLine(rect.left, rect.centerY(), rect.left, b - ry * 0.25f, strokePaint)
                canvas.drawLine(rect.right, rect.centerY(), rect.right, b - ry * 0.25f, strokePaint)
                rect.set(cx - rad, b - ry * 0.55f, cx + rad, b)
                canvas.drawArc(rect, 0f, 180f, false, strokePaint)
            }
            "FLOW_MANUAL_INPUT" -> {
                path.moveTo(l, t + 5f); path.lineTo(r, t + 1f); path.lineTo(r, b - 1f); path.lineTo(l, b - 1f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "FLOW_PREPARATION" -> drawPolygon(canvas, cx, cy, rad, 6)
            "FLOW_SUBROUTINE" -> {
                rect.set(l, t + 2f, r, b - 2f)
                canvas.drawRect(rect, strokePaint)
                canvas.drawLine(l + 4f, t + 2f, l + 4f, b - 2f, strokePaint)
                canvas.drawLine(r - 4f, t + 2f, r - 4f, b - 2f, strokePaint)
            }
            "FLOW_DELAY" -> {
                path.moveTo(l + 2f, t + 2f); path.lineTo(cx, t + 2f)
                path.arcTo(RectF(cx - rad * 0.4f, t + 2f, r - 1f, b - 2f), -90f, 180f, false)
                path.lineTo(l + 2f, b - 2f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "FLOW_DISPLAY" -> {
                path.moveTo(l + 5f, t + 2f); path.lineTo(r - 3f, t + 2f)
                path.quadTo(r + 1f, cy, r - 3f, b - 2f)
                path.lineTo(l + 5f, b - 2f); path.lineTo(l, cy); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "FLOW_OFF_PAGE" -> {
                path.moveTo(l + 2f, t + 1f); path.lineTo(r - 2f, t + 1f)
                path.lineTo(r - 2f, cy + 2f); path.lineTo(cx, b)
                path.lineTo(l + 2f, cy + 2f); path.close()
                canvas.drawPath(path, strokePaint)
            }

            // 5. Math & Geometry (12)
            "AXES_2D" -> {
                canvas.drawLine(l + 3f, t, l + 3f, b - 2f, strokePaint)
                canvas.drawLine(l + 3f, b - 2f, r, b - 2f, strokePaint)
            }
            "NUMBER_LINE" -> {
                canvas.drawLine(l, cy, r, cy, strokePaint)
                for (i in 1..3) {
                    val tx = l + w * (i / 4f)
                    canvas.drawLine(tx, cy - 3f, tx, cy + 3f, strokePaint)
                }
            }
            "ANGLE_ARC" -> {
                canvas.drawLine(l + 2f, b - 2f, r - 1f, b - 2f, strokePaint)
                canvas.drawLine(l + 2f, b - 2f, r - 4f, t + 2f, strokePaint)
                rect.set(l - 4f, b - 14f, l + 10f, b + 4f)
                canvas.drawArc(rect, -45f, 45f, false, strokePaint)
            }
            "RIGHT_ANGLE_MARK" -> {
                canvas.drawLine(l + 4f, t + 1f, l + 4f, b - 2f, strokePaint)
                canvas.drawLine(l + 4f, b - 2f, r - 2f, b - 2f, strokePaint)
                canvas.drawRect(l + 4f, b - 9f, l + 11f, b - 2f, strokePaint)
            }
            "PARALLEL_LINES" -> {
                canvas.drawLine(l + 4f, b, cx - 2f, t, strokePaint)
                canvas.drawLine(cx + 2f, b, r - 4f, t, strokePaint)
            }
            "PERPENDICULAR_LINES" -> {
                canvas.drawLine(l + 2f, b - 2f, r - 2f, b - 2f, strokePaint)
                canvas.drawLine(cx, t + 1f, cx, b - 2f, strokePaint)
            }
            "VENN_2" -> {
                canvas.drawCircle(cx - rad * 0.4f, cy, rad * 0.72f, strokePaint)
                canvas.drawCircle(cx + rad * 0.4f, cy, rad * 0.72f, strokePaint)
            }
            "VENN_3" -> {
                canvas.drawCircle(cx, cy - rad * 0.32f, rad * 0.55f, strokePaint)
                canvas.drawCircle(cx - rad * 0.36f, cy + rad * 0.28f, rad * 0.55f, strokePaint)
                canvas.drawCircle(cx + rad * 0.36f, cy + rad * 0.28f, rad * 0.55f, strokePaint)
            }
            "INTEGRAL_SIGN" -> {
                path.moveTo(cx + 4f, t + 2f)
                path.cubicTo(cx, t, cx, cy, cx, cy)
                path.cubicTo(cx, b, cx - 4f, b - 2f, cx - 4f, b - 2f)
                canvas.drawPath(path, strokePaint)
            }
            "SIGMA_SUM" -> {
                path.moveTo(r - 3f, t + 1f); path.lineTo(l + 3f, t + 1f)
                path.lineTo(cx, cy); path.lineTo(l + 3f, b - 1f)
                path.lineTo(r - 3f, b - 1f)
                canvas.drawPath(path, strokePaint)
            }
            "INFINITY_LOOP" -> {
                canvas.drawCircle(cx - rad * 0.45f, cy, rad * 0.45f, strokePaint)
                canvas.drawCircle(cx + rad * 0.45f, cy, rad * 0.45f, strokePaint)
            }
            "SPIRAL" -> {
                var ang = 0.0
                for (step in 0..24) {
                    val sr = rad * (step / 24f)
                    val px = cx + (sr * cos(ang)).toFloat()
                    val py = cy + (sr * sin(ang)).toFloat()
                    if (step == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    ang += 0.45
                }
                canvas.drawPath(path, strokePaint)
            }

            // 6. Connectors & Brackets (11)
            "CURLY_BRACE_LEFT" -> {
                path.moveTo(cx + 3f, t + 1f); path.quadTo(cx, t + 1f, cx, cy - 3f)
                path.lineTo(cx - 4f, cy); path.lineTo(cx, cy + 3f)
                path.quadTo(cx, b - 1f, cx + 3f, b - 1f)
                canvas.drawPath(path, strokePaint)
            }
            "CURLY_BRACE_RIGHT" -> {
                path.moveTo(cx - 3f, t + 1f); path.quadTo(cx, t + 1f, cx, cy - 3f)
                path.lineTo(cx + 4f, cy); path.lineTo(cx, cy + 3f)
                path.quadTo(cx, b - 1f, cx - 3f, b - 1f)
                canvas.drawPath(path, strokePaint)
            }
            "SQUARE_BRACKET_LEFT" -> {
                path.moveTo(cx + 4f, t + 1f); path.lineTo(cx - 3f, t + 1f)
                path.lineTo(cx - 3f, b - 1f); path.lineTo(cx + 4f, b - 1f)
                canvas.drawPath(path, strokePaint)
            }
            "SQUARE_BRACKET_RIGHT" -> {
                path.moveTo(cx - 4f, t + 1f); path.lineTo(cx + 3f, t + 1f)
                path.lineTo(cx + 3f, b - 1f); path.lineTo(cx - 4f, b - 1f)
                canvas.drawPath(path, strokePaint)
            }
            "PAREN_LEFT" -> {
                path.moveTo(cx + 3f, t + 1f); path.quadTo(cx - 4f, cy, cx + 3f, b - 1f)
                canvas.drawPath(path, strokePaint)
            }
            "PAREN_RIGHT" -> {
                path.moveTo(cx - 3f, t + 1f); path.quadTo(cx + 4f, cy, cx - 3f, b - 1f)
                canvas.drawPath(path, strokePaint)
            }
            "BLOCK_ARROW_RIGHT" -> {
                path.moveTo(l, cy - 3f); path.lineTo(cx + 2f, cy - 3f); path.lineTo(cx + 2f, t + 1f)
                path.lineTo(r, cy); path.lineTo(cx + 2f, b - 1f); path.lineTo(cx + 2f, cy + 3f)
                path.lineTo(l, cy + 3f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "BLOCK_ARROW_LEFT" -> {
                path.moveTo(r, cy - 3f); path.lineTo(cx - 2f, cy - 3f); path.lineTo(cx - 2f, t + 1f)
                path.lineTo(l, cy); path.lineTo(cx - 2f, b - 1f); path.lineTo(cx - 2f, cy + 3f)
                path.lineTo(r, cy + 3f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "BLOCK_ARROW_UP" -> {
                path.moveTo(cx - 3f, b); path.lineTo(cx - 3f, cy); path.lineTo(cx - 7f, cy)
                path.lineTo(cx, t); path.lineTo(cx + 7f, cy); path.lineTo(cx + 3f, cy)
                path.lineTo(cx + 3f, b); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "BLOCK_ARROW_DOWN" -> {
                path.moveTo(cx - 3f, t); path.lineTo(cx - 3f, cy); path.lineTo(cx - 7f, cy)
                path.lineTo(cx, b); path.lineTo(cx + 7f, cy); path.lineTo(cx + 3f, cy)
                path.lineTo(cx + 3f, t); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "CHEVRON_RIGHT" -> {
                path.moveTo(l + 3f, t + 2f); path.lineTo(cx, t + 2f); path.lineTo(r - 2f, cy)
                path.lineTo(cx, b - 2f); path.lineTo(l + 3f, b - 2f); path.lineTo(cx - 2f, cy); path.close()
                canvas.drawPath(path, strokePaint)
            }

            // 7. Callouts & Symbols (10)
            "SPEECH_BUBBLE_RECT" -> {
                path.moveTo(l + 1f, t + 1f); path.lineTo(r - 1f, t + 1f); path.lineTo(r - 1f, b - 5f)
                path.lineTo(cx + 2f, b - 5f); path.lineTo(l + 5f, b); path.lineTo(l + 6f, b - 5f)
                path.lineTo(l + 1f, b - 5f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "SPEECH_BUBBLE_ROUND" -> {
                rect.set(l + 1f, t + 1f, r - 1f, b - 4f)
                canvas.drawRoundRect(rect, 6f, 6f, strokePaint)
                canvas.drawLine(l + 7f, b - 4f, l + 4f, b, strokePaint)
            }
            "THOUGHT_BUBBLE" -> {
                rect.set(l + 2f, t + 1f, r - 2f, b - 5f)
                canvas.drawOval(rect, strokePaint)
                canvas.drawCircle(l + 7f, b - 2f, 1.8f, fillPaint)
                canvas.drawCircle(l + 3f, b, 1.2f, fillPaint)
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
            "LIGHTNING_BOLT" -> {
                path.moveTo(cx + 3f, t); path.lineTo(l + 3f, cy + 1f); path.lineTo(cx + 1f, cy + 1f)
                path.lineTo(cx - 3f, b); path.lineTo(r - 3f, cy - 1f); path.lineTo(cx - 1f, cy - 1f); path.close()
                canvas.drawPath(path, strokePaint)
            }
            "WARNING_TRIANGLE" -> {
                path.moveTo(cx, t); path.lineTo(r, b); path.lineTo(l, b); path.close()
                canvas.drawPath(path, strokePaint)
                canvas.drawLine(cx, cy - 2f, cx, cy + 3f, strokePaint)
            }
            "INFO_CIRCLE" -> {
                canvas.drawCircle(cx, cy, rad, strokePaint)
                canvas.drawCircle(cx, cy - 3f, 1.3f, fillPaint)
                canvas.drawLine(cx, cy, cx, cy + 5f, strokePaint)
            }
            "LOCK_ICON" -> {
                rect.set(cx - rad * 0.7f, cy - 1f, cx + rad * 0.7f, b)
                canvas.drawRoundRect(rect, 2f, 2f, strokePaint)
                rect.set(cx - rad * 0.45f, t, cx + rad * 0.45f, cy + 2f)
                canvas.drawArc(rect, 180f, 180f, false, strokePaint)
            }

            // 8. 3D Wireframes & UI (6)
            "CUBE_3D", "CUBOID_3D" -> {
                val cw = if (shapeId == "CUBOID_3D") w * 0.45f else rad
                val d = rad * 0.35f
                rect.set(cx - cw + d, cy - rad + d, cx + cw, cy + rad)
                canvas.drawRect(rect, strokePaint)
                canvas.drawRect(cx - cw, cy - rad, cx + cw - d, cy + rad - d, strokePaint)
                canvas.drawLine(cx - cw, cy - rad, rect.left, rect.top, strokePaint)
                canvas.drawLine(cx + cw - d, cy - rad, rect.right, rect.top, strokePaint)
                canvas.drawLine(cx - cw, cy + rad - d, rect.left, rect.bottom, strokePaint)
                canvas.drawLine(cx + cw - d, cy + rad - d, rect.right, rect.bottom, strokePaint)
            }
            "CYLINDER_3D" -> {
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
            "SPHERE_3D" -> {
                canvas.drawCircle(cx, cy, rad, strokePaint)
                rect.set(cx - rad, cy - rad * 0.38f, cx + rad, cy + rad * 0.38f)
                canvas.drawOval(rect, strokePaint)
                rect.set(cx - rad * 0.38f, cy - rad, cx + rad * 0.38f, cy + rad)
                canvas.drawOval(rect, strokePaint)
            }
            "PYRAMID_3D" -> {
                path.moveTo(cx, t); path.lineTo(r - 2f, b - 2f); path.lineTo(l + 2f, b); path.close()
                canvas.drawPath(path, strokePaint)
                canvas.drawLine(cx, t, cx + 2f, b, strokePaint)
            }
            else -> {
                canvas.drawCircle(cx, cy, rad, strokePaint)
            }
        }
    }

    private fun drawArrowHead(canvas: Canvas, tipX: Float, tipY: Float, angleDeg: Float) {
        val len = 4.5f * resources.displayMetrics.density
        val rad = Math.toRadians(angleDeg.toDouble())
        val a1 = rad + Math.toRadians(145.0)
        val a2 = rad - Math.toRadians(145.0)
        canvas.drawLine(tipX, tipY, tipX + (len * cos(a1)).toFloat(), tipY + (len * sin(a1)).toFloat(), strokePaint)
        canvas.drawLine(tipX, tipY, tipX + (len * cos(a2)).toFloat(), tipY + (len * sin(a2)).toFloat(), strokePaint)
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
