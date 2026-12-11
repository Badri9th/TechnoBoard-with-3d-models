package com.techno.whiteboard

import android.content.Context
import android.graphics.Color
import android.os.Looper
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.SwitchCompat
import com.techno.whiteboard.canvas.ShapeRecognizer
import com.techno.whiteboard.canvas.WhiteboardCanvasView
import com.techno.whiteboard.model.DrawingPoint
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.ShapeType
import com.techno.whiteboard.model.ToolType
import com.techno.whiteboard.model.WhiteboardText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SmartFeaturesTest {

    private fun obtainStylusEvent(downTime: Long, eventTime: Long, action: Int, x: Float, y: Float): MotionEvent {
        val props = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_STYLUS
        })
        val coords = arrayOf(MotionEvent.PointerCoords().apply {
            this.x = x
            this.y = y
            pressure = 0.5f
            size = 0.02f
            touchMajor = 4f
            touchMinor = 4f
        })
        return MotionEvent.obtain(downTime, eventTime, action, 1, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
    }

    private fun obtainThreeFingerEvent(
        downTime: Long,
        eventTime: Long,
        actionMasked: Int,
        pointerIndex: Int,
        pointerCount: Int,
        coords: Array<Pair<Float, Float>>
    ): MotionEvent {
        val props = Array(pointerCount) { idx ->
            MotionEvent.PointerProperties().apply {
                id = idx
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val pointerCoords = Array(pointerCount) { idx ->
            MotionEvent.PointerCoords().apply {
                x = coords[idx].first
                y = coords[idx].second
                pressure = 0.5f
                size = 0.03f
                touchMajor = 6f
                touchMinor = 6f
            }
        }
        val action = if (pointerIndex > 0 && (actionMasked == MotionEvent.ACTION_POINTER_DOWN || actionMasked == MotionEvent.ACTION_POINTER_UP)) {
            actionMasked or (pointerIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        } else {
            actionMasked
        }
        return MotionEvent.obtain(downTime, eventTime, action, pointerCount, props, pointerCoords, 0, 0, 1f, 1f, 0, 0, 0, 0)
    }

    private fun createCanvas(): WhiteboardCanvasView {
        val ctx: Context = RuntimeEnvironment.getApplication()
        return WhiteboardCanvasView(ctx).apply {
            measure(
                View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY)
            )
            layout(0, 0, 1280, 720)
            isPalmToEraseEnabled = false
            isHandwritingToTextEnabled = false
            isShapeRecognitionEnabled = true
            isThreeFingerGesturesEnabled = true
            toolState.toolType = ToolType.PEN
        }
    }

    @Test
    fun curvedArrow_drawAndHoldBothSides_andTwoStrokeArcPlusChevron() {
        // Upward bowing arc (y decreases in middle -> negative perp dot for left->right) + hook
        val upArcPts = mutableListOf<DrawingPoint>()
        for (i in 0..16) {
            val t = i / 16f
            val px = 100f + 300f * t
            val py = 300f - 75f * sin(t * PI).toFloat()
            upArcPts.add(DrawingPoint(px, py))
        }
        upArcPts.add(DrawingPoint(378f, 272f)) // backward hook
        val upMatch = ShapeRecognizer.recognize(upArcPts, 1.0f)
        assertNotNull(upMatch)
        assertEquals(ShapeType.CURVED_ARROW, upMatch!!.shapeType)
        assertEquals(-1f, upMatch.curveSign, 0.01f)

        // Downward bowing arc (y increases in middle -> positive perp dot for left->right) + hook
        val downArcPts = mutableListOf<DrawingPoint>()
        for (i in 0..16) {
            val t = i / 16f
            val px = 100f + 300f * t
            val py = 300f + 75f * sin(t * PI).toFloat()
            downArcPts.add(DrawingPoint(px, py))
        }
        downArcPts.add(DrawingPoint(378f, 326f))
        val downMatch = ShapeRecognizer.recognize(downArcPts, 1.0f)
        assertNotNull(downMatch)
        assertEquals(ShapeType.CURVED_ARROW, downMatch!!.shapeType)
        assertEquals(1f, downMatch.curveSign, 0.01f)

        // Two-stroke curved PEN arc + `>` chevron at endpoint
        val canvas = createCanvas()
        val arcStroke = DrawingStroke(color = Color.WHITE, strokeWidth = 8f).apply {
            for (i in 0..14) {
                val t = i / 14f
                points.add(DrawingPoint(150f + 300f * t, 300f - 70f * sin(t * PI).toFloat()))
            }
        }
        canvas.strokes.add(arcStroke)

        val t0 = SystemClock.uptimeMillis()
        val chevron = listOf(
            obtainStylusEvent(t0, t0, MotionEvent.ACTION_DOWN, 420f, 265f),
            obtainStylusEvent(t0, t0 + 10, MotionEvent.ACTION_MOVE, 436f, 282f),
            obtainStylusEvent(t0, t0 + 20, MotionEvent.ACTION_MOVE, 452f, 300f),
            obtainStylusEvent(t0, t0 + 30, MotionEvent.ACTION_MOVE, 434f, 316f),
            obtainStylusEvent(t0, t0 + 40, MotionEvent.ACTION_UP, 418f, 330f)
        )
        chevron.forEach { canvas.onTouchEvent(it); it.recycle() }

        assertEquals(1, canvas.strokes.size)
        assertEquals(ShapeType.CURVED_ARROW, canvas.strokes[0].shapeType)
    }

    @Test
    fun connectorAutoSnapping_bindsArrowToNodes_andUpdatesOnMoveWithUndoRedo() {
        val canvas = createCanvas()
        val txtNode = WhiteboardText.createFitted("Box A", 200f, 300f, 44f, Color.WHITE)
        canvas.texts.add(txtNode)

        val boxNode = DrawingStroke(
            color = Color.WHITE,
            strokeWidth = 6f,
            toolType = ToolType.SHAPE,
            shapeType = ShapeType.RECTANGLE,
            startPoint = DrawingPoint(600f, 250f),
            endPoint = DrawingPoint(740f, 350f)
        )
        canvas.strokes.add(boxNode)

        // Draw an arrow starting inside txtNode and ending inside boxNode
        canvas.toolState.toolType = ToolType.SHAPE
        canvas.toolState.shapeType = ShapeType.ARROW
        val t0 = SystemClock.uptimeMillis()
        listOf(
            obtainStylusEvent(t0, t0, MotionEvent.ACTION_DOWN, 200f, 300f),
            obtainStylusEvent(t0, t0 + 15, MotionEvent.ACTION_MOVE, 420f, 300f),
            obtainStylusEvent(t0, t0 + 30, MotionEvent.ACTION_MOVE, 660f, 300f),
            obtainStylusEvent(t0, t0 + 40, MotionEvent.ACTION_UP, 660f, 300f)
        ).forEach { canvas.onTouchEvent(it); it.recycle() }

        val arrow = canvas.strokes.last()
        assertEquals(ShapeType.ARROW, arrow.shapeType)
        assertEquals(txtNode.id, arrow.startConnectedTargetId)
        assertEquals(boxNode.id, arrow.endConnectedTargetId)
        val initialArrowStartY = arrow.startPoint!!.y

        // Drag txtNode down by +140px
        canvas.toolState.toolType = ToolType.PEN
        val t1 = t0 + 200L
        listOf(
            obtainStylusEvent(t1, t1, MotionEvent.ACTION_DOWN, 200f, 300f),
            obtainStylusEvent(t1, t1 + 20, MotionEvent.ACTION_MOVE, 200f, 440f),
            obtainStylusEvent(t1, t1 + 40, MotionEvent.ACTION_UP, 200f, 440f)
        ).forEach { canvas.onTouchEvent(it); it.recycle() }

        assertEquals(440f, txtNode.y, 2f)
        assertTrue("Expected bound arrow startPoint Y to follow moved text node", arrow.startPoint!!.y > initialArrowStartY + 80f)

        // Undo text move -> arrow follows back cleanly
        canvas.undo()
        assertEquals(300f, txtNode.y, 2f)
        assertEquals(initialArrowStartY, arrow.startPoint!!.y, 2f)
    }

    @Test
    fun smartTableSnap_convertsRectangleAndAddsColsRowsWithUndo() {
        val canvas = createCanvas()
        val rect = DrawingStroke(
            color = Color.WHITE,
            strokeWidth = 6f,
            toolType = ToolType.SHAPE,
            shapeType = ShapeType.RECTANGLE,
            startPoint = DrawingPoint(200f, 180f),
            endPoint = DrawingPoint(600f, 420f)
        )
        canvas.strokes.add(rect)

        // Draw vertical divider near middle x=400 inside rect
        val t0 = SystemClock.uptimeMillis()
        listOf(
            obtainStylusEvent(t0, t0, MotionEvent.ACTION_DOWN, 400f, 185f),
            obtainStylusEvent(t0, t0 + 10, MotionEvent.ACTION_MOVE, 400f, 300f),
            obtainStylusEvent(t0, t0 + 20, MotionEvent.ACTION_MOVE, 400f, 415f),
            obtainStylusEvent(t0, t0 + 30, MotionEvent.ACTION_UP, 400f, 415f)
        ).forEach { canvas.onTouchEvent(it); it.recycle() }

        assertEquals(1, canvas.strokes.size)
        assertEquals(ShapeType.TABLE, canvas.strokes[0].shapeType)
        assertEquals(1, canvas.strokes[0].tableColSplits.size)
        assertEquals(0.5f, canvas.strokes[0].tableColSplits[0], 0.05f)

        // Draw horizontal divider near middle y=300 inside same table
        val t1 = t0 + 100L
        listOf(
            obtainStylusEvent(t1, t1, MotionEvent.ACTION_DOWN, 210f, 300f),
            obtainStylusEvent(t1, t1 + 10, MotionEvent.ACTION_MOVE, 400f, 300f),
            obtainStylusEvent(t1, t1 + 20, MotionEvent.ACTION_MOVE, 590f, 300f),
            obtainStylusEvent(t1, t1 + 30, MotionEvent.ACTION_UP, 590f, 300f)
        ).forEach { canvas.onTouchEvent(it); it.recycle() }

        assertEquals(1, canvas.strokes.size)
        assertEquals(ShapeType.TABLE, canvas.strokes[0].shapeType)
        assertEquals(1, canvas.strokes[0].tableColSplits.size)
        assertEquals(1, canvas.strokes[0].tableRowSplits.size)

        // Undo reverts row divider, leaving 2-col table
        canvas.undo()
        assertEquals(0, canvas.strokes[0].tableRowSplits.size)
        assertEquals(1, canvas.strokes[0].tableColSplits.size)
    }

    @Test
    fun threeFingerSwipes_undoRedoClear_andRespectsSettingsToggle() {
        val canvas = createCanvas()
        // Add 2 strokes directly
        val t0 = SystemClock.uptimeMillis()
        for (k in 0..1) {
            val tt = t0 + k * 50L
            canvas.onTouchEvent(obtainStylusEvent(tt, tt, MotionEvent.ACTION_DOWN, 100f + k * 60f, 100f))
            canvas.onTouchEvent(obtainStylusEvent(tt, tt + 10, MotionEvent.ACTION_MOVE, 120f + k * 60f, 120f))
            canvas.onTouchEvent(obtainStylusEvent(tt, tt + 20, MotionEvent.ACTION_UP, 140f + k * 60f, 140f))
        }
        assertEquals(2, canvas.strokes.size)

        fun dispatch3FingerSwipe(dx: Float, dy: Float) {
            val ts = SystemClock.uptimeMillis()
            val c1 = arrayOf(Pair(500f, 300f))
            val c2 = arrayOf(Pair(500f, 300f), Pair(560f, 300f))
            val c3 = arrayOf(Pair(500f, 300f), Pair(560f, 300f), Pair(620f, 300f))
            val c3Move = arrayOf(Pair(500f + dx, 300f + dy), Pair(560f + dx, 300f + dy), Pair(620f + dx, 300f + dy))

            canvas.onTouchEvent(obtainThreeFingerEvent(ts, ts, MotionEvent.ACTION_DOWN, 0, 1, c1))
            canvas.onTouchEvent(obtainThreeFingerEvent(ts, ts + 10, MotionEvent.ACTION_POINTER_DOWN, 1, 2, c2))
            canvas.onTouchEvent(obtainThreeFingerEvent(ts, ts + 20, MotionEvent.ACTION_POINTER_DOWN, 2, 3, c3))
            canvas.onTouchEvent(obtainThreeFingerEvent(ts, ts + 50, MotionEvent.ACTION_MOVE, 0, 3, c3Move))
            canvas.onTouchEvent(obtainThreeFingerEvent(ts, ts + 70, MotionEvent.ACTION_UP, 0, 1, c1))
        }

        // Swipe Left -> Undo
        dispatch3FingerSwipe(dx = -160f, dy = 0f)
        assertEquals("3-finger swipe left should undo", 1, canvas.strokes.size)

        // Swipe Right -> Redo
        dispatch3FingerSwipe(dx = 160f, dy = 0f)
        assertEquals("3-finger swipe right should redo", 2, canvas.strokes.size)

        // Swipe Down -> Clear Canvas
        dispatch3FingerSwipe(dx = 0f, dy = 180f)
        assertEquals("3-finger swipe down should clear canvas", 0, canvas.strokes.size)

        // Undo restores cleared strokes, and disabling toggle prevents swipe undo
        canvas.undo()
        assertEquals(2, canvas.strokes.size)
        canvas.isThreeFingerGesturesEnabled = false
        dispatch3FingerSwipe(dx = -160f, dy = 0f)
        assertEquals("Disabled 3-finger gesture must not undo", 2, canvas.strokes.size)

        // Verify Settings layout switch defaults to checked
        val themed = ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_TechnoWhiteboard)
        val root = LayoutInflater.from(themed).inflate(R.layout.dialog_settings, null)
        assertTrue(root.findViewById<SwitchCompat>(R.id.swThreeFingerGestures).isChecked)
        shadowOf(Looper.getMainLooper()).idleFor(10, TimeUnit.MILLISECONDS)
    }
}
