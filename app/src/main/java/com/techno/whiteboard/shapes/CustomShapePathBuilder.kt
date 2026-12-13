package com.techno.whiteboard.shapes

import android.graphics.Path
import android.graphics.RectF
import com.techno.whiteboard.model.DrawingPoint
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Builds [Path] geometry for custom catalog shapes identified by `customShapeId`.
 * Ensures shapes drawn on the canvas match the exact geometry shown in the shape picker.
 */
object CustomShapePathBuilder {

    fun buildCustomShapePath(
        path: Path,
        sp: DrawingPoint,
        ep: DrawingPoint,
        customId: String
    ): Boolean {
        path.reset()
        val left = min(sp.x, ep.x)
        val top = min(sp.y, ep.y)
        val right = max(sp.x, ep.x)
        val bottom = max(sp.y, ep.y)
        val w = max(1f, right - left)
        val h = max(1f, bottom - top)
        val cx = (left + right) / 2f
        val cy = (top + bottom) / 2f

        when (customId) {
            // --- 2D Basic & Curved ---
            "ROUNDED_SQUARE" -> {
                val s = min(w, h)
                val sx = cx - s / 2f
                val sy = cy - s / 2f
                path.addRoundRect(RectF(sx, sy, sx + s, sy + s), s * 0.18f, s * 0.18f, Path.Direction.CW)
            }
            "OVAL" -> {
                path.addOval(RectF(left, top, right, bottom), Path.Direction.CW)
            }
            "CIRCLE" -> {
                val r = min(w, h) / 2f
                path.addCircle(cx, cy, r, Path.Direction.CW)
            }
            "CAPSULE", "FLOW_TERMINATOR" -> {
                val r = min(w, h) / 2f
                path.addRoundRect(RectF(left, top, right, bottom), r, r, Path.Direction.CW)
            }
            "SEMICIRCLE" -> {
                val rect = RectF(left, top, right, top + h * 1.8f)
                path.arcTo(rect, 180f, 180f, true)
                path.close()
            }
            "QUARTER_CIRCLE" -> {
                val r = min(w, h)
                val ox = left + (w - r) / 2f
                val oy = top + (h - r) / 2f
                path.moveTo(ox, oy + r)
                path.lineTo(ox, oy)
                path.arcTo(RectF(ox - r, oy, ox + r, oy + 2f * r), 270f, 90f, false)
                path.close()
            }
            "CRESCENT" -> {
                val r = min(w, h) / 2f
                path.moveTo(cx + r * 0.25f, cy - r * 0.9f)
                path.cubicTo(
                    cx - r * 0.95f, cy - r * 0.75f,
                    cx - r * 0.95f, cy + r * 0.75f,
                    cx + r * 0.25f, cy + r * 0.9f
                )
                path.cubicTo(
                    cx - r * 0.35f, cy + r * 0.5f,
                    cx - r * 0.35f, cy - r * 0.5f,
                    cx + r * 0.25f, cy - r * 0.9f
                )
                path.close()
            }

            // --- Triangles & Polygons ---
            "ISOSCELES_TRIANGLE" -> {
                val inset = w * 0.14f
                path.moveTo(cx, top)
                path.lineTo(right - inset, bottom)
                path.lineTo(left + inset, bottom)
                path.close()
            }
            "OBTUSE_TRIANGLE" -> {
                path.moveTo(left + w * 0.15f, top + h * 0.18f)
                path.lineTo(right, bottom)
                path.lineTo(left, bottom)
                path.close()
            }
            "KITE" -> {
                path.moveTo(cx, top)
                path.lineTo(right - w * 0.12f, top + h * 0.34f)
                path.lineTo(cx, bottom)
                path.lineTo(left + w * 0.12f, top + h * 0.34f)
                path.close()
            }
            "HEPTAGON" -> addRegularPolygon(path, cx, cy, min(w, h) / 2f, 7)
            "OCTAGON" -> addRegularPolygon(path, cx, cy, min(w, h) / 2f, 8)
            "NONAGON" -> addRegularPolygon(path, cx, cy, min(w, h) / 2f, 9)
            "DECAGON" -> addRegularPolygon(path, cx, cy, min(w, h) / 2f, 10)

            // --- Stars ---
            "STAR" -> addStar(path, cx, cy, min(w, h) / 2f, 5, 0.42f)
            "STAR_4" -> addStar(path, cx, cy, min(w, h) / 2f, 4, 0.36f)
            "STAR_6" -> addStar(path, cx, cy, min(w, h) / 2f, 6, 0.5f)
            "STAR_8" -> addStar(path, cx, cy, min(w, h) / 2f, 8, 0.45f)
            "STARBURST" -> addStar(path, cx, cy, min(w, h) / 2f, 12, 0.56f)

            // --- Organic / Badges / Symbols ---
            "LEAF" -> {
                path.moveTo(left + w * 0.15f, bottom - h * 0.15f)
                path.cubicTo(
                    left + w * 0.12f, top + h * 0.18f,
                    left + w * 0.65f, top + h * 0.08f,
                    right - w * 0.1f, top + h * 0.1f
                )
                path.cubicTo(
                    right - w * 0.08f, bottom - h * 0.28f,
                    left + w * 0.45f, bottom - h * 0.08f,
                    left + w * 0.15f, bottom - h * 0.15f
                )
                path.close()
                // Central vein
                path.moveTo(left + w * 0.16f, bottom - h * 0.16f)
                path.quadTo(cx, cy, right - w * 0.18f, top + h * 0.18f)
            }
            "DROPLET" -> {
                path.moveTo(cx, top)
                path.cubicTo(
                    right - w * 0.08f, top + h * 0.48f,
                    right - w * 0.05f, bottom,
                    cx, bottom
                )
                path.cubicTo(
                    left + w * 0.05f, bottom,
                    left + w * 0.08f, top + h * 0.48f,
                    cx, top
                )
                path.close()
            }
            "CLOUD" -> {
                path.moveTo(left + w * 0.22f, bottom - h * 0.14f)
                path.cubicTo(
                    left, bottom - h * 0.14f,
                    left, top + h * 0.38f,
                    left + w * 0.24f, top + h * 0.36f
                )
                path.cubicTo(
                    left + w * 0.26f, top + h * 0.06f,
                    right - w * 0.26f, top + h * 0.06f,
                    right - w * 0.22f, top + h * 0.34f
                )
                path.cubicTo(
                    right, top + h * 0.34f,
                    right, bottom - h * 0.14f,
                    right - w * 0.20f, bottom - h * 0.14f
                )
                path.close()
            }
            "SHIELD" -> {
                path.moveTo(cx, top)
                path.lineTo(right - w * 0.08f, top + h * 0.18f)
                path.cubicTo(
                    right - w * 0.08f, top + h * 0.62f,
                    cx + w * 0.2f, bottom - h * 0.08f,
                    cx, bottom
                )
                path.cubicTo(
                    cx - w * 0.2f, bottom - h * 0.08f,
                    left + w * 0.08f, top + h * 0.62f,
                    left + w * 0.08f, top + h * 0.18f
                )
                path.close()
            }
            "RIBBON" -> {
                path.moveTo(left, top + h * 0.22f)
                path.lineTo(right, top + h * 0.22f)
                path.lineTo(right - w * 0.12f, cy)
                path.lineTo(right, bottom - h * 0.22f)
                path.lineTo(left, bottom - h * 0.22f)
                path.lineTo(left + w * 0.12f, cy)
                path.close()
            }
            "CROWN" -> {
                path.moveTo(left + w * 0.08f, bottom - h * 0.15f)
                path.lineTo(left + w * 0.05f, top + h * 0.25f)
                path.lineTo(left + w * 0.32f, cy + h * 0.05f)
                path.lineTo(cx, top + h * 0.14f)
                path.lineTo(right - w * 0.32f, cy + h * 0.05f)
                path.lineTo(right - w * 0.05f, top + h * 0.25f)
                path.lineTo(right - w * 0.08f, bottom - h * 0.15f)
                path.close()
            }
            "PLUS_SIGN" -> {
                val t = min(w, h) * 0.28f
                val ht = t / 2f
                path.moveTo(cx - ht, top)
                path.lineTo(cx + ht, top)
                path.lineTo(cx + ht, cy - ht)
                path.lineTo(right, cy - ht)
                path.lineTo(right, cy + ht)
                path.lineTo(cx + ht, cy + ht)
                path.lineTo(cx + ht, bottom)
                path.lineTo(cx - ht, bottom)
                path.lineTo(cx - ht, cy + ht)
                path.lineTo(left, cy + ht)
                path.lineTo(left, cy - ht)
                path.lineTo(cx - ht, cy - ht)
                path.close()
            }
            "CROSS_MARK" -> {
                path.moveTo(left + w * 0.15f, top + h * 0.15f)
                path.lineTo(right - w * 0.15f, bottom - h * 0.15f)
                path.moveTo(right - w * 0.15f, top + h * 0.15f)
                path.lineTo(left + w * 0.15f, bottom - h * 0.15f)
            }
            "CHECKMARK" -> {
                path.moveTo(left + w * 0.12f, cy + h * 0.05f)
                path.lineTo(left + w * 0.40f, bottom - h * 0.16f)
                path.lineTo(right - w * 0.10f, top + h * 0.18f)
            }
            "SPEECH_BUBBLE_RECT" -> {
                val bodyBottom = bottom - h * 0.24f
                path.moveTo(left, top)
                path.lineTo(right, top)
                path.lineTo(right, bodyBottom)
                path.lineTo(left + w * 0.42f, bodyBottom)
                path.lineTo(left + w * 0.20f, bottom)
                path.lineTo(left + w * 0.24f, bodyBottom)
                path.lineTo(left, bodyBottom)
                path.close()
            }
            "SPEECH_BUBBLE_ROUND" -> {
                val bodyBottom = bottom - h * 0.22f
                path.addRoundRect(RectF(left, top, right, bodyBottom), w * 0.14f, h * 0.14f, Path.Direction.CW)
                path.moveTo(left + w * 0.28f, bodyBottom)
                path.lineTo(left + w * 0.18f, bottom)
                path.lineTo(left + w * 0.44f, bodyBottom)
            }
            "THOUGHT_BUBBLE" -> {
                val r = min(w, h) * 0.34f
                path.addOval(RectF(left + w * 0.08f, top, right - w * 0.06f, bottom - h * 0.26f), Path.Direction.CW)
                path.addCircle(left + w * 0.26f, bottom - h * 0.16f, r * 0.22f, Path.Direction.CW)
                path.addCircle(left + w * 0.14f, bottom - h * 0.05f, r * 0.12f, Path.Direction.CW)
            }
            "LIGHTNING_BOLT" -> {
                path.moveTo(cx + w * 0.10f, top)
                path.lineTo(left + w * 0.16f, cy + h * 0.04f)
                path.lineTo(cx + w * 0.02f, cy + h * 0.04f)
                path.lineTo(cx - w * 0.12f, bottom)
                path.lineTo(right - w * 0.16f, cy - h * 0.04f)
                path.lineTo(cx - w * 0.02f, cy - h * 0.04f)
                path.close()
            }
            "WARNING_TRIANGLE" -> {
                path.moveTo(cx, top)
                path.lineTo(right, bottom)
                path.lineTo(left, bottom)
                path.close()
                path.moveTo(cx, top + h * 0.34f)
                path.lineTo(cx, bottom - h * 0.28f)
                path.addCircle(cx, bottom - h * 0.14f, max(2f, min(w, h) * 0.03f), Path.Direction.CW)
            }
            "INFO_CIRCLE" -> {
                val r = min(w, h) / 2f
                path.addCircle(cx, cy, r, Path.Direction.CW)
                path.addCircle(cx, cy - r * 0.42f, max(2f, r * 0.07f), Path.Direction.CW)
                path.moveTo(cx, cy - r * 0.12f)
                path.lineTo(cx, cy + r * 0.52f)
            }
            "LOCK_ICON" -> {
                val bodyTop = top + h * 0.42f
                path.addRoundRect(RectF(left + w * 0.14f, bodyTop, right - w * 0.14f, bottom), w * 0.08f, w * 0.08f, Path.Direction.CW)
                path.moveTo(left + w * 0.28f, bodyTop)
                path.lineTo(left + w * 0.28f, top + h * 0.26f)
                path.arcTo(RectF(left + w * 0.28f, top, right - w * 0.28f, top + h * 0.52f), 180f, 180f, false)
                path.lineTo(right - w * 0.28f, bodyTop)
            }

            // --- Flowchart ---
            "FLOW_PROCESS" -> {
                path.addRect(RectF(left, top, right, bottom), Path.Direction.CW)
            }
            "FLOW_DECISION" -> {
                path.moveTo(cx, top)
                path.lineTo(right, cy)
                path.lineTo(cx, bottom)
                path.lineTo(left, cy)
                path.close()
            }
            "FLOW_DOCUMENT" -> {
                path.moveTo(left, top)
                path.lineTo(right, top)
                path.lineTo(right, bottom - h * 0.16f)
                path.cubicTo(
                    left + w * 0.66f, bottom - h * 0.34f,
                    left + w * 0.34f, bottom + h * 0.06f,
                    left, bottom - h * 0.12f
                )
                path.close()
            }
            "FLOW_DELAY" -> {
                path.moveTo(left, top)
                path.lineTo(cx + w * 0.1f, top)
                path.arcTo(RectF(left + w * 0.2f, top, right, bottom), 270f, 180f, false)
                path.lineTo(left, bottom)
                path.close()
            }
            "FLOW_OFF_PAGE" -> {
                path.moveTo(left, top)
                path.lineTo(right, top)
                path.lineTo(right, bottom - h * 0.32f)
                path.lineTo(cx, bottom)
                path.lineTo(left, bottom - h * 0.32f)
                path.close()
            }
            "FLOW_SUBROUTINE" -> {
                path.addRect(RectF(left, top, right, bottom), Path.Direction.CW)
                path.moveTo(left + w * 0.14f, top)
                path.lineTo(left + w * 0.14f, bottom)
                path.moveTo(right - w * 0.14f, top)
                path.lineTo(right - w * 0.14f, bottom)
            }

            // --- Lines & Connectors ---
            "LINE" -> {
                path.moveTo(sp.x, sp.y)
                path.lineTo(ep.x, ep.y)
            }
            "DOTTED_LINE" -> {
                val dx = ep.x - sp.x
                val dy = ep.y - sp.y
                val len = hypot(dx, dy)
                val segs = max(4, (len / 24f).toInt())
                for (i in 0 until segs step 2) {
                    val t0 = i.toFloat() / segs
                    val t1 = min(1f, (i + 1f) / segs)
                    path.moveTo(sp.x + dx * t0, sp.y + dy * t0)
                    path.lineTo(sp.x + dx * t1, sp.y + dy * t1)
                }
            }
            "RAY" -> {
                val angle = atan2(ep.y - sp.y, ep.x - sp.x)
                val headLen = max(14f, min(36f, hypot(ep.x - sp.x, ep.y - sp.y) * 0.18f))
                path.addCircle(sp.x, sp.y, max(4f, headLen * 0.24f), Path.Direction.CW)
                path.moveTo(sp.x, sp.y)
                path.lineTo(ep.x, ep.y)
                addArrowHead(path, ep.x, ep.y, angle, headLen)
            }
            "ARROW" -> {
                val angle = atan2(ep.y - sp.y, ep.x - sp.x)
                val headLen = max(14f, min(40f, hypot(ep.x - sp.x, ep.y - sp.y) * 0.22f))
                path.moveTo(sp.x, sp.y)
                path.lineTo(ep.x, ep.y)
                addArrowHead(path, ep.x, ep.y, angle, headLen)
            }
            "DOUBLE_ARROW" -> {
                val angle = atan2(ep.y - sp.y, ep.x - sp.x)
                val headLen = max(14f, min(36f, hypot(ep.x - sp.x, ep.y - sp.y) * 0.20f))
                path.moveTo(sp.x, sp.y)
                path.lineTo(ep.x, ep.y)
                addArrowHead(path, ep.x, ep.y, angle, headLen)
                addArrowHead(path, sp.x, sp.y, angle + PI.toFloat(), headLen)
            }
            "CURVED_ARROW", "CURVED_DOUBLE_ARROW" -> {
                val mx = (sp.x + ep.x) / 2f
                val my = (sp.y + ep.y) / 2f
                val dx = ep.x - sp.x
                val dy = ep.y - sp.y
                val len = max(1f, hypot(dx, dy))
                val nx = -dy / len
                val ny = dx / len
                val qx = mx + nx * len * 0.35f
                val qy = my + ny * len * 0.35f
                path.moveTo(sp.x, sp.y)
                path.quadTo(qx, qy, ep.x, ep.y)
                val headLen = max(14f, min(36f, len * 0.18f))
                addArrowHead(path, ep.x, ep.y, atan2(ep.y - qy, ep.x - qx), headLen)
                if (customId == "CURVED_DOUBLE_ARROW") {
                    addArrowHead(path, sp.x, sp.y, atan2(sp.y - qy, sp.x - qx), headLen)
                }
            }
            "RETURN_ARROW" -> {
                val r = min(w, h) * 0.24f
                path.moveTo(left + w * 0.15f, top + h * 0.32f)
                path.lineTo(right - r, top + h * 0.32f)
                path.quadTo(right, top + h * 0.32f, right, top + h * 0.32f + r)
                path.lineTo(right, bottom - h * 0.26f)
                path.quadTo(right, bottom - h * 0.26f + r, right - r, bottom - h * 0.26f + r)
                path.lineTo(left + w * 0.18f, bottom - h * 0.26f + r)
                val endY = bottom - h * 0.26f + r
                addArrowHead(path, left + w * 0.18f, endY, PI.toFloat(), max(12f, min(w, h) * 0.14f))
            }
            "ZIGZAG_LINE" -> {
                val dx = ep.x - sp.x
                val dy = ep.y - sp.y
                val len = max(1f, hypot(dx, dy))
                val nx = -dy / len
                val ny = dx / len
                val amp = max(12f, len * 0.08f)
                val steps = 6
                path.moveTo(sp.x, sp.y)
                for (i in 1 until steps) {
                    val t = i.toFloat() / steps
                    val sign = if (i % 2 == 1) 1f else -1f
                    path.lineTo(sp.x + dx * t + nx * amp * sign, sp.y + dy * t + ny * amp * sign)
                }
                path.lineTo(ep.x, ep.y)
            }
            "WAVE_LINE" -> {
                val dx = ep.x - sp.x
                val dy = ep.y - sp.y
                val len = max(1f, hypot(dx, dy))
                val nx = -dy / len
                val ny = dx / len
                val amp = max(12f, len * 0.09f)
                val waves = 3
                path.moveTo(sp.x, sp.y)
                for (i in 0 until waves) {
                    val t0 = i.toFloat() / waves
                    val tMid = (i + 0.5f) / waves
                    val t1 = (i + 1f) / waves
                    val sign = if (i % 2 == 0) 1f else -1f
                    path.quadTo(
                        sp.x + dx * tMid + nx * amp * sign,
                        sp.y + dy * tMid + ny * amp * sign,
                        sp.x + dx * t1,
                        sp.y + dy * t1
                    )
                }
            }
            "ELBOW_CONNECTOR" -> {
                path.moveTo(sp.x, sp.y)
                path.lineTo(cx, sp.y)
                path.lineTo(cx, ep.y)
                path.lineTo(ep.x, ep.y)
            }
            "STEP_ARROW" -> {
                path.moveTo(sp.x, sp.y)
                path.lineTo(cx, sp.y)
                path.lineTo(cx, ep.y)
                path.lineTo(ep.x, ep.y)
                val dir = if (ep.x >= cx) 0f else PI.toFloat()
                addArrowHead(path, ep.x, ep.y, dir, max(12f, min(w, h) * 0.16f))
            }
            "BLOCK_ARROW_RIGHT" -> {
                val sy1 = top + h * 0.28f
                val sy2 = bottom - h * 0.28f
                val headX = left + w * 0.58f
                path.moveTo(left, sy1)
                path.lineTo(headX, sy1)
                path.lineTo(headX, top)
                path.lineTo(right, cy)
                path.lineTo(headX, bottom)
                path.lineTo(headX, sy2)
                path.lineTo(left, sy2)
                path.close()
            }
            "BLOCK_ARROW_LEFT" -> {
                val sy1 = top + h * 0.28f
                val sy2 = bottom - h * 0.28f
                val headX = left + w * 0.42f
                path.moveTo(right, sy1)
                path.lineTo(headX, sy1)
                path.lineTo(headX, top)
                path.lineTo(left, cy)
                path.lineTo(headX, bottom)
                path.lineTo(headX, sy2)
                path.lineTo(right, sy2)
                path.close()
            }
            "BLOCK_ARROW_UP" -> {
                val sx1 = left + w * 0.28f
                val sx2 = right - w * 0.28f
                val headY = top + h * 0.42f
                path.moveTo(sx1, bottom)
                path.lineTo(sx1, headY)
                path.lineTo(left, headY)
                path.lineTo(cx, top)
                path.lineTo(right, headY)
                path.lineTo(sx2, headY)
                path.lineTo(sx2, bottom)
                path.close()
            }
            "BLOCK_ARROW_DOWN" -> {
                val sx1 = left + w * 0.28f
                val sx2 = right - w * 0.28f
                val headY = top + h * 0.58f
                path.moveTo(sx1, top)
                path.lineTo(sx1, headY)
                path.lineTo(left, headY)
                path.lineTo(cx, bottom)
                path.lineTo(right, headY)
                path.lineTo(sx2, headY)
                path.lineTo(sx2, top)
                path.close()
            }
            "CHEVRON_RIGHT" -> {
                val indent = w * 0.28f
                path.moveTo(left, top)
                path.lineTo(right - indent, top)
                path.lineTo(right, cy)
                path.lineTo(right - indent, bottom)
                path.lineTo(left, bottom)
                path.lineTo(left + indent, cy)
                path.close()
            }
            "CURLY_BRACE_LEFT" -> {
                path.moveTo(right - w * 0.2f, top)
                path.cubicTo(cx, top, cx, cy - h * 0.08f, left + w * 0.12f, cy)
                path.cubicTo(cx, cy + h * 0.08f, cx, bottom, right - w * 0.2f, bottom)
            }
            "CURLY_BRACE_RIGHT" -> {
                path.moveTo(left + w * 0.2f, top)
                path.cubicTo(cx, top, cx, cy - h * 0.08f, right - w * 0.12f, cy)
                path.cubicTo(cx, cy + h * 0.08f, cx, bottom, left + w * 0.2f, bottom)
            }
            "SQUARE_BRACKET_LEFT" -> {
                path.moveTo(right - w * 0.2f, top)
                path.lineTo(left + w * 0.2f, top)
                path.lineTo(left + w * 0.2f, bottom)
                path.lineTo(right - w * 0.2f, bottom)
            }
            "SQUARE_BRACKET_RIGHT" -> {
                path.moveTo(left + w * 0.2f, top)
                path.lineTo(right - w * 0.2f, top)
                path.lineTo(right - w * 0.2f, bottom)
                path.lineTo(left + w * 0.2f, bottom)
            }
            "PAREN_LEFT" -> {
                path.moveTo(right - w * 0.2f, top)
                path.quadTo(left, cy, right - w * 0.2f, bottom)
            }
            "PAREN_RIGHT" -> {
                path.moveTo(left + w * 0.2f, top)
                path.quadTo(right, cy, left + w * 0.2f, bottom)
            }
            "PARALLEL_LINES" -> {
                val dx = ep.x - sp.x
                val dy = ep.y - sp.y
                val len = max(1f, hypot(dx, dy))
                val off = max(10f, len * 0.08f)
                val nx = -dy / len * off
                val ny = dx / len * off
                path.moveTo(sp.x + nx, sp.y + ny)
                path.lineTo(ep.x + nx, ep.y + ny)
                path.moveTo(sp.x - nx, sp.y - ny)
                path.lineTo(ep.x - nx, ep.y - ny)
            }
            "PERPENDICULAR_LINES" -> {
                path.moveTo(left, bottom - h * 0.14f)
                path.lineTo(right, bottom - h * 0.14f)
                path.moveTo(cx, top)
                path.lineTo(cx, bottom - h * 0.14f)
                val sq = min(w, h) * 0.16f
                path.moveTo(cx, bottom - h * 0.14f - sq)
                path.lineTo(cx + sq, bottom - h * 0.14f - sq)
                path.lineTo(cx + sq, bottom - h * 0.14f)
            }
            "SPIRAL" -> {
                val maxR = min(w, h) / 2f
                val turns = 2.6f
                val totalSteps = 72
                for (i in 0..totalSteps) {
                    val t = i.toFloat() / totalSteps
                    val angle = t * turns * 2f * PI.toFloat()
                    val r = t * maxR
                    val px = cx + r * cos(angle)
                    val py = cy + r * sin(angle)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
            }

            // --- 3D Shapes ---
            "CUBE_3D", "CUBOID_3D" -> {
                val dx = w * 0.24f
                val dy = h * 0.22f
                val fLeft = left
                val fTop = top + dy
                val fRight = right - dx
                val fBottom = bottom
                path.addRect(RectF(fLeft, fTop, fRight, fBottom), Path.Direction.CW)
                path.moveTo(fLeft, fTop)
                path.lineTo(fLeft + dx, top)
                path.lineTo(right, top)
                path.lineTo(fRight, fTop)
                path.moveTo(right, top)
                path.lineTo(right, fBottom - dy)
                path.lineTo(fRight, fBottom)
            }
            "CYLINDER_3D", "FLOW_DATABASE" -> {
                val rx = w / 2f
                val ry = h * 0.16f
                path.addOval(RectF(left, top, right, top + ry * 2f), Path.Direction.CW)
                path.moveTo(left, top + ry)
                path.lineTo(left, bottom - ry)
                path.arcTo(RectF(left, bottom - ry * 2f, right, bottom), 180f, -180f, false)
                path.lineTo(right, top + ry)
            }
            "CONE_3D" -> {
                val ry = h * 0.16f
                path.moveTo(cx, top)
                path.lineTo(left, bottom - ry)
                path.arcTo(RectF(left, bottom - ry * 2f, right, bottom), 180f, -180f, false)
                path.lineTo(cx, top)
                path.addOval(RectF(left, bottom - ry * 2f, right, bottom), Path.Direction.CW)
            }
            "SPHERE_3D" -> {
                val r = min(w, h) / 2f
                path.addCircle(cx, cy, r, Path.Direction.CW)
                path.addOval(RectF(cx - r, cy - r * 0.34f, cx + r, cy + r * 0.34f), Path.Direction.CW)
                path.addOval(RectF(cx - r * 0.34f, cy - r, cx + r * 0.34f, cy + r), Path.Direction.CW)
            }
            "PYRAMID_3D" -> {
                path.moveTo(cx, top)
                path.lineTo(left, bottom - h * 0.18f)
                path.lineTo(cx + w * 0.08f, bottom)
                path.lineTo(right, bottom - h * 0.22f)
                path.close()
                path.moveTo(cx, top)
                path.lineTo(cx + w * 0.08f, bottom)
            }

            // --- Math & Graph ---
            "AXES_2D" -> {
                val head = max(10f, min(w, h) * 0.10f)
                path.moveTo(cx, bottom)
                path.lineTo(cx, top)
                addArrowHead(path, cx, top, -PI.toFloat() / 2f, head)
                path.moveTo(left, cy)
                path.lineTo(right, cy)
                addArrowHead(path, right, cy, 0f, head)
            }
            "NUMBER_LINE" -> {
                val head = max(10f, min(w, h) * 0.12f)
                path.moveTo(left, cy)
                path.lineTo(right, cy)
                addArrowHead(path, left, cy, PI.toFloat(), head)
                addArrowHead(path, right, cy, 0f, head)
                val ticks = 5
                val tickH = max(8f, h * 0.14f)
                for (i in 1 until ticks) {
                    val tx = left + w * i / ticks
                    path.moveTo(tx, cy - tickH)
                    path.lineTo(tx, cy + tickH)
                }
            }
            "VENN_2" -> {
                val r = min(w * 0.33f, h * 0.45f)
                path.addCircle(cx - r * 0.55f, cy, r, Path.Direction.CW)
                path.addCircle(cx + r * 0.55f, cy, r, Path.Direction.CW)
            }
            "VENN_3" -> {
                val r = min(w, h) * 0.28f
                path.addCircle(cx, cy - r * 0.55f, r, Path.Direction.CW)
                path.addCircle(cx - r * 0.55f, cy + r * 0.45f, r, Path.Direction.CW)
                path.addCircle(cx + r * 0.55f, cy + r * 0.45f, r, Path.Direction.CW)
            }
            "ANGLE_ARC" -> {
                val vx = left + w * 0.14f
                val vy = bottom - h * 0.16f
                path.moveTo(right, vy)
                path.lineTo(vx, vy)
                path.lineTo(right - w * 0.14f, top + h * 0.14f)
                val arcR = min(w, h) * 0.34f
                path.addArc(RectF(vx - arcR, vy - arcR, vx + arcR, vy + arcR), -42f, 42f)
            }
            "RIGHT_ANGLE_MARK" -> {
                val vx = left + w * 0.16f
                val vy = bottom - h * 0.16f
                path.moveTo(vx, top + h * 0.12f)
                path.lineTo(vx, vy)
                path.lineTo(right - w * 0.12f, vy)
                val sq = min(w, h) * 0.28f
                path.moveTo(vx, vy - sq)
                path.lineTo(vx + sq, vy - sq)
                path.lineTo(vx + sq, vy)
            }
            "INTEGRAL_SIGN" -> {
                path.moveTo(right - w * 0.22f, top + h * 0.10f)
                path.cubicTo(
                    cx - w * 0.08f, top,
                    cx + w * 0.18f, bottom,
                    left + w * 0.22f, bottom - h * 0.10f
                )
            }
            "SIGMA_SUM" -> {
                path.moveTo(right - w * 0.14f, top + h * 0.10f)
                path.lineTo(left + w * 0.16f, top + h * 0.10f)
                path.lineTo(cx + w * 0.06f, cy)
                path.lineTo(left + w * 0.16f, bottom - h * 0.10f)
                path.lineTo(right - w * 0.14f, bottom - h * 0.10f)
            }
            "INFINITY_LOOP" -> {
                val rx = w * 0.24f
                val ry = h * 0.28f
                path.moveTo(cx, cy)
                path.cubicTo(cx + rx, cy - ry * 1.4f, right, cy + ry * 1.4f, cx, cy)
                path.cubicTo(cx - rx, cy - ry * 1.4f, left, cy + ry * 1.4f, cx, cy)
                path.close()
            }

            else -> return false
        }
        return true
    }

    private fun addRegularPolygon(path: Path, cx: Float, cy: Float, r: Float, sides: Int) {
        for (i in 0 until sides) {
            val angle = (2.0 * PI * i / sides - PI / 2.0).toFloat()
            val px = cx + r * cos(angle)
            val py = cy + r * sin(angle)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun addStar(
        path: Path,
        cx: Float,
        cy: Float,
        outerR: Float,
        points: Int,
        innerRatio: Float
    ) {
        val innerR = outerR * innerRatio
        val total = points * 2
        for (i in 0 until total) {
            val r = if (i % 2 == 0) outerR else innerR
            val angle = (PI * i / points - PI / 2.0).toFloat()
            val px = cx + r * cos(angle)
            val py = cy + r * sin(angle)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun addArrowHead(path: Path, tipX: Float, tipY: Float, angle: Float, headLen: Float) {
        val spread = 0.52f
        val x1 = tipX - headLen * cos(angle - spread)
        val y1 = tipY - headLen * sin(angle - spread)
        val x2 = tipX - headLen * cos(angle + spread)
        val y2 = tipY - headLen * sin(angle + spread)
        path.moveTo(x1, y1)
        path.lineTo(tipX, tipY)
        path.lineTo(x2, y2)
    }
}
