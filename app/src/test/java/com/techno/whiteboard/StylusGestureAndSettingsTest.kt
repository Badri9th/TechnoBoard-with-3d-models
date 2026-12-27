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
import com.techno.whiteboard.canvas.StylusGestureDetector
import com.techno.whiteboard.canvas.WhiteboardCanvasView
import com.techno.whiteboard.model.DrawingPoint
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.ToolType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import kotlin.math.cos
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StylusGestureAndSettingsTest {

    private fun makeWordStrokes(): List<DrawingStroke> {
        val letter1 = DrawingStroke(color = Color.WHITE, strokeWidth = 6f).apply {
            points.addAll(listOf(
                DrawingPoint(100f, 100f),
                DrawingPoint(100f, 160f),
                DrawingPoint(130f, 160f),
                DrawingPoint(130f, 100f)
            ))
        }
        val letter2 = DrawingStroke(color = Color.WHITE, strokeWidth = 6f).apply {
            points.addAll(listOf(
                DrawingPoint(160f, 100f),
                DrawingPoint(160f, 160f),
                DrawingPoint(200f, 130f),
                DrawingPoint(160f, 100f)
            ))
        }
        val distantStroke = DrawingStroke(color = Color.WHITE, strokeWidth = 6f).apply {
            points.addAll(listOf(
                DrawingPoint(500f, 500f),
                DrawingPoint(580f, 500f)
            ))
        }
        return listOf(letter1, letter2, distantStroke)
    }

    @Test
    fun scribbleWaveAcrossWord_erasesOnlyIntersectedStrokes() {
        val existing = makeWordStrokes()
        val scribble = DrawingStroke(color = Color.WHITE, strokeWidth = 6f)
        // Draw a wavy zig-zag right over x=90..210, y=105..155
        val pts = listOf(
            DrawingPoint(90f, 110f),
            DrawingPoint(110f, 155f),
            DrawingPoint(130f, 105f),
            DrawingPoint(150f, 155f),
            DrawingPoint(170f, 105f),
            DrawingPoint(190f, 155f),
            DrawingPoint(210f, 110f)
        )
        scribble.points.addAll(pts)

        val targets = StylusGestureDetector.detectScribbleEraseTargets(scribble, existing, 1.0f)
        assertEquals(2, targets.size)
        assertTrue(targets.contains(existing[0]))
        assertTrue(targets.contains(existing[1]))
        assertFalse(targets.contains(existing[2]))
    }

    @Test
    fun writingLetterWOnEmptySpace_doesNotTriggerScribbleErase() {
        val existing = makeWordStrokes()
        val letterW = DrawingStroke(color = Color.WHITE, strokeWidth = 6f)
        // Drawn far away from existing strokes at y=350
        letterW.points.addAll(listOf(
            DrawingPoint(100f, 350f),
            DrawingPoint(115f, 400f),
            DrawingPoint(130f, 360f),
            DrawingPoint(145f, 400f),
            DrawingPoint(160f, 350f)
        ))

        val targets = StylusGestureDetector.detectScribbleEraseTargets(letterW, existing, 1.0f)
        assertTrue(targets.isEmpty())
    }

    @Test
    fun closedLoopDetection_distinguishesCircleFromLineAndScribble() {
        val circle = DrawingStroke()
        for (i in 0..32) {
            val angle = (2.0 * PI * i) / 32.0
            circle.points.add(DrawingPoint((200 + 80 * cos(angle)).toFloat(), (200 + 80 * sin(angle)).toFloat()))
        }
        assertTrue(StylusGestureDetector.isClosedLassoLoop(circle, 1.0f))

        val line = DrawingStroke()
        line.points.addAll(listOf(
            DrawingPoint(100f, 100f),
            DrawingPoint(180f, 100f),
            DrawingPoint(260f, 100f),
            DrawingPoint(340f, 100f)
        ))
        assertFalse(StylusGestureDetector.isClosedLassoLoop(line, 1.0f))

        val scribble = DrawingStroke()
        scribble.points.addAll(listOf(
            DrawingPoint(100f, 100f),
            DrawingPoint(120f, 160f),
            DrawingPoint(140f, 100f),
            DrawingPoint(160f, 160f),
            DrawingPoint(180f, 100f),
            DrawingPoint(200f, 160f),
            DrawingPoint(105f, 105f)
        ))
        assertFalse(StylusGestureDetector.isClosedLassoLoop(scribble, 1.0f))
    }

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
    fun canvasDrawAndHoldLoopAroundStroke_triggersLassoSelectionGroup() {
        val context: Context = RuntimeEnvironment.getApplication()
        val canvas = WhiteboardCanvasView(context)
        canvas.layout(0, 0, 1200, 800)
        canvas.isCircleToSelectEnabled = true

        // Add an existing ink stroke inside (200, 200)
        val targetStroke = DrawingStroke(color = Color.WHITE, strokeWidth = 6f).apply {
            points.addAll(listOf(DrawingPoint(185f, 190f), DrawingPoint(215f, 210f)))
        }
        canvas.strokes.add(targetStroke)

        val t0 = SystemClock.uptimeMillis()
        val down = obtainStylusEvent(t0, t0, MotionEvent.ACTION_DOWN, 290f, 200f)
        canvas.onTouchEvent(down)
        down.recycle()

        for (i in 1..24) {
            val angle = (2.0 * PI * i) / 24.0
            val x = (200 + 90 * cos(angle)).toFloat()
            val y = (200 + 90 * sin(angle)).toFloat()
            val mv = obtainStylusEvent(t0, t0 + i * 10L, MotionEvent.ACTION_MOVE, x, y)
            canvas.onTouchEvent(mv)
            mv.recycle()
        }

        // Hold stationary for 450ms to trigger Smart Context Draw & Hold Lasso
        shadowOf(Looper.getMainLooper()).idleFor(450, TimeUnit.MILLISECONDS)

        val up = obtainStylusEvent(t0, t0 + 700L, MotionEvent.ACTION_UP, 290f, 200f)
        canvas.onTouchEvent(up)
        up.recycle()

        assertNotNull("Expected Circle-to-Select to form activeSelectionGroup", canvas.activeSelectionGroup)
        assertEquals(1, canvas.activeSelectionGroup!!.strokes.size)
        // Loop stroke itself must NOT be added as ink
        assertEquals(1, canvas.strokes.size)
    }

    @Test
    fun canvasDrawAndHoldRectangleAroundStroke_doesNotSelectAsLasso() {
        val context: Context = RuntimeEnvironment.getApplication()
        val canvas = WhiteboardCanvasView(context)
        canvas.layout(0, 0, 1200, 800)
        canvas.isCircleToSelectEnabled = true

        val targetStroke = DrawingStroke(color = Color.WHITE, strokeWidth = 6f).apply {
            points.addAll(listOf(DrawingPoint(185f, 190f), DrawingPoint(215f, 210f)))
        }
        canvas.strokes.add(targetStroke)

        val rectCorners = listOf(
            100f to 100f,
            320f to 100f,
            320f to 300f,
            100f to 300f,
            100f to 100f
        )
        val t0 = SystemClock.uptimeMillis()
        val down = obtainStylusEvent(t0, t0, MotionEvent.ACTION_DOWN, 100f, 100f)
        canvas.onTouchEvent(down)
        down.recycle()

        var step = 1
        for (edge in 0 until rectCorners.size - 1) {
            val (x1, y1) = rectCorners[edge]
            val (x2, y2) = rectCorners[edge + 1]
            for (s in 1..6) {
                val frac = s / 6f
                val mv = obtainStylusEvent(
                    t0,
                    t0 + step * 10L,
                    MotionEvent.ACTION_MOVE,
                    x1 + (x2 - x1) * frac,
                    y1 + (y2 - y1) * frac
                )
                canvas.onTouchEvent(mv)
                mv.recycle()
                step++
            }
        }

        shadowOf(Looper.getMainLooper()).idleFor(450, TimeUnit.MILLISECONDS)

        val up = obtainStylusEvent(t0, t0 + 700L, MotionEvent.ACTION_UP, 100f, 100f)
        canvas.onTouchEvent(up)
        up.recycle()

        assertEquals(null, canvas.activeSelectionGroup)
        assertEquals(2, canvas.strokes.size)
    }

    @Test
    fun canvasScribbleToErase_removesStrokesAndSupportsUndo() {
        val context: Context = RuntimeEnvironment.getApplication()
        val canvas = WhiteboardCanvasView(context)
        canvas.layout(0, 0, 1200, 800)
        canvas.isScribbleToEraseEnabled = true

        val s1 = DrawingStroke(color = Color.WHITE, strokeWidth = 6f).apply {
            points.addAll(listOf(DrawingPoint(150f, 100f), DrawingPoint(150f, 170f)))
        }
        val s2 = DrawingStroke(color = Color.WHITE, strokeWidth = 6f).apply {
            points.addAll(listOf(DrawingPoint(190f, 100f), DrawingPoint(190f, 170f)))
        }
        canvas.strokes.addAll(listOf(s1, s2))

        val t0 = SystemClock.uptimeMillis()
        val scribblePts = listOf(
            130f to 110f,
            150f to 160f,
            170f to 110f,
            190f to 160f,
            210f to 110f,
            225f to 160f
        )
        val down = obtainStylusEvent(t0, t0, MotionEvent.ACTION_DOWN, scribblePts[0].first, scribblePts[0].second)
        canvas.onTouchEvent(down)
        down.recycle()

        scribblePts.drop(1).forEachIndexed { idx, (px, py) ->
            val mv = obtainStylusEvent(t0, t0 + (idx + 1) * 15L, MotionEvent.ACTION_MOVE, px, py)
            canvas.onTouchEvent(mv)
            mv.recycle()
        }

        val last = scribblePts.last()
        val up = obtainStylusEvent(t0, t0 + 120L, MotionEvent.ACTION_UP, last.first, last.second)
        canvas.onTouchEvent(up)
        up.recycle()

        assertTrue("Expected scribbled word strokes to be erased", canvas.strokes.isEmpty())

        canvas.undo()
        assertEquals("Expected Undo to restore both erased strokes", 2, canvas.strokes.size)
    }

    @Test
    fun canvasTwoFingerTap_undoesLastActionWithoutLeavingDot() {
        val context: Context = RuntimeEnvironment.getApplication()
        val canvas = WhiteboardCanvasView(context)
        canvas.layout(0, 0, 1200, 800)
        canvas.isTwoFingerTapUndoEnabled = true

        // Draw 1 normal stroke first
        val t0 = SystemClock.uptimeMillis()
        val p0Down = MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 100f, 100f, 0)
        canvas.onTouchEvent(p0Down)
        p0Down.recycle()
        val p0Move = MotionEvent.obtain(t0, t0 + 20L, MotionEvent.ACTION_MOVE, 200f, 100f, 0)
        canvas.onTouchEvent(p0Move)
        p0Move.recycle()
        val p0Up = MotionEvent.obtain(t0, t0 + 40L, MotionEvent.ACTION_UP, 200f, 100f, 0)
        canvas.onTouchEvent(p0Up)
        p0Up.recycle()

        assertEquals(1, canvas.strokes.size)

        // Now simulate quick 2-finger tap
        val t1 = t0 + 500L
        val prop0 = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_FINGER }
        val prop1 = MotionEvent.PointerProperties().apply { id = 1; toolType = MotionEvent.TOOL_TYPE_FINGER }
        val c0 = MotionEvent.PointerCoords().apply { x = 400f; y = 400f; size = 0.05f }
        val c1 = MotionEvent.PointerCoords().apply { x = 520f; y = 400f; size = 0.05f }

        val eDown1 = MotionEvent.obtain(t1, t1, MotionEvent.ACTION_DOWN, 1, arrayOf(prop0), arrayOf(c0), 0, 0, 1f, 1f, 0, 0, 0, 0)
        canvas.onTouchEvent(eDown1)
        eDown1.recycle()

        val eDown2 = MotionEvent.obtain(t1, t1 + 30L, MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, arrayOf(prop0, prop1), arrayOf(c0, c1), 0, 0, 1f, 1f, 0, 0, 0, 0)
        canvas.onTouchEvent(eDown2)
        eDown2.recycle()

        val eUp2 = MotionEvent.obtain(t1, t1 + 100L, MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, arrayOf(prop0, prop1), arrayOf(c0, c1), 0, 0, 1f, 1f, 0, 0, 0, 0)
        canvas.onTouchEvent(eUp2)
        eUp2.recycle()

        val eUp1 = MotionEvent.obtain(t1, t1 + 120L, MotionEvent.ACTION_UP, 1, arrayOf(prop0), arrayOf(c0), 0, 0, 1f, 1f, 0, 0, 0, 0)
        canvas.onTouchEvent(eUp1)
        eUp1.recycle()

        assertEquals("Expected two-finger tap to undo stroke without leaving stray dot", 0, canvas.strokes.size)
    }

    @Test
    fun settingsDialogLayout_containsStylusAndRecognitionCategoriesAndSwitches() {
        val baseContext = RuntimeEnvironment.getApplication()
        val themedContext = ContextThemeWrapper(baseContext, R.style.Theme_TechnoWhiteboard)
        val root = LayoutInflater.from(themedContext).inflate(R.layout.dialog_settings, null)

        assertNotNull(root.findViewById<View>(R.id.llCatAppearance))
        assertNotNull(root.findViewById<View>(R.id.llCatTools))
        assertNotNull(root.findViewById<View>(R.id.llCatStylus))
        assertNotNull(root.findViewById<View>(R.id.llCatWorkspace))
        assertNotNull(root.findViewById<View>(R.id.panelStylus))
        assertNotNull(root.findViewById<View>(R.id.panelRecognition))
        assertNotNull(root.findViewById<View>(R.id.btnDarkBgDropdown))
        assertNotNull(root.findViewById<View>(R.id.btnLightBgDropdown))

        assertTrue(root.findViewById<SwitchCompat>(R.id.swCircleToSelect).isChecked)
        assertTrue(root.findViewById<SwitchCompat>(R.id.swScribbleToErase).isChecked)
        assertTrue(root.findViewById<SwitchCompat>(R.id.swTwoFingerUndo).isChecked)
        assertTrue(root.findViewById<SwitchCompat>(R.id.swSmoothInk).isChecked)
        assertFalse(root.findViewById<SwitchCompat>(R.id.swShapeRecognition).isChecked)
        assertNotNull(root.findViewById<View>(R.id.rowRecognizedShapes))
        assertTrue(root.findViewById<SwitchCompat>(R.id.swHandwritingToText).isChecked)
        assertFalse(root.findViewById<SwitchCompat>(R.id.swAutoConvertText).isChecked)
    }

    @Test
    fun cursiveHandwritingAndCrossbarOverAdjacentLetters_doesNotFalseTriggerScribbleErase() {
        val existing = makeWordStrokes()
        // Short curved crossbar/flourish crossing once across letters without full zig-zag oscillation
        val crossbar = DrawingStroke(color = Color.WHITE, strokeWidth = 6f).apply {
            points.addAll(listOf(
                DrawingPoint(95f, 125f),
                DrawingPoint(115f, 122f),
                DrawingPoint(135f, 127f),
                DrawingPoint(165f, 123f)
            ))
        }
        val targets = StylusGestureDetector.detectScribbleEraseTargets(crossbar, existing, 1.0f)
        assertTrue("Single crossbar/cursive overlap must not delete letters", targets.isEmpty())
    }
}
