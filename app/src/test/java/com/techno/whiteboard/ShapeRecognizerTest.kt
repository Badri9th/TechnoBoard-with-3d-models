package com.techno.whiteboard

import android.content.Context
import android.graphics.Color
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import com.techno.whiteboard.canvas.ShapeRecognizer
import com.techno.whiteboard.canvas.WhiteboardCanvasView
import com.techno.whiteboard.model.DrawingPoint
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.ShapeType
import com.techno.whiteboard.model.ToolType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShapeRecognizerTest {

    private fun obtainStylusEvent(downTime: Long, eventTime: Long, action: Int, x: Float, y: Float): MotionEvent {
        val props = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_STYLUS
        })
        val coords = arrayOf(MotionEvent.PointerCoords().apply {
            this.x = x
            this.y = y
            size = 0.02f
            touchMajor = 4f
        })
        return MotionEvent.obtain(downTime, eventTime, action, 1, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
    }

    @Test
    fun recognizesNearHorizontalLine_andSnapsExactY() {
        val pts = (0..10).map { i ->
            DrawingPoint(100f + i * 25f, 200f + (if (i % 2 == 0) 3f else -2f))
        }
        val res = ShapeRecognizer.recognize(pts, 1.0f)
        assertNotNull(res)
        assertEquals(ShapeType.LINE, res!!.shapeType)
        assertEquals(res.startPoint.y, res.endPoint.y, 0.01f)
    }

    @Test
    fun recognizesSingleStrokeArrow() {
        val pts = mutableListOf<DrawingPoint>()
        // Shaft from (100, 200) -> (320, 200)
        for (i in 0..10) {
            pts.add(DrawingPoint(100f + i * 22f, 200f))
        }
        // Hook back from (320, 200) -> (280, 170)
        pts.add(DrawingPoint(300f, 185f))
        pts.add(DrawingPoint(280f, 170f))

        val res = ShapeRecognizer.recognize(pts, 1.0f)
        assertNotNull(res)
        assertEquals(ShapeType.ARROW, res!!.shapeType)
        assertEquals(100f, res.startPoint.x, 1f)
        assertEquals(320f, res.endPoint.x, 1f)
    }

    @Test
    fun recognizesCircle_andEqualizesAspectRatio() {
        val pts = (0..36).map { i ->
            val a = 2.0 * PI * i / 36.0
            DrawingPoint((300 + 82 * cos(a)).toFloat(), (250 + 78 * sin(a)).toFloat())
        }
        val res = ShapeRecognizer.recognize(pts, 1.0f)
        assertNotNull(res)
        assertEquals(ShapeType.CIRCLE, res!!.shapeType)
        val w = abs(res.endPoint.x - res.startPoint.x)
        val h = abs(res.endPoint.y - res.startPoint.y)
        assertEquals(w, h, 1.0f)
    }

    @Test
    fun recognizesRectangle() {
        val pts = mutableListOf<DrawingPoint>()
        for (i in 0..8) pts.add(DrawingPoint(100f + i * 30f, 100f)) // top
        for (i in 1..6) pts.add(DrawingPoint(340f, 100f + i * 25f)) // right
        for (i in 1..8) pts.add(DrawingPoint(340f - i * 30f, 250f)) // bottom
        for (i in 1..6) pts.add(DrawingPoint(100f, 250f - i * 25f)) // left

        val res = ShapeRecognizer.recognize(pts, 1.0f)
        assertNotNull(res)
        assertEquals(ShapeType.RECTANGLE, res!!.shapeType)
    }

    @Test
    fun recognizesTriangle() {
        val pts = mutableListOf<DrawingPoint>()
        // Apex (200, 100) -> (300, 280) -> (100, 280) -> (200, 100)
        for (i in 0..8) pts.add(DrawingPoint(200f + i * 12.5f, 100f + i * 22.5f))
        for (i in 1..8) pts.add(DrawingPoint(300f - i * 25f, 280f))
        for (i in 1..8) pts.add(DrawingPoint(100f + i * 12.5f, 280f - i * 22.5f))

        val res = ShapeRecognizer.recognize(pts, 1.0f)
        assertNotNull(res)
        assertEquals(ShapeType.TRIANGLE, res!!.shapeType)
    }

    @Test
    fun recognizesDiamond() {
        val pts = mutableListOf<DrawingPoint>()
        // Top (200, 100) -> Right (300, 220) -> Bottom (200, 340) -> Left (100, 220) -> Top (200, 100)
        for (i in 0..6) pts.add(DrawingPoint(200f + i * (100f / 6f), 100f + i * 20f))
        for (i in 1..6) pts.add(DrawingPoint(300f - i * (100f / 6f), 220f + i * 20f))
        for (i in 1..6) pts.add(DrawingPoint(200f - i * (100f / 6f), 340f - i * 20f))
        for (i in 1..6) pts.add(DrawingPoint(100f + i * (100f / 6f), 220f - i * 20f))

        val res = ShapeRecognizer.recognize(pts, 1.0f)
        assertNotNull(res)
        assertEquals(ShapeType.DIAMOND, res!!.shapeType)
    }

    @Test
    fun canvasDrawAndHoldOnEmptySpace_snapsCircleShape_whileAroundInk_selectsLasso() {
        val context: Context = RuntimeEnvironment.getApplication()
        val canvas = WhiteboardCanvasView(context)
        canvas.layout(0, 0, 1200, 800)
        canvas.isCircleToSelectEnabled = true
        canvas.isShapeRecognitionEnabled = true

        // Draw a circle on EMPTY space and hold 450ms -> should snap to ShapeType.CIRCLE
        val t0 = SystemClock.uptimeMillis()
        val down = obtainStylusEvent(t0, t0, MotionEvent.ACTION_DOWN, 680f, 300f)
        canvas.onTouchEvent(down)
        down.recycle()

        for (i in 1..24) {
            val a = (2.0 * PI * i) / 24.0
            val mv = obtainStylusEvent(t0, t0 + i * 10L, MotionEvent.ACTION_MOVE, (600 + 80 * cos(a)).toFloat(), (300 + 80 * sin(a)).toFloat())
            canvas.onTouchEvent(mv)
            mv.recycle()
        }

        shadowOf(Looper.getMainLooper()).idleFor(450, TimeUnit.MILLISECONDS)

        val up = obtainStylusEvent(t0, t0 + 700L, MotionEvent.ACTION_UP, 680f, 300f)
        canvas.onTouchEvent(up)
        up.recycle()

        assertEquals(1, canvas.strokes.size)
        assertEquals(ToolType.SHAPE, canvas.strokes[0].toolType)
        assertEquals(ShapeType.CIRCLE, canvas.strokes[0].shapeType)
        assertNull(canvas.activeSelectionGroup)
    }

    @Test
    fun singleStrokeArrowWithShortAndFullVHead_recognizesArrowNotLine() {
        // Long horizontal shaft (350px) + small 26px backward hook -> must recognize ARROW, not LINE
        val shortHookPts = listOf(
            DrawingPoint(100f, 300f),
            DrawingPoint(220f, 300f),
            DrawingPoint(340f, 300f),
            DrawingPoint(450f, 300f),
            DrawingPoint(430f, 282f)
        )
        val shortHookRes = ShapeRecognizer.recognize(shortHookPts, 1.0f)
        assertNotNull(shortHookRes)
        assertEquals(ShapeType.ARROW, shortHookRes!!.shapeType)

        // Single-stroke shaft + full chevron head retracing near tip
        val fullHeadPts = listOf(
            DrawingPoint(100f, 400f),
            DrawingPoint(250f, 400f),
            DrawingPoint(420f, 400f),
            DrawingPoint(390f, 372f),
            DrawingPoint(420f, 400f),
            DrawingPoint(390f, 428f)
        )
        val fullHeadRes = ShapeRecognizer.recognize(fullHeadPts, 1.0f)
        assertNotNull(fullHeadRes)
        assertEquals(ShapeType.ARROW, fullHeadRes!!.shapeType)
        assertEquals(100f, fullHeadRes.startPoint.x, 2f)
        assertEquals(420f, fullHeadRes.endPoint.x, 2f)
    }

    @Test
    fun twoStrokeLinePlusChevron_convertsToArrowAndDoubleArrowOnCanvas() {
        val context = RuntimeEnvironment.getApplication()
        val canvas = WhiteboardCanvasView(context).apply {
            layout(0, 0, 1280, 720)
            isShapeRecognitionEnabled = true
            isHandwritingToTextEnabled = false
            isPalmToEraseEnabled = false
        }

        // 1. Existing straight horizontal line from x=150..450, y=300
        val baseLine = DrawingStroke(
            color = Color.WHITE,
            strokeWidth = 8f,
            toolType = ToolType.SHAPE,
            shapeType = ShapeType.LINE,
            startPoint = DrawingPoint(150f, 300f),
            endPoint = DrawingPoint(450f, 300f)
        )
        canvas.strokes.add(baseLine)

        // 2. User draws `>` chevron at right tip (450, 300) and lifts
        val t0 = SystemClock.uptimeMillis()
        val eventsRight = listOf(
            obtainStylusEvent(t0, t0, MotionEvent.ACTION_DOWN, 422f, 272f),
            obtainStylusEvent(t0, t0 + 10, MotionEvent.ACTION_MOVE, 437f, 286f),
            obtainStylusEvent(t0, t0 + 20, MotionEvent.ACTION_MOVE, 452f, 300f),
            obtainStylusEvent(t0, t0 + 30, MotionEvent.ACTION_MOVE, 437f, 314f),
            obtainStylusEvent(t0, t0 + 40, MotionEvent.ACTION_UP, 422f, 328f)
        )
        eventsRight.forEach { canvas.onTouchEvent(it); it.recycle() }

        assertEquals("Expected line + chevron to merge into single arrow stroke", 1, canvas.strokes.size)
        assertEquals(ShapeType.ARROW, canvas.strokes[0].shapeType)
        assertEquals(150f, canvas.strokes[0].startPoint!!.x, 2f)
        assertEquals(450f, canvas.strokes[0].endPoint!!.x, 2f)

        // 3. Draw `<` chevron at left tail (150, 300) -> upgrades to DOUBLE_ARROW!
        val t1 = t0 + 200L
        val eventsLeft = listOf(
            obtainStylusEvent(t1, t1, MotionEvent.ACTION_DOWN, 178f, 272f),
            obtainStylusEvent(t1, t1 + 10, MotionEvent.ACTION_MOVE, 163f, 286f),
            obtainStylusEvent(t1, t1 + 20, MotionEvent.ACTION_MOVE, 148f, 300f),
            obtainStylusEvent(t1, t1 + 30, MotionEvent.ACTION_MOVE, 163f, 314f),
            obtainStylusEvent(t1, t1 + 40, MotionEvent.ACTION_UP, 178f, 328f)
        )
        eventsLeft.forEach { canvas.onTouchEvent(it); it.recycle() }

        assertEquals(1, canvas.strokes.size)
        assertEquals(ShapeType.DOUBLE_ARROW, canvas.strokes[0].shapeType)
    }
}
