package com.techno.whiteboard.model

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class ToolType {
    PEN,
    HIGHLIGHTER,
    LASER_PEN,
    ERASER_STROKE,
    ERASER_AREA,
    SHAPE,
    PAN_ZOOM,
    LASSO_SELECT
}

enum class PenStyle {
    NORMAL,
    DOTTED,
    WAVY
}

enum class ShapeType {
    NONE,
    // 2D Shapes
    RECTANGLE,
    ROUNDED_RECTANGLE,
    SQUARE,
    CIRCLE,
    TRIANGLE,
    RIGHT_TRIANGLE,
    DIAMOND,
    PARALLELOGRAM,
    TRAPEZOID,
    PENTAGON,
    HEXAGON,
    STAR,
    HEART,
    // Lines & Arrows
    LINE,
    ARROW,
    DOUBLE_ARROW,
    CURVED_ARROW,
    DASHED_LINE,
    // 3D Solids
    CUBE,
    CYLINDER,
    CONE,
    SPHERE,
    PYRAMID,
    // Math & Charts
    COORDINATE_AXES,
    NUMBER_LINE,
    TABLE
}

enum class TemplateType {
    PLAIN_WHITE,
    BLACKBOARD,
    GREEN_CHALKBOARD,
    MATH_GRID,
    LINED_NOTEBOOK,
    DOTTED
}

enum class PatternType {
    NONE,
    LINED_NOTEBOOK_MARGIN,
    LINED_RULED,
    GRID,
    SMALL_GRID,
    DOTTED,
    ISOMETRIC,
    MUSIC_STAFF,
    HEXAGONAL
}

enum class SplitMode {
    FULL_SCREEN,
    SPLIT_2,
    SPLIT_3,
    SPLIT_4
}

data class DrawingPoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1.0f,
    val timestamp: Long = System.currentTimeMillis()
)

data class DrawingStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: MutableList<DrawingPoint> = mutableListOf(),
    var color: Int = Color.WHITE,
    var strokeWidth: Float = 8f,
    var toolType: ToolType = ToolType.PEN,
    var penStyle: PenStyle = PenStyle.NORMAL,
    var shapeType: ShapeType = ShapeType.NONE,
    var customShapeId: String? = null,
    var startPoint: DrawingPoint? = null,
    var endPoint: DrawingPoint? = null,
    var isFilled: Boolean = false,
    var fillColor: Int = Color.TRANSPARENT,
    var curveSign: Float = 1f,
    val tableColSplits: MutableList<Float> = mutableListOf(),
    val tableRowSplits: MutableList<Float> = mutableListOf(),
    var startConnectedTargetId: String? = null,
    var endConnectedTargetId: String? = null
) {
    @Transient
    private var cachedPath: Path? = null
    @Transient
    private var cachedBounds: RectF? = null

    fun invalidateCache() {
        cachedPath = null
        cachedBounds = null
    }

    fun getPath(): Path {
        cachedPath?.let { return it }

        val path = Path()
        if (toolType == ToolType.SHAPE && startPoint != null && endPoint != null) {
            if (penStyle == PenStyle.WAVY && shapeType == ShapeType.LINE && customShapeId == null) {
                buildWavyStrokePath(path, listOf(startPoint!!, endPoint!!))
            } else {
                val cid = customShapeId
                if (cid == null || !com.techno.whiteboard.shapes.CustomShapePathBuilder.buildCustomShapePath(path, startPoint!!, endPoint!!, cid)) {
                    buildShapePath(path, startPoint!!, endPoint!!, shapeType)
                }
            }
        } else if (points.isNotEmpty()) {
            if (penStyle == PenStyle.WAVY) {
                buildWavyStrokePath(path, points)
            } else {
                buildSmoothedStrokePath(path, points)
            }
        }
        cachedPath = path
        return path
    }

    private fun buildWavyStrokePath(path: Path, pts: List<DrawingPoint>) {
        if (pts.isEmpty()) return
        if (pts.size == 1) {
            val p = pts[0]
            path.moveTo(p.x, p.y)
            path.lineTo(p.x + 0.5f, p.y + 0.5f)
            return
        }

        val wavelength = max(24f, strokeWidth * 3.5f + 14f)
        val amplitude = max(6f, strokeWidth * 1.2f)
        val step = 4f
        var totalDist = 0f
        var isFirst = true

        for (i in 1 until pts.size) {
            val p0 = pts[i - 1]
            val p1 = pts[i]
            val dx = p1.x - p0.x
            val dy = p1.y - p0.y
            val segLen = sqrt(dx * dx + dy * dy)
            if (segLen < 1e-3f) continue

            val tx = dx / segLen
            val ty = dy / segLen
            val nx = -ty
            val ny = tx

            val numSteps = max(1, (segLen / step).toInt())
            for (s in 0 until numSteps) {
                val d = (s.toFloat() / numSteps) * segLen
                val cumDist = totalDist + d
                val offset = amplitude * sin(2.0 * Math.PI * cumDist / wavelength).toFloat()
                val xw = p0.x + tx * d + nx * offset
                val yw = p0.y + ty * d + ny * offset

                if (isFirst) {
                    path.moveTo(xw, yw)
                    isFirst = false
                } else {
                    path.lineTo(xw, yw)
                }
            }
            totalDist += segLen
        }

        if (isFirst) {
            path.moveTo(pts[0].x, pts[0].y)
        }
        path.lineTo(pts.last().x, pts.last().y)
    }

    private fun buildSmoothedStrokePath(path: Path, pts: List<DrawingPoint>) {
        if (pts.isEmpty()) return
        if (pts.size == 1) {
            val p = pts[0]
            path.moveTo(p.x, p.y)
            path.lineTo(p.x + 0.5f, p.y + 0.5f)
            return
        }

        path.moveTo(pts[0].x, pts[0].y)
        var previousPoint = pts[0]

        for (i in 1 until pts.size) {
            val currentPoint = pts[i]
            val midX = (previousPoint.x + currentPoint.x) / 2f
            val midY = (previousPoint.y + currentPoint.y) / 2f
            path.quadTo(previousPoint.x, previousPoint.y, midX, midY)
            previousPoint = currentPoint
        }
        path.lineTo(pts.last().x, pts.last().y)
    }

    private fun buildShapePath(path: Path, start: DrawingPoint, end: DrawingPoint, shape: ShapeType) {
        val left = min(start.x, end.x)
        val right = max(start.x, end.x)
        val top = min(start.y, end.y)
        val bottom = max(start.y, end.y)
        val w = right - left
        val h = bottom - top

        when (shape) {
            ShapeType.RECTANGLE -> {
                path.addRect(left, top, right, bottom, Path.Direction.CW)
            }
            ShapeType.ROUNDED_RECTANGLE -> {
                val cr = min(28f, min(w, h) * 0.2f)
                path.addRoundRect(RectF(left, top, right, bottom), cr, cr, Path.Direction.CW)
            }
            ShapeType.SQUARE -> {
                val size = min(w, h)
                val sRight = if (end.x >= start.x) start.x + size else start.x - size
                val sBottom = if (end.y >= start.y) start.y + size else start.y - size
                path.addRect(min(start.x, sRight), min(start.y, sBottom), max(start.x, sRight), max(start.y, sBottom), Path.Direction.CW)
            }
            ShapeType.CIRCLE -> {
                path.addOval(RectF(left, top, right, bottom), Path.Direction.CW)
            }
            ShapeType.TRIANGLE -> {
                path.moveTo((start.x + end.x) / 2f, top)
                path.lineTo(right, bottom)
                path.lineTo(left, bottom)
                path.close()
            }
            ShapeType.RIGHT_TRIANGLE -> {
                val origX = if (end.x >= start.x) left else right
                val oppX = if (end.x >= start.x) right else left
                val origY = if (end.y >= start.y) bottom else top
                val topY = if (end.y >= start.y) top else bottom
                path.moveTo(origX, topY)
                path.lineTo(origX, origY)
                path.lineTo(oppX, origY)
                path.close()
            }
            ShapeType.DIAMOND -> {
                val midX = (left + right) / 2f
                val midY = (top + bottom) / 2f
                path.moveTo(midX, top)
                path.lineTo(right, midY)
                path.lineTo(midX, bottom)
                path.lineTo(left, midY)
                path.close()
            }
            ShapeType.PARALLELOGRAM -> {
                val slant = w * 0.22f
                path.moveTo(left + slant, top)
                path.lineTo(right, top)
                path.lineTo(right - slant, bottom)
                path.lineTo(left, bottom)
                path.close()
            }
            ShapeType.TRAPEZOID -> {
                val inset = w * 0.22f
                path.moveTo(left + inset, top)
                path.lineTo(right - inset, top)
                path.lineTo(right, bottom)
                path.lineTo(left, bottom)
                path.close()
            }
            ShapeType.PENTAGON -> {
                val cx = (left + right) / 2f
                val cy = (top + bottom) / 2f
                val rx = w / 2f
                val ry = h / 2f
                for (i in 0..4) {
                    val angle = -Math.PI / 2.0 + i * 2.0 * Math.PI / 5.0
                    val px = (cx + rx * cos(angle)).toFloat()
                    val py = (cy + ry * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            ShapeType.HEXAGON -> {
                val cx = (left + right) / 2f
                val cy = (top + bottom) / 2f
                val rx = w / 2f
                val ry = h / 2f
                for (i in 0..5) {
                    val angle = -Math.PI / 2.0 + i * 2.0 * Math.PI / 6.0
                    val px = (cx + rx * cos(angle)).toFloat()
                    val py = (cy + ry * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            ShapeType.STAR -> {
                val cx = (left + right) / 2f
                val cy = (top + bottom) / 2f
                val rx = w / 2f
                val ry = h / 2f
                for (i in 0..9) {
                    val factor = if (i % 2 == 0) 1.0 else 0.42
                    val angle = -Math.PI / 2.0 + i * 2.0 * Math.PI / 10.0
                    val px = (cx + rx * factor * cos(angle)).toFloat()
                    val py = (cy + ry * factor * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            ShapeType.HEART -> {
                val cx = (left + right) / 2f
                path.moveTo(cx, top + h * 0.28f)
                path.cubicTo(left, top, left, top + h * 0.62f, cx, bottom)
                path.cubicTo(right, top + h * 0.62f, right, top, cx, top + h * 0.28f)
                path.close()
            }
            ShapeType.LINE, ShapeType.DASHED_LINE -> {
                path.moveTo(start.x, start.y)
                path.lineTo(end.x, end.y)
            }
            ShapeType.ARROW -> {
                path.moveTo(start.x, start.y)
                path.lineTo(end.x, end.y)
                val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
                val arrowHeadLen = max(24f, strokeWidth * 3.5f)
                val arrowAngle = Math.toRadians(28.0)
                val x1 = (end.x - arrowHeadLen * cos(angle - arrowAngle)).toFloat()
                val y1 = (end.y - arrowHeadLen * sin(angle - arrowAngle)).toFloat()
                val x2 = (end.x - arrowHeadLen * cos(angle + arrowAngle)).toFloat()
                val y2 = (end.y - arrowHeadLen * sin(angle + arrowAngle)).toFloat()
                path.moveTo(end.x, end.y)
                path.lineTo(x1, y1)
                path.moveTo(end.x, end.y)
                path.lineTo(x2, y2)
            }
            ShapeType.DOUBLE_ARROW -> {
                path.moveTo(start.x, start.y)
                path.lineTo(end.x, end.y)
                val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
                val arrowHeadLen = max(24f, strokeWidth * 3.5f)
                val arrowAngle = Math.toRadians(28.0)
                // End arrow
                path.moveTo(end.x, end.y)
                path.lineTo((end.x - arrowHeadLen * cos(angle - arrowAngle)).toFloat(), (end.y - arrowHeadLen * sin(angle - arrowAngle)).toFloat())
                path.moveTo(end.x, end.y)
                path.lineTo((end.x - arrowHeadLen * cos(angle + arrowAngle)).toFloat(), (end.y - arrowHeadLen * sin(angle + arrowAngle)).toFloat())
                // Start arrow
                path.moveTo(start.x, start.y)
                path.lineTo((start.x + arrowHeadLen * cos(angle - arrowAngle)).toFloat(), (start.y + arrowHeadLen * sin(angle - arrowAngle)).toFloat())
                path.moveTo(start.x, start.y)
                path.lineTo((start.x + arrowHeadLen * cos(angle + arrowAngle)).toFloat(), (start.y + arrowHeadLen * sin(angle + arrowAngle)).toFloat())
            }
            ShapeType.CURVED_ARROW -> {
                val midX = (start.x + end.x) / 2f
                val midY = (start.y + end.y) / 2f
                val dx = end.x - start.x
                val dy = end.y - start.y
                val dist = sqrt(dx * dx + dy * dy)
                val perpX = -dy / max(1f, dist)
                val perpY = dx / max(1f, dist)
                val ctrlDist = dist * 0.28f * curveSign
                val ctrlX = midX + perpX * ctrlDist
                val ctrlY = midY + perpY * ctrlDist
                path.moveTo(start.x, start.y)
                path.quadTo(ctrlX, ctrlY, end.x, end.y)
                val endAngle = atan2((end.y - ctrlY).toDouble(), (end.x - ctrlX).toDouble())
                val arrowHeadLen = max(24f, strokeWidth * 3.5f)
                val arrowAngle = Math.toRadians(28.0)
                path.moveTo(end.x, end.y)
                path.lineTo((end.x - arrowHeadLen * cos(endAngle - arrowAngle)).toFloat(), (end.y - arrowHeadLen * sin(endAngle - arrowAngle)).toFloat())
                path.moveTo(end.x, end.y)
                path.lineTo((end.x - arrowHeadLen * cos(endAngle + arrowAngle)).toFloat(), (end.y - arrowHeadLen * sin(endAngle + arrowAngle)).toFloat())
            }
            ShapeType.CUBE -> {
                val depthX = w * 0.28f
                val depthY = h * 0.24f
                val fL = left
                val fR = right - depthX
                val fT = top + depthY
                val fB = bottom
                path.moveTo(fL, fT)
                path.lineTo(fR, fT)
                path.lineTo(fR, fB)
                path.lineTo(fL, fB)
                path.close()
                path.moveTo(fL, fT)
                path.lineTo(fL + depthX, top)
                path.lineTo(right, top)
                path.lineTo(fR, fT)
                path.moveTo(right, top)
                path.lineTo(right, fB - depthY)
                path.lineTo(fR, fB)
            }
            ShapeType.CYLINDER -> {
                val ry = min(28f, h * 0.16f)
                path.addOval(RectF(left, top, right, top + ry * 2f), Path.Direction.CW)
                path.moveTo(left, top + ry)
                path.lineTo(left, bottom - ry)
                path.moveTo(right, top + ry)
                path.lineTo(right, bottom - ry)
                path.arcTo(RectF(left, bottom - ry * 2f, right, bottom), 0f, 180f, false)
            }
            ShapeType.CONE -> {
                val ry = min(28f, h * 0.16f)
                val apexX = (left + right) / 2f
                path.moveTo(apexX, top)
                path.lineTo(left, bottom - ry)
                path.arcTo(RectF(left, bottom - ry * 2f, right, bottom), 180f, -180f, false)
                path.lineTo(apexX, top)
            }
            ShapeType.SPHERE -> {
                val cx = (left + right) / 2f
                val cy = (top + bottom) / 2f
                val radius = min(w, h) / 2f
                path.addCircle(cx, cy, radius, Path.Direction.CW)
                val eqRy = radius * 0.35f
                path.addOval(RectF(cx - radius, cy - eqRy, cx + radius, cy + eqRy), Path.Direction.CW)
            }
            ShapeType.PYRAMID -> {
                val apexX = (left + right) / 2f
                val baseY = bottom - h * 0.12f
                val baseMidX = left + w * 0.38f
                path.moveTo(apexX, top)
                path.lineTo(left, baseY)
                path.lineTo(baseMidX, bottom)
                path.lineTo(right, baseY)
                path.lineTo(apexX, top)
                path.moveTo(apexX, top)
                path.lineTo(baseMidX, bottom)
            }
            ShapeType.COORDINATE_AXES -> {
                val midX = (start.x + end.x) / 2f
                val midY = (start.y + end.y) / 2f
                val arrowLen = max(18f, strokeWidth * 2.5f)
                // X-Axis
                path.moveTo(left, midY)
                path.lineTo(right, midY)
                path.lineTo(right - arrowLen, midY - arrowLen * 0.6f)
                path.moveTo(right, midY)
                path.lineTo(right - arrowLen, midY + arrowLen * 0.6f)
                // Y-Axis
                path.moveTo(midX, bottom)
                path.lineTo(midX, top)
                path.lineTo(midX - arrowLen * 0.6f, top + arrowLen)
                path.moveTo(midX, top)
                path.lineTo(midX + arrowLen * 0.6f, top + arrowLen)
                // Tick marks on X and Y
                val tickSize = max(6f, strokeWidth * 0.9f)
                val xStep = max(30f, (right - left) / 8f)
                var tx = midX + xStep
                while (tx < right - arrowLen) {
                    path.moveTo(tx, midY - tickSize); path.lineTo(tx, midY + tickSize)
                    tx += xStep
                }
                tx = midX - xStep
                while (tx > left) {
                    path.moveTo(tx, midY - tickSize); path.lineTo(tx, midY + tickSize)
                    tx -= xStep
                }
                val yStep = max(30f, (bottom - top) / 8f)
                var ty = midY - yStep
                while (ty > top + arrowLen) {
                    path.moveTo(midX - tickSize, ty); path.lineTo(midX + tickSize, ty)
                    ty -= yStep
                }
                ty = midY + yStep
                while (ty < bottom) {
                    path.moveTo(midX - tickSize, ty); path.lineTo(midX + tickSize, ty)
                    ty += yStep
                }
            }
            ShapeType.NUMBER_LINE -> {
                val midY = (start.y + end.y) / 2f
                val arrowLen = max(18f, strokeWidth * 2.5f)
                path.moveTo(left, midY)
                path.lineTo(right, midY)
                path.lineTo(left + arrowLen, midY - arrowLen * 0.6f)
                path.moveTo(left, midY)
                path.lineTo(left + arrowLen, midY + arrowLen * 0.6f)
                path.moveTo(right, midY)
                path.lineTo(right - arrowLen, midY - arrowLen * 0.6f)
                path.moveTo(right, midY)
                path.lineTo(right - arrowLen, midY + arrowLen * 0.6f)
                val tickLen = max(8f, strokeWidth * 1.2f)
                val step = max(32f, (right - left) / 10f)
                var x = left + arrowLen * 1.5f
                while (x < right - arrowLen * 1.5f) {
                    path.moveTo(x, midY - tickLen)
                    path.lineTo(x, midY + tickLen)
                    x += step
                }
            }
            ShapeType.TABLE -> {
                if (customShapeId == "T_TABLE") {
                    for (frac in tableColSplits) {
                        val colX = left + w * frac.coerceIn(0f, 1f)
                        path.moveTo(colX, top)
                        path.lineTo(colX, bottom)
                    }
                    for (frac in tableRowSplits) {
                        val rowY = top + h * frac.coerceIn(0f, 1f)
                        path.moveTo(left, rowY)
                        path.lineTo(right, rowY)
                    }
                } else {
                    path.addRect(left, top, right, bottom, Path.Direction.CW)
                    for (frac in tableColSplits) {
                        val colX = left + w * frac.coerceIn(0.05f, 0.95f)
                        path.moveTo(colX, top)
                        path.lineTo(colX, bottom)
                    }
                    for (frac in tableRowSplits) {
                        val rowY = top + h * frac.coerceIn(0.05f, 0.95f)
                        path.moveTo(left, rowY)
                        path.lineTo(right, rowY)
                    }
                }
            }
            else -> {}
        }
    }

    fun getBounds(): RectF {
        cachedBounds?.let { return it }
        val rect = RectF()
        getPath().computeBounds(rect, true)
        // Inflate by stroke width for hit-testing
        val pad = max(strokeWidth / 2f, 15f)
        rect.inset(-pad, -pad)
        cachedBounds = rect
        return rect
    }

    fun intersects(point: PointF, thresholdRadius: Float): Boolean {
        val bounds = getBounds()
        if (!bounds.contains(point.x, point.y)) {
            // Early exit if outside bounding box
            val distToBox = distanceToRect(point, bounds)
            if (distToBox > thresholdRadius) return false
        }

        // Detailed distance check against points and stroke segments
        val thresh = thresholdRadius + strokeWidth / 2f
        val thresholdSq = thresh * thresh
        if (points.isNotEmpty()) {
            for (p in points) {
                val dx = p.x - point.x
                val dy = p.y - point.y
                if (dx * dx + dy * dy <= thresholdSq) {
                    return true
                }
            }
            for (i in 0 until points.size - 1) {
                if (distToSegment(point, points[i], points[i + 1]) <= thresh) {
                    return true
                }
            }
        } else if (startPoint != null && endPoint != null) {
            if (toolType == ToolType.SHAPE && shapeType != ShapeType.LINE && shapeType != ShapeType.DASHED_LINE) {
                val pm = android.graphics.PathMeasure(getPath(), false)
                val pos = floatArrayOf(0f, 0f)
                do {
                    val len = pm.length
                    if (len > 0f) {
                        val samples = max(12, (len / max(8f, thresh * 0.8f)).toInt().coerceAtMost(80))
                        for (i in 0..samples) {
                            pm.getPosTan(len * i / samples, pos, null)
                            val dx = pos[0] - point.x
                            val dy = pos[1] - point.y
                            if (dx * dx + dy * dy <= thresholdSq) return true
                        }
                    }
                } while (pm.nextContour())
            } else {
                val dist = distToSegment(point, startPoint!!, endPoint!!)
                if (dist <= thresh) return true
            }
        }
        return false
    }

    private fun distanceToRect(p: PointF, r: RectF): Float {
        val dx = max(0f, max(r.left - p.x, p.x - r.right))
        val dy = max(0f, max(r.top - p.y, p.y - r.bottom))
        return sqrt(dx * dx + dy * dy)
    }

    private fun distToSegment(p: PointF, v: DrawingPoint, w: DrawingPoint): Float {
        val l2 = (w.x - v.x) * (w.x - v.x) + (w.y - v.y) * (w.y - v.y)
        if (l2 == 0f) return sqrt((p.x - v.x) * (p.x - v.x) + (p.y - v.y) * (p.y - v.y))
        val t = max(0f, min(1f, ((p.x - v.x) * (w.x - v.x) + (p.y - v.y) * (w.y - v.y)) / l2))
        val projectionX = v.x + t * (w.x - v.x)
        val projectionY = v.y + t * (w.y - v.y)
        val dx = p.x - projectionX
        val dy = p.y - projectionY
        return sqrt(dx * dx + dy * dy)
    }

    fun translate(dx: Float, dy: Float) {
        if (points.isNotEmpty()) {
            for (i in points.indices) {
                val p = points[i]
                points[i] = DrawingPoint(p.x + dx, p.y + dy, p.pressure, p.timestamp)
            }
        }
        if (startPoint != null) {
            startPoint = DrawingPoint(startPoint!!.x + dx, startPoint!!.y + dy, startPoint!!.pressure, startPoint!!.timestamp)
        }
        if (endPoint != null) {
            endPoint = DrawingPoint(endPoint!!.x + dx, endPoint!!.y + dy, endPoint!!.pressure, endPoint!!.timestamp)
        }
        invalidateCache()
    }

    fun scale(scaleX: Float, scaleY: Float, anchorX: Float, anchorY: Float) {
        if (points.isNotEmpty()) {
            for (i in points.indices) {
                val p = points[i]
                points[i] = DrawingPoint(
                    anchorX + (p.x - anchorX) * scaleX,
                    anchorY + (p.y - anchorY) * scaleY,
                    p.pressure,
                    p.timestamp
                )
            }
        }
        if (startPoint != null) {
            startPoint = DrawingPoint(
                anchorX + (startPoint!!.x - anchorX) * scaleX,
                anchorY + (startPoint!!.y - anchorY) * scaleY,
                startPoint!!.pressure,
                startPoint!!.timestamp
            )
        }
        if (endPoint != null) {
            endPoint = DrawingPoint(
                anchorX + (endPoint!!.x - anchorX) * scaleX,
                anchorY + (endPoint!!.y - anchorY) * scaleY,
                endPoint!!.pressure,
                endPoint!!.timestamp
            )
        }
        // Only scale stroke width on proportional dual-axis zoom; preserve crisp thickness on single-axis edge resize
        if (abs(scaleX - 1f) > 0.001f && abs(scaleY - 1f) > 0.001f) {
            strokeWidth = (strokeWidth * ((scaleX + scaleY) / 2f)).coerceIn(1f, 100f)
        }
        invalidateCache()
    }

    fun rotate(angleDeg: Float, anchorX: Float, anchorY: Float) {
        if (angleDeg == 0f) return
        val rad = Math.toRadians(angleDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        fun rotPoint(x: Float, y: Float): PointF {
            val dx = x - anchorX
            val dy = y - anchorY
            return PointF(anchorX + dx * cosA - dy * sinA, anchorY + dx * sinA + dy * cosA)
        }

        if (points.isNotEmpty()) {
            for (i in points.indices) {
                val p = points[i]
                val np = rotPoint(p.x, p.y)
                points[i] = DrawingPoint(np.x, np.y, p.pressure, p.timestamp)
            }
        }
        if (startPoint != null) {
            val np = rotPoint(startPoint!!.x, startPoint!!.y)
            startPoint = DrawingPoint(np.x, np.y, startPoint!!.pressure, startPoint!!.timestamp)
        }
        if (endPoint != null) {
            val np = rotPoint(endPoint!!.x, endPoint!!.y)
            endPoint = DrawingPoint(np.x, np.y, endPoint!!.pressure, endPoint!!.timestamp)
        }
        invalidateCache()
    }

    fun deepCopy(): DrawingStroke {
        val newPoints = points.map { DrawingPoint(it.x, it.y, it.pressure, it.timestamp) }.toMutableList()
        val newStart = startPoint?.let { DrawingPoint(it.x, it.y, it.pressure, it.timestamp) }
        val newEnd = endPoint?.let { DrawingPoint(it.x, it.y, it.pressure, it.timestamp) }
        return DrawingStroke(
            id = UUID.randomUUID().toString(),
            points = newPoints,
            color = color,
            strokeWidth = strokeWidth,
            toolType = toolType,
            penStyle = penStyle,
            shapeType = shapeType,
            customShapeId = customShapeId,
            startPoint = newStart,
            endPoint = newEnd,
            isFilled = isFilled,
            fillColor = fillColor,
            curveSign = curveSign,
            tableColSplits = tableColSplits.toMutableList(),
            tableRowSplits = tableRowSplits.toMutableList(),
            startConnectedTargetId = startConnectedTargetId,
            endConnectedTargetId = endConnectedTargetId
        )
    }

    fun restoreFrom(other: DrawingStroke) {
        points.clear()
        points.addAll(other.points.map { DrawingPoint(it.x, it.y, it.pressure, it.timestamp) })
        startPoint = other.startPoint?.let { DrawingPoint(it.x, it.y, it.pressure, it.timestamp) }
        endPoint = other.endPoint?.let { DrawingPoint(it.x, it.y, it.pressure, it.timestamp) }
        strokeWidth = other.strokeWidth
        color = other.color
        toolType = other.toolType
        penStyle = other.penStyle
        shapeType = other.shapeType
        customShapeId = other.customShapeId
        isFilled = other.isFilled
        fillColor = other.fillColor
        curveSign = other.curveSign
        tableColSplits.clear()
        tableColSplits.addAll(other.tableColSplits)
        tableRowSplits.clear()
        tableRowSplits.addAll(other.tableRowSplits)
        startConnectedTargetId = other.startConnectedTargetId
        endConnectedTargetId = other.endConnectedTargetId
        invalidateCache()
    }
}

enum class ImageHandleType {
    NONE,
    TOP_LEFT,
    TOP_CENTER,
    TOP_RIGHT,
    RIGHT_CENTER,
    BOTTOM_RIGHT,
    BOTTOM_CENTER,
    BOTTOM_LEFT,
    LEFT_CENTER,
    ROTATION,
    ACTION_DELETE,
    ACTION_COPY,
    ACTION_DRAW,
    ACTION_LOCK_TOGGLE,
    ACTION_EDIT,
    ACTION_TO_TEXT;

    fun isMiddleEdge(): Boolean =
        this == TOP_CENTER || this == RIGHT_CENTER || this == BOTTOM_CENTER || this == LEFT_CENTER
}

internal object BoxHandleGeometry {
    fun dstRect(x: Float, y: Float, width: Float, height: Float): RectF {
        val halfW = width / 2f
        val halfH = height / 2f
        return RectF(x - halfW, y - halfH, x + halfW, y + halfH)
    }

    fun rotatedBoundingBox(x: Float, y: Float, width: Float, height: Float, rotationDeg: Float): RectF {
        if (rotationDeg == 0f) return dstRect(x, y, width, height)
        val rad = Math.toRadians(rotationDeg.toDouble())
        val cosA = abs(cos(rad)).toFloat()
        val sinA = abs(sin(rad)).toFloat()
        return dstRect(x, y, width * cosA + height * sinA, width * sinA + height * cosA)
    }

    fun uprightActionMenuCardRect(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotationDeg: Float,
        scaleFactor: Float,
        rowCount: Int = 2,
        cardWidthDp: Float = 105f
    ): RectF {
        val bbox = rotatedBoundingBox(x, y, width, height, rotationDeg)
        return actionMenuCardRect(bbox, scaleFactor, rowCount, cardWidthDp)
    }

    fun actionMenuCardRect(
        dst: RectF,
        scaleFactor: Float,
        rowCount: Int = 2,
        cardWidthDp: Float = 105f
    ): RectF {
        val safeScale = scaleFactor.coerceAtLeast(0.1f)
        val cardMargin = 12f / safeScale
        val cardWidth = cardWidthDp / safeScale
        val cardHeight = (38f * rowCount) / safeScale
        val cardLeft = dst.right + cardMargin
        val cardTop = dst.top
        return RectF(cardLeft, cardTop, cardLeft + cardWidth, cardTop + cardHeight)
    }

    fun rotationHandlePos(dst: RectF, scaleFactor: Float): PointF {
        val safeScale = scaleFactor.coerceAtLeast(0.1f)
        val stemLen = 24f / safeScale
        return PointF(dst.centerX(), dst.top - stemLen)
    }

    fun getHandleHit(
        worldX: Float,
        worldY: Float,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotation: Float,
        scaleFactor: Float,
        thirdAction: ImageHandleType = ImageHandleType.NONE,
        cardWidthDp: Float = 105f,
        isDrawCopyDeleteOrder: Boolean = false,
        hasLockRow: Boolean = false,
        isLocked: Boolean = false
    ): ImageHandleType {
        val safeScale = scaleFactor.coerceAtLeast(0.1f)

        // 1. Upright Floating Action Card (tested in world coords so it never rotates)
        val rows = when {
            isDrawCopyDeleteOrder && hasLockRow -> 4
            isDrawCopyDeleteOrder || thirdAction != ImageHandleType.NONE -> 3
            else -> 2
        }
        val cardRect = uprightActionMenuCardRect(x, y, width, height, rotation, safeScale, rows, cardWidthDp)
        val pad = 6f / safeScale
        val paddedCard = RectF(cardRect.left - pad, cardRect.top - pad, cardRect.right + pad, cardRect.bottom + pad)
        if (paddedCard.contains(worldX, worldY)) {
            val rowH = cardRect.height() / rows
            return if (isDrawCopyDeleteOrder && hasLockRow) {
                when {
                    worldY <= cardRect.top + rowH -> ImageHandleType.ACTION_LOCK_TOGGLE
                    worldY <= cardRect.top + rowH * 2f -> ImageHandleType.ACTION_DRAW
                    worldY <= cardRect.top + rowH * 3f -> ImageHandleType.ACTION_COPY
                    else -> ImageHandleType.ACTION_DELETE
                }
            } else if (isDrawCopyDeleteOrder) {
                when {
                    worldY <= cardRect.top + rowH -> ImageHandleType.ACTION_DRAW
                    worldY <= cardRect.top + rowH * 2f -> ImageHandleType.ACTION_COPY
                    else -> ImageHandleType.ACTION_DELETE
                }
            } else {
                when {
                    worldY <= cardRect.top + rowH -> ImageHandleType.ACTION_DELETE
                    worldY <= cardRect.top + rowH * 2f || thirdAction == ImageHandleType.NONE -> ImageHandleType.ACTION_COPY
                    else -> thirdAction
                }
            }
        }

        if (isLocked) return ImageHandleType.NONE

        val local = WhiteboardImage.unrotatePoint(worldX, worldY, x, y, -rotation)
        val dst = dstRect(x, y, width, height)

        // 2. Rotation Handle
        val rotCenter = rotationHandlePos(dst, safeScale)
        val rotHitRadius = max(24f / safeScale, 36f)
        val dxRot = local.x - rotCenter.x
        val dyRot = local.y - rotCenter.y
        if (dxRot * dxRot + dyRot * dyRot <= rotHitRadius * rotHitRadius) {
            return ImageHandleType.ROTATION
        }

        // 3. 8 Resize Handles
        val handleHitRadius = max(20f / safeScale, 32f)
        val handleRadiusSq = handleHitRadius * handleHitRadius

        fun isNear(hx: Float, hy: Float): Boolean {
            val dx = local.x - hx
            val dy = local.y - hy
            return (dx * dx + dy * dy) <= handleRadiusSq
        }

        if (isNear(dst.left, dst.top)) return ImageHandleType.TOP_LEFT
        if (isNear(dst.right, dst.top)) return ImageHandleType.TOP_RIGHT
        if (isNear(dst.left, dst.bottom)) return ImageHandleType.BOTTOM_LEFT
        if (isNear(dst.right, dst.bottom)) return ImageHandleType.BOTTOM_RIGHT
        if (isNear(dst.centerX(), dst.top)) return ImageHandleType.TOP_CENTER
        if (isNear(dst.right, dst.centerY())) return ImageHandleType.RIGHT_CENTER
        if (isNear(dst.centerX(), dst.bottom)) return ImageHandleType.BOTTOM_CENTER
        if (isNear(dst.left, dst.centerY())) return ImageHandleType.LEFT_CENTER

        return ImageHandleType.NONE
    }
}

data class CroppedBoxResult(
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val cropRect: RectF
)

data class WhiteboardImage(
    val id: String = UUID.randomUUID().toString(),
    var bitmap: Bitmap,
    var x: Float, // Center X
    var y: Float, // Center Y
    var width: Float,
    var height: Float,
    var rotation: Float = 0f,
    var isSelected: Boolean = false,
    var srcCropRect: RectF = RectF(0f, 0f, 1f, 1f),
    var isDocumentPage: Boolean = false,
    var isLocked: Boolean = false
) {
    companion object {
        fun unrotatePoint(px: Float, py: Float, cx: Float, cy: Float, angleDeg: Float): PointF {
            if (angleDeg == 0f) return PointF(px, py)
            val rad = Math.toRadians(angleDeg.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val dx = px - cx
            val dy = py - cy
            return PointF(
                cx + dx * cosA - dy * sinA,
                cy + dx * sinA + dy * cosA
            )
        }

        /**
         * Computes updated world bounds and normalized [0..1] source crop rect when dragging
         * a middle edge handle on an image, anchoring the opposite edge without stretching.
         */
        fun computeMiddleEdgeCrop(
            handle: ImageHandleType,
            currentWorldX: Float,
            currentWorldY: Float,
            initCenterX: Float,
            initCenterY: Float,
            initW: Float,
            initH: Float,
            initRot: Float,
            initCrop: RectF,
            anchorX: Float,
            anchorY: Float
        ): CroppedBoxResult {
            val localCur = unrotatePoint(currentWorldX, currentWorldY, initCenterX, initCenterY, -initRot)
            val safeW = initW.coerceAtLeast(1f)
            val safeH = initH.coerceAtLeast(1f)
            val cropW = initCrop.width().coerceAtLeast(0.01f)
            val cropH = initCrop.height().coerceAtLeast(0.01f)
            val cropPerWorldX = cropW / safeW
            val cropPerWorldY = cropH / safeH
            val minNormW = min(max(0.04f, 40f * cropPerWorldX), cropW * 0.9f)
            val minNormH = min(max(0.04f, 40f * cropPerWorldY), cropH * 0.9f)

            var newW = initW
            var newH = initH
            var newLocalCenterX = initCenterX
            var newLocalCenterY = initCenterY
            val newCrop = RectF(initCrop)

            when (handle) {
                ImageHandleType.RIGHT_CENTER -> {
                    val deltaCrop = (localCur.x - (initCenterX + initW / 2f)) * cropPerWorldX
                    newCrop.right = (initCrop.right + deltaCrop).coerceIn(initCrop.left + minNormW, 1f)
                    newW = (newCrop.right - initCrop.left) / cropPerWorldX
                    newLocalCenterX = anchorX + newW / 2f
                    newLocalCenterY = anchorY
                }
                ImageHandleType.LEFT_CENTER -> {
                    val deltaCrop = (localCur.x - (initCenterX - initW / 2f)) * cropPerWorldX
                    newCrop.left = (initCrop.left + deltaCrop).coerceIn(0f, initCrop.right - minNormW)
                    newW = (initCrop.right - newCrop.left) / cropPerWorldX
                    newLocalCenterX = anchorX - newW / 2f
                    newLocalCenterY = anchorY
                }
                ImageHandleType.BOTTOM_CENTER -> {
                    val deltaCrop = (localCur.y - (initCenterY + initH / 2f)) * cropPerWorldY
                    newCrop.bottom = (initCrop.bottom + deltaCrop).coerceIn(initCrop.top + minNormH, 1f)
                    newH = (newCrop.bottom - initCrop.top) / cropPerWorldY
                    newLocalCenterX = anchorX
                    newLocalCenterY = anchorY + newH / 2f
                }
                ImageHandleType.TOP_CENTER -> {
                    val deltaCrop = (localCur.y - (initCenterY - initH / 2f)) * cropPerWorldY
                    newCrop.top = (initCrop.top + deltaCrop).coerceIn(0f, initCrop.bottom - minNormH)
                    newH = (initCrop.bottom - newCrop.top) / cropPerWorldY
                    newLocalCenterX = anchorX
                    newLocalCenterY = anchorY - newH / 2f
                }
                else -> {}
            }

            val worldCenter = unrotatePoint(newLocalCenterX, newLocalCenterY, initCenterX, initCenterY, initRot)
            return CroppedBoxResult(worldCenter.x, worldCenter.y, newW, newH, newCrop)
        }
    }

    /** Pixel source rect derived from normalized [srcCropRect] for drawBitmap(). */
    fun getSrcPixelRect(): Rect {
        val bw = bitmap.width.coerceAtLeast(1)
        val bh = bitmap.height.coerceAtLeast(1)
        val l = (srcCropRect.left.coerceIn(0f, 0.99f) * bw).toInt().coerceIn(0, bw - 1)
        val t = (srcCropRect.top.coerceIn(0f, 0.99f) * bh).toInt().coerceIn(0, bh - 1)
        val r = (srcCropRect.right.coerceIn(srcCropRect.left + 0.01f, 1f) * bw).toInt().coerceIn(l + 1, bw)
        val b = (srcCropRect.bottom.coerceIn(srcCropRect.top + 0.01f, 1f) * bh).toInt().coerceIn(t + 1, bh)
        return Rect(l, t, r, b)
    }

    fun contains(worldX: Float, worldY: Float): Boolean {
        val local = unrotatePoint(worldX, worldY, x, y, -rotation)
        val halfW = width / 2f
        val halfH = height / 2f
        return local.x in (x - halfW)..(x + halfW) && local.y in (y - halfH)..(y + halfH)
    }

    fun getDstRect(): RectF {
        val halfW = width / 2f
        val halfH = height / 2f
        return RectF(x - halfW, y - halfH, x + halfW, y + halfH)
    }

    fun getBounds(): RectF = getDstRect()

    fun getActionMenuCardRect(scaleFactor: Float): RectF =
        BoxHandleGeometry.uprightActionMenuCardRect(
            x, y, width, height, rotation, scaleFactor,
            rowCount = if (isDocumentPage) 4 else 3
        )

    fun getLockRowRect(scaleFactor: Float): RectF {
        val card = getActionMenuCardRect(scaleFactor)
        val rows = if (isDocumentPage) 4f else 3f
        return RectF(card.left, card.top, card.right, card.top + card.height() / rows)
    }

    fun getDrawRowRect(scaleFactor: Float): RectF {
        val card = getActionMenuCardRect(scaleFactor)
        val rows = if (isDocumentPage) 4f else 3f
        val rowH = card.height() / rows
        val idx = if (isDocumentPage) 1f else 0f
        return RectF(card.left, card.top + rowH * idx, card.right, card.top + rowH * (idx + 1f))
    }

    fun getCopyRowRect(scaleFactor: Float): RectF {
        val card = getActionMenuCardRect(scaleFactor)
        val rows = if (isDocumentPage) 4f else 3f
        val rowH = card.height() / rows
        val idx = if (isDocumentPage) 2f else 1f
        return RectF(card.left, card.top + rowH * idx, card.right, card.top + rowH * (idx + 1f))
    }

    fun getDeleteRowRect(scaleFactor: Float): RectF {
        val card = getActionMenuCardRect(scaleFactor)
        val rows = if (isDocumentPage) 4f else 3f
        val rowH = card.height() / rows
        val idx = if (isDocumentPage) 3f else 2f
        return RectF(card.left, card.top + rowH * idx, card.right, card.bottom)
    }

    fun getRotationHandlePos(scaleFactor: Float): PointF {
        val dst = getDstRect()
        val stemLen = 24f / scaleFactor
        return PointF(dst.centerX(), dst.top - stemLen)
    }

    fun getHandleHit(worldX: Float, worldY: Float, scaleFactor: Float): ImageHandleType =
        BoxHandleGeometry.getHandleHit(
            worldX = worldX,
            worldY = worldY,
            x = x,
            y = y,
            width = width,
            height = height,
            rotation = rotation,
            scaleFactor = scaleFactor,
            thirdAction = ImageHandleType.NONE,
            isDrawCopyDeleteOrder = true,
            hasLockRow = isDocumentPage,
            isLocked = isLocked
        )

    fun getResizeHandlePos(): PointF {
        return PointF(x + width / 2f, y + height / 2f)
    }

    fun isResizeHandleHit(worldX: Float, worldY: Float, hitRadius: Float = 120f): Boolean {
        val h = getResizeHandlePos()
        val dx = worldX - h.x
        val dy = worldY - h.y
        val r = max(hitRadius, 100f)
        if ((dx * dx + dy * dy) <= (r * r)) return true

        // Also hit if within corner quadrant (near bottom-right)
        val halfW = width / 2f
        val halfH = height / 2f
        val cornerW = min(width * 0.4f, r * 1.3f)
        val cornerH = min(height * 0.4f, r * 1.3f)
        val inCornerX = worldX in (x + halfW - cornerW)..(x + halfW + r)
        val inCornerY = worldY in (y + halfH - cornerH)..(y + halfH + r)
        return inCornerX && inCornerY
    }

    fun getMenuButtonPos(): PointF {
        return PointF(x + width / 2f, y - height / 2f)
    }

    fun isMenuButtonHit(worldX: Float, worldY: Float, hitRadius: Float = 120f): Boolean {
        val m = getMenuButtonPos()
        val dx = worldX - m.x
        val dy = worldY - m.y
        val r = max(hitRadius, 100f)
        if ((dx * dx + dy * dy) <= (r * r)) return true

        // Also hit if within corner quadrant (near top-right)
        val halfW = width / 2f
        val halfH = height / 2f
        val cornerW = min(width * 0.4f, r * 1.3f)
        val cornerH = min(height * 0.4f, r * 1.3f)
        val inCornerX = worldX in (x + halfW - cornerW)..(x + halfW + r)
        val inCornerY = worldY in (y - halfH - r)..(y - halfH + cornerH)
        return inCornerX && inCornerY
    }

    fun translate(dx: Float, dy: Float) {
        x += dx
        y += dy
    }

    fun scale(scaleX: Float, scaleY: Float, anchorX: Float, anchorY: Float) {
        val newCenterX = anchorX + (x - anchorX) * scaleX
        val newCenterY = anchorY + (y - anchorY) * scaleY
        x = newCenterX
        y = newCenterY
        width = (width * scaleX).coerceIn(40f, 6000f)
        height = (height * scaleY).coerceIn(40f, 6000f)
    }

    fun rotateAround(angleDeg: Float, anchorX: Float, anchorY: Float) {
        if (angleDeg == 0f) return
        val rad = Math.toRadians(angleDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val dx = x - anchorX
        val dy = y - anchorY
        x = anchorX + dx * cosA - dy * sinA
        y = anchorY + dx * sinA + dy * cosA
        rotation = (rotation + angleDeg) % 360f
        if (rotation < 0f) rotation += 360f
    }

    fun deepCopy(): WhiteboardImage {
        return WhiteboardImage(
            id = UUID.randomUUID().toString(),
            bitmap = bitmap,
            x = x,
            y = y,
            width = width,
            height = height,
            rotation = rotation,
            isSelected = false,
            srcCropRect = RectF(srcCropRect),
            isDocumentPage = isDocumentPage,
            isLocked = isLocked
        )
    }
}

data class ImageTransformState(
    val image: WhiteboardImage,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val rotation: Float,
    val srcCropRect: RectF = RectF(0f, 0f, 1f, 1f)
)

data class WhiteboardText(
    val id: String = UUID.randomUUID().toString(),
    var text: String,
    var x: Float,
    var y: Float,
    var width: Float,
    var height: Float,
    var fontSize: Float = 44f,
    var color: Int = Color.WHITE,
    var rotation: Float = 0f,
    var isSelected: Boolean = false
) {
    companion object {
        fun buildTextPaint(fontSize: Float, color: Int): TextPaint {
            return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = fontSize.coerceIn(14f, 220f)
                this.color = color
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
        }

        fun createFitted(
            text: String,
            centerX: Float,
            centerY: Float,
            fontSize: Float,
            color: Int,
            maxWrapWidth: Float = 960f
        ): WhiteboardText {
            val clean = text.ifBlank { "Text" }
            val paint = buildTextPaint(fontSize, color)
            val lines = clean.split('\n')
            val maxLineWidth = lines.maxOfOrNull { paint.measureText(it.ifEmpty { " " }) } ?: 80f
            val targetWidth = max(90f, min(maxWrapWidth, maxLineWidth + 32f))
            val layout = buildStaticLayout(clean, paint, targetWidth)
            val targetHeight = computeTightHeight(clean, paint, layout)
            return WhiteboardText(
                text = clean,
                x = centerX,
                y = centerY,
                width = targetWidth,
                height = targetHeight,
                fontSize = fontSize.coerceIn(14f, 220f),
                color = color
            )
        }

        fun buildStaticLayout(text: String, paint: TextPaint, width: Float): StaticLayout {
            val intWidth = max(40, width.toInt() - 16)
            return StaticLayout.Builder
                .obtain(text, 0, text.length, paint, intWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.12f)
                .setIncludePad(false)
                .build()
        }

        private fun computeTightHeight(text: String, paint: TextPaint, layout: StaticLayout): Float {
            val lastLine = (layout.lineCount - 1).coerceAtLeast(0)
            val baseline = layout.getLineBaseline(lastLine).toFloat()
            val textBounds = Rect()
            val lineStart = layout.getLineStart(lastLine)
            val lineEnd = layout.getLineEnd(lastLine)
            if (lineEnd > lineStart) {
                paint.getTextBounds(text, lineStart, lineEnd, textBounds)
            }
            val descenderSpace = max(textBounds.bottom.toFloat(), paint.textSize * 0.10f)
            return max(max(paint.textSize * 1.12f, 68f), baseline + descenderSpace + 12f)
        }
    }

    fun refitToText() {
        val clean = text.ifEmpty { " " }
        val paint = buildTextPaint(fontSize, color)
        val lines = clean.split('\n')
        val naturalW = (lines.maxOfOrNull { paint.measureText(it.ifEmpty { " " }) } ?: 80f) + 32f
        width = max(width, min(2400f, naturalW)).coerceAtLeast(90f)
        val layout = buildStaticLayout(clean, paint, width)
        height = computeTightHeight(clean, paint, layout)
    }

    fun translate(dx: Float, dy: Float) {
        x += dx
        y += dy
    }

    fun scale(sx: Float, sy: Float, pivotX: Float, pivotY: Float) {
        val avgScale = (abs(sx) + abs(sy)) / 2f
        val local = WhiteboardImage.unrotatePoint(x, y, pivotX, pivotY, -0f)
        x = pivotX + (local.x - pivotX) * sx
        y = pivotY + (local.y - pivotY) * sy
        width = max(60f, width * abs(sx))
        height = max(36f, height * abs(sy))
        fontSize = (fontSize * avgScale).coerceIn(14f, 220f)
    }

    fun rotateAround(deltaDeg: Float, pivotX: Float, pivotY: Float) {
        val rad = Math.toRadians(deltaDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val dx = x - pivotX
        val dy = y - pivotY
        x = pivotX + dx * cosA - dy * sinA
        y = pivotY + dx * sinA + dy * cosA
        rotation += deltaDeg
    }

    fun contains(worldX: Float, worldY: Float): Boolean {
        val local = WhiteboardImage.unrotatePoint(worldX, worldY, x, y, -rotation)
        val dst = getDstRect()
        return dst.contains(local.x, local.y)
    }

    fun intersects(cx: Float, cy: Float, radius: Float): Boolean {
        val local = WhiteboardImage.unrotatePoint(cx, cy, x, y, -rotation)
        val dst = getDstRect()
        return local.x in (dst.left - radius)..(dst.right + radius) &&
            local.y in (dst.top - radius)..(dst.bottom + radius)
    }

    fun getDstRect(): RectF = BoxHandleGeometry.dstRect(x, y, width, height)

    fun getBounds(): RectF = getDstRect()

    fun getActionMenuCardRect(scaleFactor: Float): RectF =
        BoxHandleGeometry.uprightActionMenuCardRect(x, y, width, height, rotation, scaleFactor, rowCount = 3)

    fun getDeleteRowRect(scaleFactor: Float): RectF {
        val card = getActionMenuCardRect(scaleFactor)
        val rowH = card.height() / 3f
        return RectF(card.left, card.top, card.right, card.top + rowH)
    }

    fun getCopyRowRect(scaleFactor: Float): RectF {
        val card = getActionMenuCardRect(scaleFactor)
        val rowH = card.height() / 3f
        return RectF(card.left, card.top + rowH, card.right, card.top + rowH * 2f)
    }

    fun getEditRowRect(scaleFactor: Float): RectF {
        val card = getActionMenuCardRect(scaleFactor)
        val rowH = card.height() / 3f
        return RectF(card.left, card.top + rowH * 2f, card.right, card.bottom)
    }

    fun getRotationHandlePos(scaleFactor: Float): PointF =
        BoxHandleGeometry.rotationHandlePos(getDstRect(), scaleFactor)

    fun getHandleHit(worldX: Float, worldY: Float, scaleFactor: Float): ImageHandleType =
        BoxHandleGeometry.getHandleHit(
            worldX = worldX,
            worldY = worldY,
            x = x,
            y = y,
            width = width,
            height = height,
            rotation = rotation,
            scaleFactor = scaleFactor,
            thirdAction = ImageHandleType.ACTION_EDIT
        )

    fun deepCopy(offsetX: Float = 0f, offsetY: Float = 0f): WhiteboardText {
        return WhiteboardText(
            text = text,
            x = x + offsetX,
            y = y + offsetY,
            width = width,
            height = height,
            fontSize = fontSize,
            color = color,
            rotation = rotation,
            isSelected = false
        )
    }
}

data class TextTransformState(
    val textItem: WhiteboardText,
    val text: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val fontSize: Float,
    val rotation: Float
)

data class WhiteboardSelectionGroup(
    val strokes: MutableList<DrawingStroke> = mutableListOf(),
    val images: MutableList<WhiteboardImage> = mutableListOf(),
    val texts: MutableList<WhiteboardText> = mutableListOf(),
    var x: Float = 0f,
    var y: Float = 0f,
    var width: Float = 0f,
    var height: Float = 0f,
    var rotation: Float = 0f
) {
    fun calculateBounds() {
        if (strokes.isEmpty() && images.isEmpty() && texts.isEmpty()) {
            width = 0f
            height = 0f
            return
        }

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE

        for (s in strokes) {
            val b = s.getBounds()
            minX = min(minX, b.left)
            minY = min(minY, b.top)
            maxX = max(maxX, b.right)
            maxY = max(maxY, b.bottom)
        }

        for (img in images) {
            val b = img.getDstRect()
            minX = min(minX, b.left)
            minY = min(minY, b.top)
            maxX = max(maxX, b.right)
            maxY = max(maxY, b.bottom)
        }

        for (txt in texts) {
            val b = txt.getDstRect()
            minX = min(minX, b.left)
            minY = min(minY, b.top)
            maxX = max(maxX, b.right)
            maxY = max(maxY, b.bottom)
        }

        val pad = 16f
        minX -= pad
        minY -= pad
        maxX += pad
        maxY += pad

        width = max(60f, maxX - minX)
        height = max(60f, maxY - minY)
        x = minX + width / 2f
        y = minY + height / 2f
        rotation = 0f
    }

    fun contains(worldX: Float, worldY: Float): Boolean {
        val local = WhiteboardImage.unrotatePoint(worldX, worldY, x, y, -rotation)
        val halfW = width / 2f
        val halfH = height / 2f
        return local.x in (x - halfW)..(x + halfW) && local.y in (y - halfH)..(y + halfH)
    }

    fun getDstRect(): RectF {
        val halfW = width / 2f
        val halfH = height / 2f
        return RectF(x - halfW, y - halfH, x + halfW, y + halfH)
    }

    fun getBounds(): RectF = getDstRect()

    fun getActionMenuCardRect(scaleFactor: Float, showToTextAction: Boolean = false): RectF =
        BoxHandleGeometry.uprightActionMenuCardRect(
            x, y, width, height, rotation, scaleFactor,
            rowCount = if (showToTextAction) 3 else 2
        )

    fun getDeleteRowRect(scaleFactor: Float, showToTextAction: Boolean = false): RectF {
        val card = getActionMenuCardRect(scaleFactor, showToTextAction)
        val rows = if (showToTextAction) 3 else 2
        return RectF(card.left, card.top, card.right, card.top + card.height() / rows)
    }

    fun getCopyRowRect(scaleFactor: Float, showToTextAction: Boolean = false): RectF {
        val card = getActionMenuCardRect(scaleFactor, showToTextAction)
        val rows = if (showToTextAction) 3 else 2
        val rowH = card.height() / rows
        return RectF(card.left, card.top + rowH, card.right, card.top + rowH * 2f)
    }

    fun getToTextRowRect(scaleFactor: Float): RectF {
        val card = getActionMenuCardRect(scaleFactor, showToTextAction = true)
        val rowH = card.height() / 3f
        return RectF(card.left, card.top + rowH * 2f, card.right, card.bottom)
    }

    fun getRotationHandlePos(scaleFactor: Float): PointF {
        val dst = getDstRect()
        val stemLen = 24f / scaleFactor
        return PointF(dst.centerX(), dst.top - stemLen)
    }

    fun getHandleHit(
        worldX: Float,
        worldY: Float,
        scaleFactor: Float,
        showToTextAction: Boolean = false
    ): ImageHandleType = BoxHandleGeometry.getHandleHit(
        worldX = worldX,
        worldY = worldY,
        x = x,
        y = y,
        width = width,
        height = height,
        rotation = rotation,
        scaleFactor = scaleFactor,
        thirdAction = if (showToTextAction) ImageHandleType.ACTION_TO_TEXT else ImageHandleType.NONE
    )
}

enum class EraserMode {
    PIXEL,
    ELEMENT,
    SELECTION
}

data class UserToolState(
    var toolType: ToolType = ToolType.PEN,
    var penStyle: PenStyle = PenStyle.NORMAL,
    var color: Int = Color.WHITE,
    var strokeWidth: Float = 8f,
    var highlighterColor: Int = Color.parseColor("#FACC15"),
    var highlighterWidth: Float = 32f,
    var highlighterStyle: PenStyle = PenStyle.NORMAL,
    var laserColor: Int = Color.parseColor("#EF4444"),
    var laserWidth: Float = 14f,
    var shapeType: ShapeType = ShapeType.NONE,
    var customShapeId: String? = null,
    var shapeFilled: Boolean = false,
    var shapeFillColor: Int = Color.TRANSPARENT,
    var eraserRadius: Float = 35f,
    var eraserMode: EraserMode = EraserMode.PIXEL,
    var eraserEraseImages: Boolean = false
) {
    fun copyFrom(other: UserToolState) {
        toolType = other.toolType
        penStyle = other.penStyle
        color = other.color
        strokeWidth = other.strokeWidth
        highlighterColor = other.highlighterColor
        highlighterWidth = other.highlighterWidth
        highlighterStyle = other.highlighterStyle
        laserColor = other.laserColor
        laserWidth = other.laserWidth
        shapeType = other.shapeType
        customShapeId = other.customShapeId
        shapeFilled = other.shapeFilled
        shapeFillColor = other.shapeFillColor
        eraserRadius = other.eraserRadius
        eraserMode = other.eraserMode
        eraserEraseImages = other.eraserEraseImages
    }
}
