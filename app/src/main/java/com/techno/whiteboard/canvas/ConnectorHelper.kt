package com.techno.whiteboard.canvas

import android.graphics.PointF
import android.graphics.RectF
import com.techno.whiteboard.model.DrawingPoint
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.ShapeType
import com.techno.whiteboard.model.ToolType
import com.techno.whiteboard.model.WhiteboardImage
import com.techno.whiteboard.model.WhiteboardText
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Binds connector strokes (arrows / lines) onto connectable diagram nodes
 * (shapes, text boxes, images) and updates bound endpoints as nodes move or resize.
 */
object ConnectorHelper {

    private val CONNECTOR_TYPES = setOf(
        ShapeType.LINE,
        ShapeType.DASHED_LINE,
        ShapeType.ARROW,
        ShapeType.DOUBLE_ARROW,
        ShapeType.CURVED_ARROW
    )

    private val NODE_TYPES = setOf(
        ShapeType.RECTANGLE,
        ShapeType.ROUNDED_RECTANGLE,
        ShapeType.SQUARE,
        ShapeType.CIRCLE,
        ShapeType.TRIANGLE,
        ShapeType.RIGHT_TRIANGLE,
        ShapeType.DIAMOND,
        ShapeType.PARALLELOGRAM,
        ShapeType.TRAPEZOID,
        ShapeType.PENTAGON,
        ShapeType.HEXAGON,
        ShapeType.STAR,
        ShapeType.HEART,
        ShapeType.TABLE
    )

    fun isConnector(stroke: DrawingStroke): Boolean =
        stroke.toolType == ToolType.SHAPE && stroke.shapeType in CONNECTOR_TYPES

    fun isConnectableNode(stroke: DrawingStroke): Boolean =
        stroke.toolType == ToolType.SHAPE && stroke.shapeType in NODE_TYPES

    data class NodeBounds(val id: String, val rect: RectF)

    fun collectNodes(
        strokes: List<DrawingStroke>,
        texts: List<WhiteboardText>,
        images: List<WhiteboardImage>,
        excludeStrokeId: String? = null
    ): List<NodeBounds> {
        val out = mutableListOf<NodeBounds>()
        for (s in strokes) {
            if (s.id != excludeStrokeId && isConnectableNode(s) && s.startPoint != null && s.endPoint != null) {
                val p1 = s.startPoint!!
                val p2 = s.endPoint!!
                out.add(NodeBounds(s.id, RectF(min(p1.x, p2.x), min(p1.y, p2.y), max(p1.x, p2.x), max(p1.y, p2.y))))
            }
        }
        for (t in texts) {
            out.add(NodeBounds(t.id, t.getDstRect()))
        }
        for (img in images) {
            out.add(NodeBounds(img.id, img.getDstRect()))
        }
        return out
    }

    /**
     * Checks both endpoints of [connector] against canvas nodes and snaps/binds any
     * endpoint falling within [snapMargin] of a node border or interior.
     */
    fun bindConnectorEndpoints(
        connector: DrawingStroke,
        strokes: List<DrawingStroke>,
        texts: List<WhiteboardText>,
        images: List<WhiteboardImage>,
        snapMargin: Float
    ) {
        if (!isConnector(connector)) return
        val sPt = connector.startPoint ?: return
        val ePt = connector.endPoint ?: return
        val nodes = collectNodes(strokes, texts, images, excludeStrokeId = connector.id)
        if (nodes.isEmpty()) return

        val startHit = findNearestNode(PointF(sPt.x, sPt.y), nodes, snapMargin)
        val endHit = findNearestNode(PointF(ePt.x, ePt.y), nodes, snapMargin)

        if (startHit != null && startHit.id != endHit?.id) {
            connector.startConnectedTargetId = startHit.id
            val anchor = closestBorderPointTowards(startHit.rect, PointF(ePt.x, ePt.y))
            connector.startPoint = DrawingPoint(anchor.x, anchor.y, sPt.pressure, sPt.timestamp)
        }
        val updatedStart = connector.startPoint ?: sPt
        if (endHit != null && endHit.id != connector.startConnectedTargetId) {
            connector.endConnectedTargetId = endHit.id
            val anchor = closestBorderPointTowards(endHit.rect, PointF(updatedStart.x, updatedStart.y))
            connector.endPoint = DrawingPoint(anchor.x, anchor.y, ePt.pressure, ePt.timestamp)
        }
        connector.invalidateCache()
    }

    /**
     * Updates any connectors whose start or end is bound to [targetId] so they stay attached
     * to [targetRect]'s border facing the opposite endpoint.
     */
    fun updateConnectorsForTarget(
        targetId: String,
        targetRect: RectF,
        allStrokes: List<DrawingStroke>,
        excludeMovingIds: Set<String> = emptySet()
    ) {
        for (s in allStrokes) {
            if (s.id in excludeMovingIds || !isConnector(s)) continue
            val sp = s.startPoint ?: continue
            val ep = s.endPoint ?: continue
            var changed = false
            if (s.startConnectedTargetId == targetId) {
                val anchor = closestBorderPointTowards(targetRect, PointF(ep.x, ep.y))
                s.startPoint = DrawingPoint(anchor.x, anchor.y, sp.pressure, sp.timestamp)
                changed = true
            }
            val curStart = s.startPoint ?: sp
            if (s.endConnectedTargetId == targetId) {
                val anchor = closestBorderPointTowards(targetRect, PointF(curStart.x, curStart.y))
                s.endPoint = DrawingPoint(anchor.x, anchor.y, ep.pressure, ep.timestamp)
                changed = true
            }
            if (changed) s.invalidateCache()
        }
    }

    fun getRawShapeBounds(stroke: DrawingStroke): RectF? {
        val sp = stroke.startPoint ?: return null
        val ep = stroke.endPoint ?: return null
        return RectF(min(sp.x, ep.x), min(sp.y, ep.y), max(sp.x, ep.x), max(sp.y, ep.y))
    }

    /**
     * Recomputes endpoints for all bound connectors from current target bounds (used after Undo/Redo).
     */
    fun syncAllConnectors(
        allStrokes: List<DrawingStroke>,
        texts: List<WhiteboardText>,
        images: List<WhiteboardImage>
    ) {
        val nodeMap = collectNodes(allStrokes, texts, images).associateBy { it.id }
        if (nodeMap.isEmpty()) return
        for (s in allStrokes) {
            if (!isConnector(s)) continue
            val sp = s.startPoint ?: continue
            val ep = s.endPoint ?: continue
            var changed = false
            s.startConnectedTargetId?.let { id ->
                nodeMap[id]?.let { node ->
                    val anchor = closestBorderPointTowards(node.rect, PointF(ep.x, ep.y))
                    s.startPoint = DrawingPoint(anchor.x, anchor.y, sp.pressure, sp.timestamp)
                    changed = true
                }
            }
            val curStart = s.startPoint ?: sp
            s.endConnectedTargetId?.let { id ->
                nodeMap[id]?.let { node ->
                    val anchor = closestBorderPointTowards(node.rect, PointF(curStart.x, curStart.y))
                    s.endPoint = DrawingPoint(anchor.x, anchor.y, ep.pressure, ep.timestamp)
                    changed = true
                }
            }
            if (changed) s.invalidateCache()
        }
    }

    private fun findNearestNode(pt: PointF, nodes: List<NodeBounds>, margin: Float): NodeBounds? {
        var best: NodeBounds? = null
        var bestDist = Float.MAX_VALUE
        for (n in nodes) {
            val expanded = RectF(n.rect).apply { inset(-margin, -margin) }
            if (!expanded.contains(pt.x, pt.y)) continue
            val dist = distancePointToRect(pt, n.rect)
            if (dist < bestDist) {
                bestDist = dist
                best = n
            }
        }
        return best
    }

    private fun distancePointToRect(pt: PointF, r: RectF): Float {
        val dx = max(0f, max(r.left - pt.x, pt.x - r.right))
        val dy = max(0f, max(r.top - pt.y, pt.y - r.bottom))
        return hypot(dx, dy)
    }

    /**
     * Computes exact point where the ray from [rect]'s center toward [otherPt] exits [rect]'s border.
     */
    fun closestBorderPointTowards(rect: RectF, otherPt: PointF): PointF {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val dx = otherPt.x - cx
        val dy = otherPt.y - cy
        val halfW = max(1f, rect.width() / 2f)
        val halfH = max(1f, rect.height() / 2f)
        if (abs(dx) < 0.01f && abs(dy) < 0.01f) {
            return PointF(rect.right, cy)
        }
        val tx = if (abs(dx) > 0.01f) halfW / abs(dx) else Float.MAX_VALUE
        val ty = if (abs(dy) > 0.01f) halfH / abs(dy) else Float.MAX_VALUE
        val t = min(tx, ty)
        return PointF(cx + dx * t, cy + dy * t)
    }
}
