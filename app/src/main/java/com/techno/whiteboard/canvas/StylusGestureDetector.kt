package com.techno.whiteboard.canvas

import android.graphics.PointF
import android.graphics.RectF
import com.techno.whiteboard.model.DrawingPoint
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.ToolType
import com.techno.whiteboard.model.WhiteboardImage
import com.techno.whiteboard.model.WhiteboardText
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-geometry gesture analyzer for simple buttonless smartboard styluses.
 * Detects:
 * 1) Scribble / wavy line over existing ink -> Scribble-to-Erase targets
 * 2) Closed loop around existing ink/images -> Circle-to-Select (Lasso)
 * 3) Weighted 3-point stroke smoothing -> anti-jitter ink stabilization
 */
object StylusGestureDetector {

    /**
     * Applies lightweight spatial smoothing to reduce IR frame quantization jitter
     * while preserving sharp corners and stroke endpoints.
     */
    fun smoothStrokeInPlace(stroke: DrawingStroke) {
        val pts = stroke.points
        if (pts.size < 4) return
        val copy = pts.toList()
        for (i in 1 until copy.size - 1) {
            val prev = copy[i - 1]
            val curr = copy[i]
            val next = copy[i + 1]
            val nx = 0.22f * prev.x + 0.56f * curr.x + 0.22f * next.x
            val ny = 0.22f * prev.y + 0.56f * curr.y + 0.22f * next.y
            pts[i] = DrawingPoint(nx, ny, curr.pressure, curr.timestamp)
        }
        stroke.invalidateCache()
    }

    /**
     * Checks if [stroke] is a scribble / wavy cross-out gesture drawn on top of existing strokes.
     * Returns the list of existing strokes that should be erased, or emptyList() if not a scribble.
     */
    fun detectScribbleEraseTargets(
        scribble: DrawingStroke,
        existingStrokes: List<DrawingStroke>,
        scaleFactor: Float
    ): List<DrawingStroke> {
        val pts = scribble.points
        if (pts.size < 5 || existingStrokes.isEmpty()) return emptyList()

        val bounds = computePointsBounds(pts)
        val w = bounds.width()
        val h = bounds.height()
        val diag = hypot(w, h)
        if (diag < max(24f / scaleFactor, 18f)) return emptyList()

        val totalLen = computePathLength(pts)
        if (totalLen < max(65f / scaleFactor, 45f)) return emptyList()

        // Resample polyline to suppress stationary sampling noise
        val step = (diag * 0.045f).coerceIn(5f / scaleFactor, 16f / scaleFactor).coerceAtLeast(4f)
        val resampled = resamplePath(pts, step)
        if (resampled.size < 6) return emptyList()

        val minSwing = max(8f / scaleFactor, min(diag * 0.10f, 20f / scaleFactor))
        val revX = countAxisReversals(resampled, useX = true, minSwing = minSwing)
        val revY = countAxisReversals(resampled, useX = false, minSwing = minSwing)
        val maxAxisRev = max(revX, revY)

        // Require deliberate back-and-forth scribble so normal cursive letters ("m", "w", "s") never trigger deletion
        if (maxAxisRev < 4 && !(maxAxisRev == 3 && totalLen >= diag * 2.0f)) return emptyList()
        if (totalLen < diag * 1.55f) return emptyList()

        // Expand scribble bounds slightly to pre-filter candidates
        val pad = max(scribble.strokeWidth, 18f / scaleFactor)
        val expandedBounds = RectF(bounds).apply { inset(-pad, -pad) }

        val targets = mutableListOf<DrawingStroke>()
        var totalCrossingClusters = 0

        for (candidate in existingStrokes) {
            val candBounds = candidate.getBounds()
            if (!RectF.intersects(expandedBounds, candBounds)) continue

            val hitRadius = max(14f / scaleFactor, (scribble.strokeWidth + candidate.strokeWidth) * 0.75f)
            val clusters = countStrokeCrossingClusters(resampled, candidate, hitRadius)
            if (clusters > 0) {
                targets.add(candidate)
                totalCrossingClusters += clusters
            }
        }

        if (targets.isEmpty()) return emptyList()

        // Confirm genuine cross-out intent:
        // Multiple crossing clusters across distinct strokes or dense local scribble (>= 4 reversals + 2.4x diag)
        val isMultiHit = (targets.size >= 2 && totalCrossingClusters >= 3) || totalCrossingClusters >= 3
        val isDenseLocalScribble = (totalLen >= diag * 2.4f && maxAxisRev >= 4)

        return if (isMultiHit || isDenseLocalScribble) targets else emptyList()
    }

    /**
     * Checks if [scribble] is a zig-zag/wavy gesture drawn across any [WhiteboardText] items.
     */
    fun detectScribbleEraseTextTargets(
        scribble: DrawingStroke,
        texts: List<WhiteboardText>,
        scaleFactor: Float
    ): List<WhiteboardText> {
        val pts = scribble.points
        if (pts.size < 5 || texts.isEmpty()) return emptyList()
        val bounds = computePointsBounds(pts)
        val diag = hypot(bounds.width(), bounds.height())
        if (diag < max(24f / scaleFactor, 18f)) return emptyList()
        val totalLen = computePathLength(pts)
        if (totalLen < max(65f / scaleFactor, 45f) || totalLen < diag * 1.18f) return emptyList()

        val step = (diag * 0.045f).coerceIn(5f / scaleFactor, 16f / scaleFactor).coerceAtLeast(4f)
        val resampled = resamplePath(pts, step)
        if (resampled.size < 6) return emptyList()
        val minSwing = max(8f / scaleFactor, min(diag * 0.10f, 20f / scaleFactor))
        val maxAxisRev = max(
            countAxisReversals(resampled, useX = true, minSwing = minSwing),
            countAxisReversals(resampled, useX = false, minSwing = minSwing)
        )
        if (maxAxisRev < 3) return emptyList()

        return texts.filter { txt ->
            val dst = txt.getDstRect()
            if (!RectF.intersects(bounds, dst)) return@filter false
            val hits = resampled.count { pt -> txt.intersects(pt.x, pt.y, max(8f / scaleFactor, 6f)) }
            hits >= 4
        }
    }

    /**
     * Checks if [stroke] forms a single closed loop (suitable for Circle-to-Select).
     */
    fun isClosedLassoLoop(stroke: DrawingStroke, scaleFactor: Float): Boolean {
        val pts = stroke.points
        if (pts.size < 6) return false

        val bounds = computePointsBounds(pts)
        val w = bounds.width()
        val h = bounds.height()
        val minSize = max(28f / scaleFactor, 20f)
        if (w < minSize || h < minSize) return false

        val diag = hypot(w, h)
        val totalLen = computePathLength(pts)
        if (totalLen < diag * 1.95f) return false

        // Reject dense multi-pass scribbles masquerading as a loop
        val step = (diag * 0.05f).coerceIn(5f / scaleFactor, 18f / scaleFactor).coerceAtLeast(4f)
        val resampled = resamplePath(pts, step)
        val minSwing = max(10f / scaleFactor, diag * 0.14f)
        val revX = countAxisReversals(resampled, useX = true, minSwing = minSwing)
        val revY = countAxisReversals(resampled, useX = false, minSwing = minSwing)
        if (revX >= 4 || revY >= 4) return false

        // Check endpoint closure
        val first = pts.first()
        val last = pts.last()
        val endGap = hypot(last.x - first.x, last.y - first.y)
        if (endGap > max(85f / scaleFactor, diag * 0.42f)) return false

        // Ensure enclosed area is non-trivial (distinguishes loop from doubled-back straight line)
        val area = computePolygonArea(pts)
        val bboxArea = w * h
        if (area < bboxArea * 0.24f) return false

        // Reject rectangular strokes (Circle-to-Select should only trigger on curved loops, not rectangles)
        val corners = listOf(
            PointF(bounds.left, bounds.top),
            PointF(bounds.right, bounds.top),
            PointF(bounds.right, bounds.bottom),
            PointF(bounds.left, bounds.bottom)
        )
        val cornerTol = min(w, h) * 0.20f
        val cornersHit = corners.count { c ->
            pts.any { p -> hypot(p.x - c.x, p.y - c.y) <= cornerTol }
        }
        if (cornersHit >= 3 && area >= bboxArea * 0.80f) return false

        return true
    }

    /**
     * Finds all strokes and images enclosed (partially or centered) inside [polygon].
     */
    fun findEnclosedContent(
        polygon: List<PointF>,
        strokes: List<DrawingStroke>,
        images: List<WhiteboardImage>
    ): Pair<MutableList<DrawingStroke>, MutableList<WhiteboardImage>> {
        val selectedStrokes = mutableListOf<DrawingStroke>()
        for (stroke in strokes) {
            var isInside = false
            val b = stroke.getBounds()
            val center = PointF(b.centerX(), b.centerY())
            if (isPointInPolygon(center, polygon)) {
                isInside = true
            } else if (stroke.points.isNotEmpty()) {
                for (p in stroke.points) {
                    if (isPointInPolygon(PointF(p.x, p.y), polygon)) {
                        isInside = true
                        break
                    }
                }
            } else if (stroke.startPoint != null && stroke.endPoint != null) {
                val p1 = PointF(stroke.startPoint!!.x, stroke.startPoint!!.y)
                val p2 = PointF(stroke.endPoint!!.x, stroke.endPoint!!.y)
                if (isPointInPolygon(p1, polygon) || isPointInPolygon(p2, polygon)) {
                    isInside = true
                }
            }
            if (isInside) {
                selectedStrokes.add(stroke)
            }
        }

        val selectedImages = images.filterTo(mutableListOf()) { img ->
            isBoxEnclosed(img.x, img.y, img.getDstRect(), polygon)
        }

        return Pair(selectedStrokes, selectedImages)
    }

    fun findEnclosedTexts(
        polygon: List<PointF>,
        texts: List<WhiteboardText>
    ): MutableList<WhiteboardText> {
        return texts.filterTo(mutableListOf()) { txt ->
            isBoxEnclosed(txt.x, txt.y, txt.getDstRect(), polygon)
        }
    }

    private fun isBoxEnclosed(cx: Float, cy: Float, dst: RectF, polygon: List<PointF>): Boolean {
        return isPointInPolygon(PointF(cx, cy), polygon) ||
            isPointInPolygon(PointF(dst.left, dst.top), polygon) ||
            isPointInPolygon(PointF(dst.right, dst.top), polygon) ||
            isPointInPolygon(PointF(dst.left, dst.bottom), polygon) ||
            isPointInPolygon(PointF(dst.right, dst.bottom), polygon)
    }

    fun isPointInPolygon(pt: PointF, polygon: List<PointF>): Boolean {
        var inside = false
        var j = polygon.size - 1
        for (i in polygon.indices) {
            val pi = polygon[i]
            val pj = polygon[j]
            if ((pi.y > pt.y) != (pj.y > pt.y) &&
                (pt.x < (pj.x - pi.x) * (pt.y - pi.y) / (pj.y - pi.y + 1e-6f) + pi.x)
            ) {
                inside = !inside
            }
            j = i
        }
        return inside
    }

    private fun countStrokeCrossingClusters(
        scribblePts: List<PointF>,
        candidate: DrawingStroke,
        hitRadius: Float
    ): Int {
        var clusters = 0
        var inCluster = false
        for (pt in scribblePts) {
            val hits = if (candidate.toolType == ToolType.SHAPE) {
                candidate.intersects(pt, hitRadius)
            } else {
                isPointNearPolyline(pt, candidate.points, hitRadius)
            }
            if (hits) {
                if (!inCluster) {
                    clusters++
                    inCluster = true
                }
            } else {
                inCluster = false
            }
        }
        return clusters
    }

    private fun isPointNearPolyline(pt: PointF, pts: List<DrawingPoint>, radius: Float): Boolean {
        if (pts.isEmpty()) return false
        val rSq = radius * radius
        if (pts.size == 1) {
            val dx = pt.x - pts[0].x
            val dy = pt.y - pts[0].y
            return dx * dx + dy * dy <= rSq
        }
        for (i in 0 until pts.size - 1) {
            if (distToSegmentSq(pt, pts[i], pts[i + 1]) <= rSq) {
                return true
            }
        }
        return false
    }

    private fun distToSegmentSq(p: PointF, v: DrawingPoint, w: DrawingPoint): Float {
        val vx = w.x - v.x
        val vy = w.y - v.y
        val l2 = vx * vx + vy * vy
        if (l2 == 0f) {
            val dx = p.x - v.x
            val dy = p.y - v.y
            return dx * dx + dy * dy
        }
        val t = (((p.x - v.x) * vx + (p.y - v.y) * vy) / l2).coerceIn(0f, 1f)
        val projX = v.x + t * vx
        val projY = v.y + t * vy
        val dx = p.x - projX
        val dy = p.y - projY
        return dx * dx + dy * dy
    }

    fun computePointsBounds(pts: List<DrawingPoint>): RectF {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in pts) {
            minX = min(minX, p.x)
            minY = min(minY, p.y)
            maxX = max(maxX, p.x)
            maxY = max(maxY, p.y)
        }
        return RectF(minX, minY, maxX, maxY)
    }

    fun computePathLength(pts: List<DrawingPoint>): Float {
        var len = 0f
        for (i in 1 until pts.size) {
            len += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
        }
        return len
    }

    fun resamplePath(pts: List<DrawingPoint>, step: Float): List<PointF> {
        if (pts.isEmpty()) return emptyList()
        val out = mutableListOf(PointF(pts[0].x, pts[0].y))
        var accumulated = 0f
        var prev = PointF(pts[0].x, pts[0].y)

        for (i in 1 until pts.size) {
            var currX = pts[i].x
            var currY = pts[i].y
            var segLen = hypot(currX - prev.x, currY - prev.y)
            while (accumulated + segLen >= step && segLen > 1e-4f) {
                val t = (step - accumulated) / segLen
                val nx = prev.x + t * (currX - prev.x)
                val ny = prev.y + t * (currY - prev.y)
                val np = PointF(nx, ny)
                out.add(np)
                prev = np
                segLen = hypot(currX - prev.x, currY - prev.y)
                accumulated = 0f
            }
            accumulated += segLen
            prev = PointF(currX, currY)
        }
        val last = pts.last()
        if (hypot(last.x - out.last().x, last.y - out.last().y) > 0.5f) {
            out.add(PointF(last.x, last.y))
        }
        return out
    }

    private fun countAxisReversals(pts: List<PointF>, useX: Boolean, minSwing: Float): Int {
        if (pts.size < 3) return 0
        var dir = 0
        var extremeVal = if (useX) pts[0].x else pts[0].y
        var reversals = 0

        for (i in 1 until pts.size) {
            val v = if (useX) pts[i].x else pts[i].y
            val diff = v - extremeVal
            if (dir == 0) {
                if (abs(diff) >= minSwing) {
                    dir = if (diff > 0f) 1 else -1
                    extremeVal = v
                }
            } else if (dir > 0) {
                if (v > extremeVal) {
                    extremeVal = v
                } else if (extremeVal - v >= minSwing) {
                    reversals++
                    dir = -1
                    extremeVal = v
                }
            } else {
                if (v < extremeVal) {
                    extremeVal = v
                } else if (v - extremeVal >= minSwing) {
                    reversals++
                    dir = 1
                    extremeVal = v
                }
            }
        }
        return reversals
    }

    private fun computePolygonArea(pts: List<DrawingPoint>): Float {
        if (pts.size < 3) return 0f
        var sum = 0f
        var j = pts.size - 1
        for (i in pts.indices) {
            sum += (pts[j].x * pts[i].y - pts[i].x * pts[j].y)
            j = i
        }
        return abs(sum) * 0.5f
    }
}
