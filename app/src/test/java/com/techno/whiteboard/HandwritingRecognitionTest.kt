package com.techno.whiteboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PointF
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import com.techno.whiteboard.canvas.HandwritingRecognitionManager
import com.techno.whiteboard.canvas.StylusGestureDetector
import com.techno.whiteboard.canvas.WhiteboardCanvasView
import com.techno.whiteboard.model.DrawingPoint
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.ToolType
import com.techno.whiteboard.model.WhiteboardText
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HandwritingRecognitionTest {

    @After
    fun tearDown() {
        HandwritingRecognitionManager.testRecognizerOverride = null
    }

    private fun obtainStylusEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        x: Float,
        y: Float
    ): MotionEvent {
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

    private fun createConfiguredCanvas(): WhiteboardCanvasView {
        val context = RuntimeEnvironment.getApplication()
        return WhiteboardCanvasView(context).apply {
            measure(
                android.view.View.MeasureSpec.makeMeasureSpec(1280, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(720, android.view.View.MeasureSpec.EXACTLY)
            )
            layout(0, 0, 1280, 720)
            isPalmToEraseEnabled = false
            isScribbleToEraseEnabled = true
            isHandwritingToTextEnabled = true
            isAutoConvertTextEnabled = false
            isShapeRecognitionEnabled = false
            isCircleToSelectEnabled = false
            toolState.toolType = ToolType.PEN
        }
    }

    private fun drawStylusWordStroke(canvas: WhiteboardCanvasView, baseX: Float, baseY: Float) {
        val t0 = SystemClock.uptimeMillis()
        canvas.onTouchEvent(obtainStylusEvent(t0, t0, MotionEvent.ACTION_DOWN, baseX, baseY))
        canvas.onTouchEvent(obtainStylusEvent(t0, t0 + 16, MotionEvent.ACTION_MOVE, baseX + 10f, baseY + 45f))
        canvas.onTouchEvent(obtainStylusEvent(t0, t0 + 32, MotionEvent.ACTION_MOVE, baseX + 45f, baseY + 45f))
        canvas.onTouchEvent(obtainStylusEvent(t0, t0 + 48, MotionEvent.ACTION_UP, baseX + 55f, baseY))
    }

    @Test
    fun buildInk_enforcesMonotonicTimestampsAcrossStrokes() {
        val s1 = DrawingStroke().apply {
            points.addAll(listOf(
                DrawingPoint(10f, 20f, timestamp = 100L),
                DrawingPoint(30f, 40f, timestamp = 50L) // non-monotonic regression
            ))
        }
        val s2 = DrawingStroke().apply {
            points.addAll(listOf(
                DrawingPoint(60f, 20f, timestamp = 0L),
                DrawingPoint(90f, 40f, timestamp = 0L)
            ))
        }

        val ink = HandwritingRecognitionManager.buildInk(listOf(s1, s2))
        assertEquals(2, ink.strokes.size)

        var prevTs = -1L
        for (stroke in ink.strokes) {
            for (pt in stroke.points) {
                val ts = pt.timestamp ?: -1L
                assertTrue("Expected strictly increasing timestamp ($ts > $prevTs)", ts > prevTs)
                prevTs = ts
            }
        }
    }

    @Test
    fun whiteboardText_boundsScaleCopyAndEditRefit() {
        val txt = WhiteboardText.createFitted(
            text = "Hello",
            centerX = 300f,
            centerY = 200f,
            fontSize = 48f,
            color = Color.WHITE
        )
        assertTrue(txt.contains(300f, 200f))
        assertTrue(txt.intersects(300f + txt.width / 2f + 10f, 200f, 15f))

        val initialSize = txt.fontSize
        txt.scale(1.5f, 1.5f, 300f, 200f)
        assertTrue("Expected font size to scale up", txt.fontSize > initialSize)

        val copy = txt.deepCopy(offsetX = 40f, offsetY = 40f)
        assertEquals(txt.text, copy.text)
        assertEquals(txt.x + 40f, copy.x, 0.01f)

        val oldHeight = txt.height
        txt.text = "Line 1\nLine 2\nLine 3"
        txt.refitToText()
        assertTrue("Expected multiline refit to increase box height", txt.height > oldHeight)
    }

    @Test
    fun pauseToConvert_showsAbcPill_andTappingPillConvertsToTextWithUndoRedo() {
        HandwritingRecognitionManager.testRecognizerOverride = { _, onResult ->
            onResult("Hello")
        }

        val canvas = createConfiguredCanvas()
        drawStylusWordStroke(canvas, 200f, 220f)
        assertEquals(1, canvas.strokes.size)
        assertEquals(0, canvas.texts.size)

        // Advance past 1.5s handwriting pause threshold
        shadowOf(Looper.getMainLooper()).idleFor(1600, TimeUnit.MILLISECONDS)

        assertEquals("Hello", canvas.pendingHandwritingCandidateText)
        assertEquals(0, canvas.texts.size)

        // Render once so screen-space pill rect is positioned
        val bmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        canvas.draw(Canvas(bmp))
        val pillRect = canvas.getHandwritingPillScreenRect()
        assertFalse("Expected floating Abc pill rect to be visible", pillRect.isEmpty)

        // Tap the pill
        val tTap = SystemClock.uptimeMillis()
        canvas.onTouchEvent(obtainStylusEvent(tTap, tTap, MotionEvent.ACTION_DOWN, pillRect.centerX(), pillRect.centerY()))
        canvas.onTouchEvent(obtainStylusEvent(tTap, tTap + 16, MotionEvent.ACTION_UP, pillRect.centerX(), pillRect.centerY()))

        assertEquals(0, canvas.strokes.size)
        assertEquals(1, canvas.texts.size)
        assertEquals("Hello", canvas.texts[0].text)
        assertNull(canvas.pendingHandwritingCandidateText)

        // Undo restores original strokes
        canvas.undo()
        assertEquals(1, canvas.strokes.size)
        assertEquals(0, canvas.texts.size)

        // Redo re-applies conversion
        canvas.redo()
        assertEquals(0, canvas.strokes.size)
        assertEquals(1, canvas.texts.size)
        assertEquals("Hello", canvas.texts[0].text)
    }

    @Test
    fun autoConvertEnabled_convertsAfterPauseWithoutNeedingPillTap() {
        HandwritingRecognitionManager.testRecognizerOverride = { _, onResult ->
            onResult("World")
        }

        val canvas = createConfiguredCanvas().apply {
            isAutoConvertTextEnabled = true
        }
        drawStylusWordStroke(canvas, 260f, 240f)
        shadowOf(Looper.getMainLooper()).idleFor(1600, TimeUnit.MILLISECONDS)

        assertEquals(0, canvas.strokes.size)
        assertEquals(1, canvas.texts.size)
        assertEquals("World", canvas.texts[0].text)
        assertNull(canvas.pendingHandwritingCandidateText)
    }

    @Test
    fun lassoAndScribbleToErase_workOnWhiteboardTextItems() {
        val txt = WhiteboardText.createFitted(
            text = "Physics",
            centerX = 350f,
            centerY = 300f,
            fontSize = 52f,
            color = Color.WHITE
        )
        val polygon = listOf(
            PointF(150f, 150f),
            PointF(550f, 150f),
            PointF(550f, 450f),
            PointF(150f, 450f)
        )
        val enclosed = StylusGestureDetector.findEnclosedTexts(polygon, listOf(txt))
        assertEquals(1, enclosed.size)

        val scribble = DrawingStroke(color = Color.WHITE, strokeWidth = 8f).apply {
            for (i in 0..10) {
                val px = 260f + i * 18f
                val py = if (i % 2 == 0) 275f else 325f
                points.add(DrawingPoint(px, py))
            }
        }
        val eraseTargets = StylusGestureDetector.detectScribbleEraseTextTargets(scribble, listOf(txt), 1f)
        assertEquals(1, eraseTargets.size)
    }

    @Test
    fun doubleTapText_invokesEditCallback_andUpdateTextContentSupportsUndo() {
        val canvas = createConfiguredCanvas()
        val txt = WhiteboardText.createFitted("Old", 400f, 300f, 48f, Color.WHITE)
        canvas.texts.add(txt)

        var requestedItem: WhiteboardText? = null
        canvas.onEditTextRequested = { requestedItem = it }

        val t1 = SystemClock.uptimeMillis()
        canvas.onTouchEvent(obtainStylusEvent(t1, t1, MotionEvent.ACTION_DOWN, 400f, 300f))
        canvas.onTouchEvent(obtainStylusEvent(t1, t1 + 10, MotionEvent.ACTION_UP, 400f, 300f))

        val t2 = t1 + 80L
        canvas.onTouchEvent(obtainStylusEvent(t2, t2, MotionEvent.ACTION_DOWN, 400f, 300f))
        canvas.onTouchEvent(obtainStylusEvent(t2, t2 + 10, MotionEvent.ACTION_UP, 400f, 300f))

        assertNotNull("Expected double-tap to invoke edit callback", requestedItem)
        assertEquals(txt.id, requestedItem!!.id)

        canvas.updateTextContent(txt, "Updated")
        assertEquals("Updated", txt.text)

        canvas.undo()
        assertEquals("Old", txt.text)

        canvas.redo()
        assertEquals("Updated", txt.text)
    }

    @Test
    fun convertHandwriting_ignoresStrayPunctuationAndPreservesContrastColor() {
        val canvas = createConfiguredCanvas().apply {
            canvasBackgroundColor = Color.WHITE
        }
        val stroke = DrawingStroke(color = Color.WHITE, strokeWidth = 6f).apply {
            points.addAll(listOf(DrawingPoint(100f, 100f), DrawingPoint(130f, 140f)))
        }
        canvas.strokes.add(stroke)

        // Single dot/dash should not replace user ink
        canvas.convertHandwritingStrokesToText(listOf(stroke), ".")
        assertEquals(1, canvas.strokes.size)
        assertEquals(0, canvas.texts.size)

        // Normal word swaps cleanly and auto-adjusts color away from matching background
        canvas.convertHandwritingStrokesToText(listOf(stroke), "Hello")
        assertEquals(0, canvas.strokes.size)
        assertEquals(1, canvas.texts.size)
        assertEquals(Color.BLACK, canvas.texts[0].color)
    }

    @Test
    fun convertHandwriting_wideSingleLinePreservesSingleLineLayoutAndPosition() {
        val canvas = createConfiguredCanvas()
        val stroke = DrawingStroke(color = Color.WHITE, strokeWidth = 6f).apply {
            // Wide horizontal handwriting spanning x = 100..1500, y = 120..340
            points.addAll(
                listOf(
                    DrawingPoint(100f, 120f),
                    DrawingPoint(750f, 340f),
                    DrawingPoint(1500f, 200f)
                )
            )
        }
        canvas.strokes.add(stroke)

        canvas.convertHandwritingStrokesToText(listOf(stroke), "Come to here")
        assertEquals(1, canvas.texts.size)
        val txt = canvas.texts[0]
        assertEquals(800f, txt.x, 1f)
        assertEquals(230f, txt.y, 1f)
        val layout = WhiteboardText.buildStaticLayout(
            txt.text,
            WhiteboardText.buildTextPaint(txt.fontSize, txt.color),
            txt.width
        )
        assertEquals("Wide single-line handwriting should not wrap onto 2 lines", 1, layout.lineCount)
        assertTrue(
            "Text box height (${txt.height}) should be tight around fontSize (${txt.fontSize})",
            txt.height <= txt.fontSize * 1.25f
        )
    }
}
