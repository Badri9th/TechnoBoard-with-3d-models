package com.techno.whiteboard

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import com.techno.whiteboard.canvas.WhiteboardCanvasView
import com.techno.whiteboard.model.BoxHandleGeometry
import com.techno.whiteboard.model.ImageHandleType
import com.techno.whiteboard.model.ToolType
import com.techno.whiteboard.model.WhiteboardImage
import com.techno.whiteboard.search.FloatingBrowserView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SelectionAndBrowserScaleTest {

    private fun themedContext(): Context =
        ContextThemeWrapper(
            RuntimeEnvironment.getApplication(),
            androidx.appcompat.R.style.Theme_AppCompat_NoActionBar
        )

    private fun getSelectedImage(canvas: WhiteboardCanvasView): WhiteboardImage? {
        val field = WhiteboardCanvasView::class.java.getDeclaredField("selectedImage").apply {
            isAccessible = true
        }
        return field.get(canvas) as? WhiteboardImage
    }

    @Test
    fun rotatedImageActionMenuCardStaysUprightAndHitTestsInWorldCoords() {
        val bmp = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)
        for (angle in listOf(90f, 45f)) {
            val img = WhiteboardImage(
                bitmap = bmp,
                x = 100f,
                y = 200f,
                width = 200f,
                height = 100f,
                rotation = angle
            )
            val cardRect = img.getActionMenuCardRect(1.0f)
            val aabb = BoxHandleGeometry.rotatedBoundingBox(img.x, img.y, img.width, img.height, angle)
            assertEquals(aabb.right + 12f, cardRect.left, 0.5f)
            assertEquals(aabb.top, cardRect.top, 0.5f)
            assertTrue(cardRect.height() > 0f && cardRect.width() > 0f)

            val deleteHitX = cardRect.centerX()
            val deleteHitY = cardRect.top + cardRect.height() * 0.25f
            assertEquals(
                "Delete button should hit at upright world coords for angle=$angle",
                ImageHandleType.ACTION_DELETE,
                img.getHandleHit(deleteHitX, deleteHitY, 1.0f)
            )

            val copyHitY = cardRect.top + cardRect.height() * 0.75f
            assertEquals(
                "Copy button should hit at upright world coords for angle=$angle",
                ImageHandleType.ACTION_COPY,
                img.getHandleHit(deleteHitX, copyHitY, 1.0f)
            )
        }
    }

    @Test
    fun singleTapDrawsOnUnselectedImageWhileHoldSelectsIt() {
        val canvas = WhiteboardCanvasView(themedContext())
        canvas.layout(0, 0, 1200, 800)
        canvas.toolState.toolType = ToolType.PEN

        val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val img = WhiteboardImage(bitmap = bmp, x = 200f, y = 200f, width = 200f, height = 200f)
        canvas.images.add(img)
        assertNull(getSelectedImage(canvas))

        // 1. Quick tap-and-drag across the unselected image should draw a stroke, NOT select the image
        val t0 = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 250f, 250f, 0)
        canvas.dispatchTouchEvent(down)
        val move = MotionEvent.obtain(t0, t0 + 30, MotionEvent.ACTION_MOVE, 340f, 290f, 0)
        canvas.dispatchTouchEvent(move)
        val up = MotionEvent.obtain(t0, t0 + 60, MotionEvent.ACTION_UP, 340f, 290f, 0)
        canvas.dispatchTouchEvent(up)
        down.recycle()
        move.recycle()
        up.recycle()

        assertNull("Quick draw on unselected document must not select it", getSelectedImage(canvas))
        assertEquals("Quick draw must create a stroke on top of the document", 1, canvas.strokes.size)

        // 2. Stationary press-and-hold (>= 300ms) on the unselected image must select it and remove the dot stroke
        val t1 = SystemClock.uptimeMillis() + 100
        val holdDown = MotionEvent.obtain(t1, t1, MotionEvent.ACTION_DOWN, 280f, 280f, 0)
        canvas.dispatchTouchEvent(holdDown)
        ShadowLooper.idleMainLooper(350, TimeUnit.MILLISECONDS)
        val holdUp = MotionEvent.obtain(t1, t1 + 350, MotionEvent.ACTION_UP, 280f, 280f, 0)
        canvas.dispatchTouchEvent(holdUp)
        holdDown.recycle()
        holdUp.recycle()

        assertEquals("Hold should select the tapped document", img, getSelectedImage(canvas))
        assertEquals("Hold-to-select must cancel the accidental dot stroke", 1, canvas.strokes.size)
    }

    @Test
    fun floatingBrowserReadsDefaultScaleFromTechnoWhiteboardPrefs() {
        val ctx = themedContext()
        ctx.getSharedPreferences("techno_whiteboard_prefs", Context.MODE_PRIVATE)
            .edit()
            .putInt("floating_browser_default_scale", 125)
            .commit()

        val browser = FloatingBrowserView(ctx)
        val zoomLabel = browser.findViewById<TextView>(R.id.tvBrowserZoomLevel)
        assertNotNull(zoomLabel)
        assertEquals("125%", zoomLabel.text.toString())
    }

    @Test
    fun floatingTimerSelectionOverlayHasEightMinimalHandlesAndDashedBorder() {
        val root = LayoutInflater.from(themedContext())
            .inflate(R.layout.view_floating_timer, FrameLayout(themedContext()), false)
        val overlay = root.findViewById<FrameLayout>(R.id.flSelectionOverlay)
        assertNotNull(overlay)
        assertNotNull(root.findViewById<View>(R.id.vTimerSelectionBorder))
        assertNotNull(root.findViewById<View>(R.id.flResizeHandle))
        assertNotNull(root.findViewById<View>(R.id.ivResizeHandle))
        // vTimerSelectionBorder + 7 dot handles + flResizeHandle (containing ivResizeHandle) = 9 children
        assertEquals(9, overlay.childCount)
    }

    @Test
    fun holdingBehindImageBringsItToFrontOfImagesList() {
        val canvas = WhiteboardCanvasView(themedContext())
        canvas.layout(0, 0, 1200, 800)
        canvas.toolState.toolType = ToolType.PEN

        val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val backImg = WhiteboardImage(bitmap = bmp, x = 250f, y = 250f, width = 200f, height = 200f)
        val frontImg = WhiteboardImage(bitmap = bmp, x = 600f, y = 250f, width = 200f, height = 200f)
        canvas.images.add(backImg)
        canvas.images.add(frontImg)
        assertEquals(frontImg, canvas.images.last())

        val t0 = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 250f, 250f, 0)
        canvas.dispatchTouchEvent(down)
        ShadowLooper.idleMainLooper(350, TimeUnit.MILLISECONDS)
        val up = MotionEvent.obtain(t0, t0 + 350, MotionEvent.ACTION_UP, 250f, 250f, 0)
        canvas.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()

        assertEquals(backImg, getSelectedImage(canvas))
        assertEquals("Selected image must be brought to front (end of list)", backImg, canvas.images.last())
    }

    @Test
    fun floatingBrowserReadsDesktopModePrefAndTogglesDesktopUserAgent() {
        val ctx = themedContext()
        ctx.getSharedPreferences("techno_whiteboard_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("floating_browser_default_desktop_mode", true)
            .commit()

        val browser = FloatingBrowserView(ctx)
        assertTrue(browser.isDesktopModeEnabled())

        val desktopBtn = browser.findViewById<View>(R.id.btnHeaderDesktopMode)
        assertNotNull(desktopBtn)
        desktopBtn.performClick()
        assertEquals(false, browser.isDesktopModeEnabled())
    }

    @Test
    fun splitBoardContainerAssignsDistinctOutlineColorsPerZone() {
        val container = com.techno.whiteboard.ui.SplitBoardContainer(themedContext())
        val colors = (0..3).map { container.getZoneAccentColor(it) }.toSet()
        assertEquals("Each of the 4 split zones must have a distinct outline color", 4, colors.size)
    }
}
