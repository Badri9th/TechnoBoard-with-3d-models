package com.techno.whiteboard.canvas

import android.graphics.PointF
import android.graphics.RectF
import com.techno.whiteboard.model.DrawingPoint
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.ShapeType
import com.techno.whiteboard.model.ToolType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class RecognizedShape(
    val shapeType: ShapeType,
    val startPoint: DrawingPoint,
    val endPoint: DrawingPoint,
    val curveSign: Float = 1f
)

data class AttachedArrowMatch(
    val targetStroke: DrawingStroke,
    val newStartPoint: DrawingPoint,
    val newEndPoint: DrawingPoint,
    val resultShapeType: ShapeType,
    val curveSign: Float = 1f
)

data class TableDividerMatch(
    val targetTable: DrawingStroke,
    val updatedTable: DrawingStroke
)

/**
 * Classifies freehand stylus strokes into clean geometric primitives when Draw & Hold triggers.
 * Supports:
 * - Lines (with near-horizontal/near-vertical axis snapping)
 * - Single-stroke Arrows (shaft + hook or V-head)
 * - Circles & Ovals
 * - Squares & Rectangles
 * - Triangles & Right Triangles
 * - Diamonds
 */
object ShapeRecognizer {

    private const val AXIS_SNAP_SIN_THRESHOLD = 0.14f // ~8 degrees

    fun recognize(rawPoints: List<DrawingPoint>, scaleFactor: Float): RecognizedShape? {
        if (rawPoints.size < 4) return null

        val bounds = StylusGestureDetector.computePointsBounds(rawPoints)
        val w = bounds.width()
        val h = bounds.height()
        val diag = hypot(w, h)
        val totalLen = StylusGestureDetector.computePathLength(rawPoints)
        val minLen = max(32f / scaleFactor, 24f)
        if (totalLen < minLen || diag < minLen) return null

        val first = rawPoints.first()
        val last = rawPoints.last()
        val endGap = hypot(last.x - first.x, last.y - first.y)

        // 1. Check Open Strokes: Straight Line or Single-Stroke Arrow
        val isClosedLoop = endGap <= max(85f / scaleFactor, diag * 0.40f) &&
            totalLen >= diag * 1.85f &&
            w >= max(24f / scaleFactor, 18f) &&
            h >= max(24f / scaleFactor, 18f) &&
            computePolygonArea(rawPoints) >= w * h * 0.20f

        if (!isClosedLoop) {
            tryRecognizeArrow(rawPoints, first, last, diag, scaleFactor)?.let { return it }
            tryRecognizeCurvedArrow(rawPoints, first, last, diag, scaleFactor)?.let { return it }
            tryRecognizeLine(rawPoints, first, last, totalLen, scaleFactor)?.let { return it }
            return null
        }

        // 2. Closed Shapes
        val resampled = resampleUniform(rawPoints, 48)
        if (resampled.size < 16) return null

        val area = computePolygonAreaPts(resampled)
        val bboxArea = max(1f, w * h)
        val rectFillRatio = area / bboxArea

        // 2a. Ellipse / Circle Check
        if (isEllipseOrCircle(resampled, bounds)) {
            val rx = w / 2f
            val ry = h / 2f
            val cx = bounds.centerX()
            val cy = bounds.centerY()
            // Snap nearly-equal aspect ratio to a true geometric Circle
            val aspectDiff = abs(rx - ry) / max(1f, max(rx, ry))
            return if (aspectDiff <= 0.22f) {
                val r = (rx + ry) / 2f
                RecognizedShape(
                    ShapeType.CIRCLE,
                    DrawingPoint(cx - r, cy - r),
                    DrawingPoint(cx + r, cy + r)
                )
            } else {
                RecognizedShape(
                    ShapeType.CIRCLE,
                    DrawingPoint(bounds.left, bounds.top),
                    DrawingPoint(bounds.right, bounds.bottom)
                )
            }
        }

        // 2b. Simplify closed polyline with RDP to distinguish Rectangle, Diamond, Triangle
        val simplified = simplifyClosedPolygon(resampled, epsilon = max(8f / scaleFactor, diag * 0.08f))

        // 2c. Rectangle / Square Check
        if (rectFillRatio >= 0.70f && simplified.size in 4..6) {
            val aspectDiff = abs(w - h) / max(1f, max(w, h))
            return if (aspectDiff <= 0.18f) {
                val cx = bounds.centerX()
                val cy = bounds.centerY()
                val half = (w + h) / 4f
                RecognizedShape(
                    ShapeType.RECTANGLE,
                    DrawingPoint(cx - half, cy - half),
                    DrawingPoint(cx + half, cy + half)
                )
            } else {
                RecognizedShape(
                    ShapeType.RECTANGLE,
                    DrawingPoint(bounds.left, bounds.top),
                    DrawingPoint(bounds.right, bounds.bottom)
                )
            }
        }

        // 2d. Diamond vs Triangle Check
        if (rectFillRatio in 0.30f..0.68f) {
            if (isDiamondFit(resampled, bounds, diag)) {
                return RecognizedShape(
                    ShapeType.DIAMOND,
                    DrawingPoint(bounds.left, bounds.top),
                    DrawingPoint(bounds.right, bounds.bottom)
                )
            }

            if (simplified.size in 3..4 || isTriangleFit(resampled, simplified, bounds, diag)) {
                // Check if drawn triangle is a Right Triangle (one corner near bbox corner + two axis-aligned legs)
                val rightTri = detectRightTriangleOrientation(simplified, bounds, diag)
                if (rightTri != null) {
                    return rightTri
                }
                return RecognizedShape(
                    ShapeType.TRIANGLE,
                    DrawingPoint(bounds.left, bounds.top),
                    DrawingPoint(bounds.right, bounds.bottom)
                )
            }
        }

        return null
    }

    /**
     * Snaps near-horizontal or near-vertical endpoints within ~8 degrees.
     */
    fun snapLineEndpoint(start: DrawingPoint, end: DrawingPoint): DrawingPoint {
        val dx = end.x - start.x
        val dy = end.y - start.y
        val len = hypot(dx, dy)
        if (len < 1f) return end
        if (abs(dy) / len <= AXIS_SNAP_SIN_THRESHOLD) {
            return DrawingPoint(end.x, start.y, end.pressure, end.timestamp)
        }
        if (abs(dx) / len <= AXIS_SNAP_SIN_THRESHOLD) {
            return DrawingPoint(start.x, end.y, end.pressure, end.timestamp)
        }
        return end
    }

    private fun tryRecognizeLine(
        pts: List<DrawingPoint>,
        first: DrawingPoint,
        last: DrawingPoint,
        totalLen: Float,
        scaleFactor: Float
    ): RecognizedShape? {
        val chord = hypot(last.x - first.x, last.y - first.y)
        if (chord < max(28f / scaleFactor, 20f)) return null
        val straightRatio = chord / totalLen
        if (straightRatio < 0.90f) return null

        val maxDev = maxPerpendicularDeviation(pts, first, last)
        if (maxDev > max(18f / scaleFactor, chord * 0.08f)) return null

        val snappedEnd = snapLineEndpoint(first, last)
        return RecognizedShape(ShapeType.LINE, first, snappedEnd)
    }

    private fun tryRecognizeArrow(
        pts: List<DrawingPoint>,
        first: DrawingPoint,
        last: DrawingPoint,
        diag: Float,
        scaleFactor: Float
    ): RecognizedShape? {
        if (pts.size < 4) return null
        // Find point farthest from startPoint along the middle/late part of stroke (arrow tip apex)
        var maxDist = 0f
        var apexIdx = -1
        for (i in 1 until pts.size - 1) {
            val d = hypot(pts[i].x - first.x, pts[i].y - first.y)
            if (d > maxDist) {
                maxDist = d
                apexIdx = i
            }
        }
        if (apexIdx < 2 || apexIdx >= pts.size - 1) return null
        val apex = pts[apexIdx]
        val shaftLen = maxDist
        if (shaftLen < max(40f / scaleFactor, 30f)) return null

        // Check shaft portion (0..apexIdx) is straight
        val shaftPts = pts.subList(0, apexIdx + 1)
        val shaftPathLen = StylusGestureDetector.computePathLength(shaftPts)
        if (shaftLen / max(1f, shaftPathLen) < 0.85f) return null
        if (maxPerpendicularDeviation(shaftPts, first, apex) > max(18f / scaleFactor, shaftLen * 0.10f)) return null

        // Check tail portion (apexIdx..end) forms a short hook or full V-chevron head near apex
        val tailPts = pts.subList(apexIdx, pts.size)
        val tailLen = StylusGestureDetector.computePathLength(tailPts)
        val minTailLen = max(14f / scaleFactor, shaftLen * 0.06f)
        if (tailLen < minTailLen || tailLen > shaftLen * 0.85f) return null

        // Every tail point must stay reasonably close to apex and not return to shaft start
        val maxTailSpread = tailPts.maxOf { hypot(it.x - apex.x, it.y - apex.y) }
        if (maxTailSpread > min(shaftLen * 0.52f, max(diag * 0.55f, 110f / scaleFactor))) return null
        val distLastToStart = hypot(last.x - first.x, last.y - first.y)
        if (distLastToStart < shaftLen * 0.45f) return null

        // Must either hook backward OR retrace back to tip after drawing wings near apex
        val sx = (apex.x - first.x) / shaftLen
        val sy = (apex.y - first.y) / shaftLen
        val tailVecX = last.x - apex.x
        val tailVecY = last.y - apex.y
        val tailDirectLen = hypot(tailVecX, tailVecY)
        if (tailDirectLen > max(12f / scaleFactor, 10f)) {
            val dot = (tailVecX / tailDirectLen) * sx + (tailVecY / tailDirectLen) * sy
            if (dot > 0.05f) return null
        }

        val snappedApex = snapLineEndpoint(first, apex)
        return RecognizedShape(ShapeType.ARROW, first, snappedApex)
    }

    private fun tryRecognizeCurvedArrow(
        pts: List<DrawingPoint>,
        first: DrawingPoint,
        last: DrawingPoint,
        diag: Float,
        scaleFactor: Float
    ): RecognizedShape? {
        if (pts.size < 6) return null
        // Pick candidate apex (point maximizing shaft bend + terminal hook, not closing back to first)
        var maxDist = 0f
        var apexIdx = -1
        for (i in 2 until pts.size - 1) {
            val d = hypot(pts[i].x - first.x, pts[i].y - first.y)
            if (d > maxDist) {
                maxDist = d
                apexIdx = i
            }
        }
        if (apexIdx < 2 || apexIdx >= pts.size - 1) return null
        val apex = pts[apexIdx]
        val chordLen = maxDist
        if (chordLen < max(45f / scaleFactor, 36f)) return null

        val shaftPts = pts.subList(0, apexIdx + 1)
        val arcLen = StylusGestureDetector.computePathLength(shaftPts)
        val chordArcRatio = chordLen / max(1f, arcLen)
        // Curved arc bends smoothly away from straight chord (between ~0.65 and ~0.95)
        if (chordArcRatio !in 0.65f..0.95f) return null

        val curveSign = detectArcCurveSign(shaftPts, first, apex, chordLen, scaleFactor) ?: return null

        val tailPts = pts.subList(apexIdx, pts.size)
        val tailLen = StylusGestureDetector.computePathLength(tailPts)
        if (tailLen < max(12f / scaleFactor, chordLen * 0.06f) || tailLen > chordLen * 0.75f) return null
        val maxTailSpread = tailPts.maxOf { hypot(it.x - apex.x, it.y - apex.y) }
        if (maxTailSpread > min(chordLen * 0.52f, max(diag * 0.55f, 110f / scaleFactor))) return null
        if (hypot(last.x - first.x, last.y - first.y) < chordLen * 0.35f) return null

        return RecognizedShape(ShapeType.CURVED_ARROW, first, apex, curveSign = curveSign)
    }

    /**
     * Checks that [arcPts] from [start] to [end] bows consistently onto one side of the chord
     * (distinguishing an arc from a zig-zag or straight line) and returns the perpendicular
     * sign matching `Models.kt`'s `ShapeType.CURVED_ARROW` control offset (`+1f` or `-1f`).
     */
    private fun detectArcCurveSign(
        arcPts: List<DrawingPoint>,
        start: DrawingPoint,
        end: DrawingPoint,
        chordLen: Float,
        scaleFactor: Float
    ): Float? {
        val dx = end.x - start.x
        val dy = end.y - start.y
        val perpX = -dy / max(1f, chordLen)
        val perpY = dx / max(1f, chordLen)

        var maxPos = 0f
        var maxNeg = 0f
        for (p in arcPts) {
            val signedOffset = (p.x - start.x) * perpX + (p.y - start.y) * perpY
            if (signedOffset > maxPos) maxPos = signedOffset
            if (-signedOffset > maxNeg) maxNeg = -signedOffset
        }
        val dom = max(maxPos, maxNeg)
        val minor = min(maxPos, maxNeg)
        if (dom < max(14f / scaleFactor, chordLen * 0.10f)) return null
        if (minor > dom * 0.35f) return null
        return if (maxPos >= maxNeg) 1f else -1f
    }

    /**
     * Detects a standalone chevron (`>`, `<`, `^`, `v`) drawn near an endpoint of an existing
     * straight line (or opposite end of an arrow) so two-stroke `----` + `>` cleanly converts
     * into a crisp vector `ARROW` (or `DOUBLE_ARROW`).
     */
    fun tryRecognizeChevronOnLine(
        chevronPts: List<DrawingPoint>,
        existingStrokes: List<DrawingStroke>,
        scaleFactor: Float
    ): AttachedArrowMatch? {
        if (chevronPts.size < 4 || existingStrokes.isEmpty()) return null

        val bounds = StylusGestureDetector.computePointsBounds(chevronPts)
        val diag = hypot(bounds.width(), bounds.height())
        val totalLen = StylusGestureDetector.computePathLength(chevronPts)
        if (diag < max(14f / scaleFactor, 12f) || diag > max(260f / scaleFactor, 220f)) return null
        if (totalLen < max(20f / scaleFactor, 18f)) return null

        val first = chevronPts.first()
        val last = chevronPts.last()
        val chordLen = hypot(last.x - first.x, last.y - first.y)
        if (chordLen < max(12f / scaleFactor, 10f)) return null

        // Chevron tip is the interior vertex with max perpendicular deviation from wing-to-wing chord
        var tipIdx = -1
        var maxDev = 0f
        for (i in 1 until chevronPts.size - 1) {
            val d = pointToSegmentDistance(chevronPts[i].x, chevronPts[i].y, first.x, first.y, last.x, last.y)
            if (d > maxDev) {
                maxDev = d
                tipIdx = i
            }
        }
        if (tipIdx <= 0 || tipIdx >= chevronPts.size - 1 || maxDev < max(8f / scaleFactor, chordLen * 0.22f)) {
            return null
        }

        val tip = chevronPts[tipIdx]
        val leg1Pts = chevronPts.subList(0, tipIdx + 1)
        val leg2Pts = chevronPts.subList(tipIdx, chevronPts.size)
        val leg1Chord = hypot(tip.x - first.x, tip.y - first.y)
        val leg2Chord = hypot(last.x - tip.x, last.y - tip.y)
        val leg1Len = StylusGestureDetector.computePathLength(leg1Pts)
        val leg2Len = StylusGestureDetector.computePathLength(leg2Pts)
        val minLeg = max(10f / scaleFactor, 8f)
        if (leg1Chord < minLeg || leg2Chord < minLeg) return null
        if (leg1Chord / max(1f, leg1Len) < 0.72f || leg2Chord / max(1f, leg2Len) < 0.72f) return null

        // Wing vectors pointing outward from chevron tip
        val w1x = (first.x - tip.x) / leg1Chord
        val w1y = (first.y - tip.y) / leg1Chord
        val w2x = (last.x - tip.x) / leg2Chord
        val w2y = (last.y - tip.y) / leg2Chord
        val cosWing = w1x * w2x + w1y * w2y
        if (cosWing > 0.90f || cosWing < -0.55f) return null

        var bestMatch: AttachedArrowMatch? = null
        var bestDist = Float.MAX_VALUE

        for (candidate in existingStrokes) {
            val extracted = extractLineOrArcEndpoints(candidate, scaleFactor) ?: continue
            val (lineStart, lineEnd, detectedCurveSign) = extracted
            val shaftLen = hypot(lineEnd.x - lineStart.x, lineEnd.y - lineStart.y)
            if (shaftLen < max(36f / scaleFactor, diag * 0.75f)) continue

            val dStart = hypot(tip.x - lineStart.x, tip.y - lineStart.y)
            val dEnd = hypot(tip.x - lineEnd.x, tip.y - lineEnd.y)
            val matchNearEnd = dEnd <= dStart
            val nearDist = min(dStart, dEnd)
            val snapDistLimit = max(max(64f / scaleFactor, diag * 0.65f), shaftLen * 0.22f)
            if (nearDist > snapDistLimit || nearDist >= bestDist) continue

            val tipAnchor = if (matchNearEnd) lineEnd else lineStart
            val tailAnchor = if (matchNearEnd) lineStart else lineEnd
            val outX = (tipAnchor.x - tailAnchor.x) / shaftLen
            val outY = (tipAnchor.y - tailAnchor.y) / shaftLen

            // Both wings must sweep backward from outward line/tangent direction
            val dot1 = w1x * outX + w1y * outY
            val dot2 = w2x * outX + w2y * outY
            if (dot1 > 0.15f || dot2 > 0.15f) continue
            if (dot1 > -0.10f && dot2 > -0.10f) continue

            val cross1 = outX * w1y - outY * w1x
            val cross2 = outX * w2y - outY * w2x
            if (cross1 * cross2 > 0.10f) continue

            val resultType = when {
                detectedCurveSign != null -> ShapeType.CURVED_ARROW
                candidate.shapeType == ShapeType.ARROW && !matchNearEnd -> ShapeType.DOUBLE_ARROW
                else -> ShapeType.ARROW
            }
            val finalCurveSign = detectedCurveSign?.let { if (matchNearEnd) it else -it } ?: 1f

            bestDist = nearDist
            bestMatch = AttachedArrowMatch(
                targetStroke = candidate,
                newStartPoint = DrawingPoint(tailAnchor.x, tailAnchor.y),
                newEndPoint = DrawingPoint(tipAnchor.x, tipAnchor.y),
                resultShapeType = resultType,
                curveSign = finalCurveSign
            )
        }

        return bestMatch
    }

    /**
     * Detects when the user draws a vertical or horizontal dividing stroke inside an existing
     * rectangle / rounded-rectangle / square / table on canvas, snapping it cleanly into columns/rows.
     */
    fun tryRecognizeTableDivider(
        linePts: List<DrawingPoint>,
        existingStrokes: List<DrawingStroke>,
        scaleFactor: Float
    ): TableDividerMatch? {
        if (linePts.size < 2 || existingStrokes.isEmpty()) return null
        val first = linePts.first()
        val last = linePts.last()
        val dx = abs(last.x - first.x)
        val dy = abs(last.y - first.y)
        val chord = hypot(dx, dy)
        val totalLen = StylusGestureDetector.computePathLength(linePts)
        if (chord < max(28f / scaleFactor, 24f) || chord / max(1f, totalLen) < 0.84f) return null
        if (maxPerpendicularDeviation(linePts, first, last) > max(20f / scaleFactor, chord * 0.10f)) return null

        val isVertical = dy >= dx * 2.2f
        val isHorizontal = dx >= dy * 2.2f
        if (!isVertical && !isHorizontal) return null

        val boxTypes = setOf(ShapeType.RECTANGLE, ShapeType.ROUNDED_RECTANGLE, ShapeType.SQUARE, ShapeType.TABLE)
        val tol = max(32f / scaleFactor, 24f)

        for (i in existingStrokes.indices.reversed()) {
            val cand = existingStrokes[i]
            if (cand.toolType != ToolType.SHAPE || cand.shapeType !in boxTypes) continue
            val sp = cand.startPoint ?: continue
            val ep = cand.endPoint ?: continue
            val left = min(sp.x, ep.x)
            val right = max(sp.x, ep.x)
            val top = min(sp.y, ep.y)
            val bottom = max(sp.y, ep.y)
            val w = right - left
            val h = bottom - top
            if (w < 60f || h < 60f) continue

            if (isVertical) {
                val midX = (first.x + last.x) / 2f
                val minY = min(first.y, last.y)
                val maxY = max(first.y, last.y)
                if (midX !in (left + w * 0.08f)..(right - w * 0.08f)) continue
                if (minY < top - tol || maxY > bottom + tol || (maxY - minY) < h * 0.55f) continue

                val frac = ((midX - left) / w).coerceIn(0.08f, 0.92f)
                if (cand.tableColSplits.any { abs(it - frac) < 0.06f }) continue

                val updated = cand.deepCopy().apply {
                    shapeType = ShapeType.TABLE
                    tableColSplits.add(frac)
                    tableColSplits.sort()
                    invalidateCache()
                }
                return TableDividerMatch(cand, updated)
            } else {
                val midY = (first.y + last.y) / 2f
                val minX = min(first.x, last.x)
                val maxX = max(first.x, last.x)
                if (midY !in (top + h * 0.08f)..(bottom - h * 0.08f)) continue
                if (minX < left - tol || maxX > right + tol || (maxX - minX) < w * 0.55f) continue

                val frac = ((midY - top) / h).coerceIn(0.08f, 0.92f)
                if (cand.tableRowSplits.any { abs(it - frac) < 0.06f }) continue

                val updated = cand.deepCopy().apply {
                    shapeType = ShapeType.TABLE
                    tableRowSplits.add(frac)
                    tableRowSplits.sort()
                    invalidateCache()
                }
                return TableDividerMatch(cand, updated)
            }
        }
        return null
    }

    private fun extractLineOrArcEndpoints(
        stroke: DrawingStroke,
        scaleFactor: Float
    ): Triple<DrawingPoint, DrawingPoint, Float?>? {
        if (stroke.toolType == ToolType.SHAPE &&
            (stroke.shapeType == ShapeType.LINE || stroke.shapeType == ShapeType.DASHED_LINE || stroke.shapeType == ShapeType.ARROW) &&
            stroke.startPoint != null && stroke.endPoint != null
        ) {
            return Triple(stroke.startPoint!!, stroke.endPoint!!, null)
        }
        if (stroke.toolType == ToolType.PEN && stroke.shapeType == ShapeType.NONE && stroke.points.size >= 2) {
            val first = stroke.points.first()
            val last = stroke.points.last()
            val chord = hypot(last.x - first.x, last.y - first.y)
            val totalLen = StylusGestureDetector.computePathLength(stroke.points)
            val maxDev = maxPerpendicularDeviation(stroke.points, first, last)
            if (chord >= 36f && chord / max(1f, totalLen) >= 0.94f && maxDev <= max(14f / scaleFactor, chord * 0.06f)) {
                return Triple(first, snapLineEndpoint(first, last), null)
            }
            if (chord >= 45f && (chord / max(1f, totalLen)) in 0.65f..0.96f) {
                val cSign = detectArcCurveSign(stroke.points, first, last, chord, scaleFactor)
                if (cSign != null) return Triple(first, last, cSign)
            }
            if (chord >= 36f && chord / max(1f, totalLen) >= 0.88f) {
                return Triple(first, snapLineEndpoint(first, last), null)
            }
        }
        return null
    }

    private fun isEllipseOrCircle(resampled: List<PointF>, bounds: RectF): Boolean {
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val rx = max(1f, bounds.width() / 2f)
        val ry = max(1f, bounds.height() / 2f)

        var sumAbsErr = 0f
        var maxErr = 0f
        for (p in resampled) {
            val rNorm = hypot((p.x - cx) / rx, (p.y - cy) / ry)
            val err = abs(rNorm - 1f)
            sumAbsErr += err
            maxErr = max(maxErr, err)
        }
        val meanErr = sumAbsErr / resampled.size
        val area = computePolygonAreaPts(resampled)
        val ellipseArea = (PI * rx * ry).toFloat()
        val ellipseRatio = area / max(1f, ellipseArea)

        return meanErr <= 0.135f && maxErr <= 0.30f && ellipseRatio in 0.80f..1.16f
    }

    private fun isDiamondFit(resampled: List<PointF>, bounds: RectF, diag: Float): Boolean {
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val diamondVerts = listOf(
            PointF(cx, bounds.top),
            PointF(bounds.right, cy),
            PointF(cx, bounds.bottom),
            PointF(bounds.left, cy)
        )
        val avgDist = averageMinEdgeDistance(resampled, diamondVerts)
        val maxDist = maxMinEdgeDistance(resampled, diamondVerts)
        return avgDist <= diag * 0.065f && maxDist <= diag * 0.15f
    }

    private fun isTriangleFit(
        resampled: List<PointF>,
        simplified: List<PointF>,
        bounds: RectF,
        diag: Float
    ): Boolean {
        val verts = if (simplified.size == 3) {
            simplified
        } else {
            listOf(
                PointF(bounds.centerX(), bounds.top),
                PointF(bounds.right, bounds.bottom),
                PointF(bounds.left, bounds.bottom)
            )
        }
        val avgDist = averageMinEdgeDistance(resampled, verts)
        return avgDist <= diag * 0.08f
    }

    private fun detectRightTriangleOrientation(
        simplified: List<PointF>,
        bounds: RectF,
        diag: Float
    ): RecognizedShape? {
        if (simplified.size !in 3..4) return null
        val tol = diag * 0.15f
        // Check if one simplified vertex sits near bottom-left, bottom-right, top-left, or top-right corner
        // AND the triangle has both a nearly-vertical edge and a nearly-horizontal edge
        var hasVert = false
        var hasHoriz = false
        for (i in simplified.indices) {
            val a = simplified[i]
            val b = simplified[(i + 1) % simplified.size]
            val dx = abs(b.x - a.x)
            val dy = abs(b.y - a.y)
            val edgeLen = hypot(dx, dy)
            if (edgeLen > diag * 0.25f) {
                if (dy / edgeLen < 0.20f) hasHoriz = true
                if (dx / edgeLen < 0.20f) hasVert = true
            }
        }
        if (!hasHoriz || !hasVert) return null

        val nearBottomLeft = simplified.any { hypot(it.x - bounds.left, it.y - bounds.bottom) < tol }
        val nearBottomRight = simplified.any { hypot(it.x - bounds.right, it.y - bounds.bottom) < tol }
        val nearTopLeft = simplified.any { hypot(it.x - bounds.left, it.y - bounds.top) < tol }
        val nearTopRight = simplified.any { hypot(it.x - bounds.right, it.y - bounds.top) < tol }

        // Models.kt RIGHT_TRIANGLE uses end.x >= start.x and end.y >= start.y to pick the 90-degree corner:
        // origX = if (end.x >= start.x) left else right
        // origY = if (end.y >= start.y) bottom else top
        return when {
            nearBottomLeft && !nearBottomRight -> RecognizedShape(
                ShapeType.RIGHT_TRIANGLE,
                DrawingPoint(bounds.left, bounds.top),
                DrawingPoint(bounds.right, bounds.bottom)
            )
            nearBottomRight && !nearBottomLeft -> RecognizedShape(
                ShapeType.RIGHT_TRIANGLE,
                DrawingPoint(bounds.right, bounds.top),
                DrawingPoint(bounds.left, bounds.bottom)
            )
            nearTopLeft && !nearTopRight -> RecognizedShape(
                ShapeType.RIGHT_TRIANGLE,
                DrawingPoint(bounds.left, bounds.bottom),
                DrawingPoint(bounds.right, bounds.top)
            )
            nearTopRight && !nearTopLeft -> RecognizedShape(
                ShapeType.RIGHT_TRIANGLE,
                DrawingPoint(bounds.right, bounds.bottom),
                DrawingPoint(bounds.left, bounds.top)
            )
            else -> null
        }
    }

    private fun maxPerpendicularDeviation(
        pts: List<DrawingPoint>,
        a: DrawingPoint,
        b: DrawingPoint
    ): Float {
        var maxDev = 0f
        for (p in pts) {
            maxDev = max(maxDev, pointToSegmentDistance(p.x, p.y, a.x, a.y, b.x, b.y))
        }
        return maxDev
    }

    private fun pointToSegmentDistance(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val l2 = dx * dx + dy * dy
        if (l2 < 1e-5f) return hypot(px - x1, py - y1)
        val t = (((px - x1) * dx + (py - y1) * dy) / l2).coerceIn(0f, 1f)
        return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
    }

    private fun averageMinEdgeDistance(pts: List<PointF>, polyVerts: List<PointF>): Float {
        var sum = 0f
        for (p in pts) {
            var minD = Float.MAX_VALUE
            for (i in polyVerts.indices) {
                val a = polyVerts[i]
                val b = polyVerts[(i + 1) % polyVerts.size]
                minD = min(minD, pointToSegmentDistance(p.x, p.y, a.x, a.y, b.x, b.y))
            }
            sum += minD
        }
        return sum / max(1, pts.size)
    }

    private fun maxMinEdgeDistance(pts: List<PointF>, polyVerts: List<PointF>): Float {
        var maxD = 0f
        for (p in pts) {
            var minD = Float.MAX_VALUE
            for (i in polyVerts.indices) {
                val a = polyVerts[i]
                val b = polyVerts[(i + 1) % polyVerts.size]
                minD = min(minD, pointToSegmentDistance(p.x, p.y, a.x, a.y, b.x, b.y))
            }
            maxD = max(maxD, minD)
        }
        return maxD
    }

    private fun resampleUniform(pts: List<DrawingPoint>, targetCount: Int): List<PointF> {
        val totalLen = StylusGestureDetector.computePathLength(pts)
        if (totalLen <= 1f) return pts.map { PointF(it.x, it.y) }
        val step = totalLen / targetCount
        return StylusGestureDetector.resamplePath(pts, step)
    }

    private fun simplifyClosedPolygon(pts: List<PointF>, epsilon: Float): List<PointF> {
        if (pts.size <= 4) return pts
        // Find pair of points maximizing spread to anchor open RDP split
        var maxD = 0f
        var splitIdx = pts.size / 2
        val start = pts.first()
        for (i in 1 until pts.size) {
            val d = hypot(pts[i].x - start.x, pts[i].y - start.y)
            if (d > maxD) {
                maxD = d
                splitIdx = i
            }
        }
        val firstHalf = rdp(pts.subList(0, splitIdx + 1), epsilon)
        val secondHalf = rdp(pts.subList(splitIdx, pts.size), epsilon)
        val combined = mutableListOf<PointF>()
        combined.addAll(firstHalf)
        if (secondHalf.size > 2) {
            combined.addAll(secondHalf.subList(1, secondHalf.size - 1))
        }
        return combined
    }

    private fun rdp(pts: List<PointF>, epsilon: Float): List<PointF> {
        if (pts.size <= 2) return pts
        var maxDist = 0f
        var index = 0
        val a = pts.first()
        val b = pts.last()
        for (i in 1 until pts.size - 1) {
            val d = pointToSegmentDistance(pts[i].x, pts[i].y, a.x, a.y, b.x, b.y)
            if (d > maxDist) {
                maxDist = d
                index = i
            }
        }
        return if (maxDist > epsilon) {
            val left = rdp(pts.subList(0, index + 1), epsilon)
            val right = rdp(pts.subList(index, pts.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(a, b)
        }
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

    private fun computePolygonAreaPts(pts: List<PointF>): Float {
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
