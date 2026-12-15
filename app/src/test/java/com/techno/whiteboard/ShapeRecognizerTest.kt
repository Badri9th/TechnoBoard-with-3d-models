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

    private fun tracePolygon(vertices: List<Pair<Float, Float>>, stepsPerEdge: Int = 8): List<DrawingPoint> {
        val pts = mutableListOf<DrawingPoint>()
        for (i in 0 until vertices.size - 1) {
            val (x1, y1) = vertices[i]
            val (x2, y2) = vertices[i + 1]
            val startStep = if (i == 0) 0 else 1
            for (s in startStep..stepsPerEdge) {
                val t = s / stepsPerEdge.toFloat()
                pts.add(DrawingPoint(x1 + (x2 - x1) * t, y1 + (y2 - y1) * t))
            }
        }
        return pts
    }

    @Test
    fun recognizesAllSupportedShapesIndividually() {
        // 1. SQUARE
        val squarePts = tracePolygon(listOf(100f to 100f, 260f to 100f, 260f to 260f, 100f to 260f, 100f to 100f))
        assertEquals(ShapeType.SQUARE, ShapeRecognizer.recognize(squarePts, 1.0f)?.shapeType)

        // 2. RIGHT_TRIANGLE
        val rightTriPts = tracePolygon(listOf(100f to 100f, 100f to 280f, 280f to 280f, 100f to 100f))
        assertEquals(ShapeType.RIGHT_TRIANGLE, ShapeRecognizer.recognize(rightTriPts, 1.0f)?.shapeType)

        // 3. PENTAGON
        val pentVerts = (0..5).map { i ->
            val a = -PI / 2.0 + 2.0 * PI * (i % 5) / 5.0
            (250 + 110 * cos(a)).toFloat() to (250 + 110 * sin(a)).toFloat()
        }
        assertEquals(ShapeType.PENTAGON, ShapeRecognizer.recognize(tracePolygon(pentVerts), 1.0f)?.shapeType)

        // 4. HEXAGON
        val hexVerts = (0..6).map { i ->
            val a = -PI / 2.0 + 2.0 * PI * (i % 6) / 6.0
            (250 + 110 * cos(a)).toFloat() to (250 + 110 * sin(a)).toFloat()
        }
        val hexPts = tracePolygon(hexVerts)
        assertEquals(ShapeType.HEXAGON, ShapeRecognizer.recognize(hexPts, 1.0f)?.shapeType)

        // 5. STAR (5-point)
        val starVerts = (0..10).map { i ->
            val idx = i % 10
            val r = if (idx % 2 == 0) 120.0 else 48.0
            val a = -PI / 2.0 + PI * idx / 5.0
            (250 + r * cos(a)).toFloat() to (250 + r * sin(a)).toFloat()
        }
        assertEquals(ShapeType.STAR, ShapeRecognizer.recognize(tracePolygon(starVerts, stepsPerEdge = 4), 1.0f)?.shapeType)

        // 6. HEART
        val heartPts = (0..40).map { i ->
            val t = 2.0 * PI * i / 40.0
            val hx = 16.0 * sin(t) * sin(t) * sin(t)
            val hy = -(13.0 * cos(t) - 5.0 * cos(2 * t) - 2.0 * cos(3 * t) - cos(4 * t))
            DrawingPoint((250 + hx * 7.0).toFloat(), (250 + hy * 7.0).toFloat())
        }
        assertEquals(ShapeType.HEART, ShapeRecognizer.recognize(heartPts, 1.0f)?.shapeType)

        // 7. PARALLELOGRAM
        val paraPts = tracePolygon(listOf(150f to 100f, 350f to 100f, 290f to 240f, 90f to 240f, 150f to 100f))
        assertEquals(ShapeType.PARALLELOGRAM, ShapeRecognizer.recognize(paraPts, 1.0f)?.shapeType)

        // 8. TRAPEZOID
        val trapPts = tracePolygon(listOf(160f to 100f, 280f to 100f, 350f to 240f, 90f to 240f, 160f to 100f))
        assertEquals(ShapeType.TRAPEZOID, ShapeRecognizer.recognize(trapPts, 1.0f)?.shapeType)

        // 9. DOUBLE_ARROW (single-stroke)
        val dblArrowPts = mutableListOf<DrawingPoint>()
        dblArrowPts.add(DrawingPoint(130f, 180f))
        dblArrowPts.add(DrawingPoint(100f, 200f))
        for (i in 0..10) dblArrowPts.add(DrawingPoint(100f + i * 24f, 200f))
        dblArrowPts.add(DrawingPoint(310f, 180f))
        assertEquals(ShapeType.DOUBLE_ARROW, ShapeRecognizer.recognize(dblArrowPts, 1.0f)?.shapeType)

        // 10. CURVED_ARROW
        val curvedPts = mutableListOf<DrawingPoint>()
        for (i in 0..12) {
            val t = i / 12f
            val x = 100f + t * 220f
            val y = 240f - 80f * sin(PI * t).toFloat()
            curvedPts.add(DrawingPoint(x, y))
        }
        curvedPts.add(DrawingPoint(295f, 215f))
        assertEquals(ShapeType.CURVED_ARROW, ShapeRecognizer.recognize(curvedPts, 1.0f)?.shapeType)
    }

    @Test
    fun customCatalogShapesRenderDistinctPathsFromFallback() {
        val sp = DrawingPoint(100f, 100f)
        val ep = DrawingPoint(300f, 300f)

        val circleStroke = DrawingStroke(
            toolType = ToolType.SHAPE,
            shapeType = ShapeType.CIRCLE,
            customShapeId = null,
            startPoint = sp,
            endPoint = ep
        )
        val circleLen = android.graphics.PathMeasure(circleStroke.getPath(), false).length

        val customIds = listOf("LEAF", "CLOUD", "STAR_8", "ELBOW_CONNECTOR", "VENN_2", "INTEGRAL_SIGN")
        for (cid in customIds) {
            val stroke = DrawingStroke(
                toolType = ToolType.SHAPE,
                shapeType = ShapeType.CIRCLE,
                customShapeId = cid,
                startPoint = sp,
                endPoint = ep
            )
            val path = stroke.getPath()
            assertTrue("Custom shape $cid should produce non-empty path", !path.isEmpty)
            val pm = android.graphics.PathMeasure(path, false)
            assertTrue("Custom shape $cid should have positive contour length", pm.length > 10f)
            if (cid == "LEAF") {
                assertTrue(
                    "LEAF path length (${pm.length}) should differ from fallback CIRCLE ($circleLen)",
                    kotlin.math.abs(pm.length - circleLen) > 10f
                )
            }
        }
    }

    @Test
    fun recognizesComparisonTTableAndAddsExtraRowsAndColumns() {
        // 1. Horizontal bar (100,100) -> (400,100) then vertical stem (250,100) -> (250,300) => T_TABLE
        val hLine = DrawingStroke(
            toolType = ToolType.SHAPE,
            shapeType = ShapeType.LINE,
            startPoint = DrawingPoint(100f, 100f),
            endPoint = DrawingPoint(400f, 100f)
        )
        val vStem = listOf(
            DrawingPoint(250f, 102f),
            DrawingPoint(250f, 200f),
            DrawingPoint(250f, 300f)
        )
        val tMatch = ShapeRecognizer.tryRecognizeTableDivider(vStem, listOf(hLine), 1.0f)
        assertNotNull("T-chart should be recognized from horizontal + vertical lines", tMatch)
        val tTable = tMatch!!.updatedTable
        assertEquals(ShapeType.TABLE, tTable.shapeType)
        assertEquals("T_TABLE", tTable.customShapeId)
        assertEquals(1, tTable.tableColSplits.size)
        assertEquals(0.5f, tTable.tableColSplits[0], 0.05f)
        assertEquals(listOf(0f), tTable.tableRowSplits)

        // 2. Add an extra row below (at y = 380) -> extends bottom and adds row split
        val extraRow = listOf(
            DrawingPoint(110f, 380f),
            DrawingPoint(250f, 380f),
            DrawingPoint(390f, 380f)
        )
        val rowMatch = ShapeRecognizer.tryRecognizeTableDivider(extraRow, listOf(tTable), 1.0f)
        assertNotNull("Extra row drawn below T-table should extend it", rowMatch)
        val withRow = rowMatch!!.updatedTable
        assertEquals(380f, withRow.endPoint!!.y, 1f)
        assertEquals(2, withRow.tableRowSplits.size)

        // 3. Add an extra column to the right (at x = 520) -> extends right and adds col split
        val extraCol = listOf(
            DrawingPoint(520f, 105f),
            DrawingPoint(520f, 240f),
            DrawingPoint(520f, 375f)
        )
        val colMatch = ShapeRecognizer.tryRecognizeTableDivider(extraCol, listOf(withRow), 1.0f)
        assertNotNull("Extra column drawn to the right of table should extend it", colMatch)
        val withCol = colMatch!!.updatedTable
        assertEquals(520f, withCol.endPoint!!.x, 1f)
        assertEquals(3, withCol.tableColSplits.size)
    }
}
