package com.techno.whiteboard

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import com.techno.whiteboard.canvas.WhiteboardCanvasView
import com.techno.whiteboard.model.DrawingPoint
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.ImageHandleType
import com.techno.whiteboard.model.ShapeType
import com.techno.whiteboard.model.ToolType
import com.techno.whiteboard.model.WhiteboardImage
import com.techno.whiteboard.model.WhiteboardText
import com.techno.whiteboard.ui.UiScaleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ResponsiveAndCropTest {

    @Test
    fun responsiveScaleScalesProportionallyAcrossScreens() {
        val phoneScale = UiScaleHelper.computeResponsiveScale(1600, 720, 2.0f) // 800x360dp
        assertEquals(1.0f, phoneScale, 0.02f)

        val tabletScale = UiScaleHelper.computeResponsiveScale(2560, 1600, 2.0f) // 1280x800dp
        assertEquals(1280f / 780f, tabletScale, 0.03f)

        val smartboard4kScale = UiScaleHelper.computeResponsiveScale(3840, 2160, 2.0f) // 1920x1080dp
        assertEquals(2.40f, smartboard4kScale, 0.02f)

        val smartboard1080Scale = UiScaleHelper.computeResponsiveScale(1920, 1080, 1.0f) // 1920x1080dp
        assertEquals(2.40f, smartboard1080Scale, 0.02f)

        val tinyScale = UiScaleHelper.computeResponsiveScale(600, 300, 2.0f) // 300x150dp
        assertEquals(0.85f, tinyScale, 0.01f)
    }

    @Test
    fun toolbarDockResolvesTopMiddleBottomOnLeftAndRight() {
        assertEquals(Pair("left", "top"), UiScaleHelper.resolveToolbarDock(50f, 100f, 1920, 1080))
        assertEquals(Pair("left", "middle"), UiScaleHelper.resolveToolbarDock(50f, 540f, 1920, 1080))
        assertEquals(Pair("left", "bottom"), UiScaleHelper.resolveToolbarDock(50f, 950f, 1920, 1080))
        assertEquals(Pair("right", "top"), UiScaleHelper.resolveToolbarDock(1850f, 120f, 1920, 1080))
        assertEquals(Pair("right", "middle"), UiScaleHelper.resolveToolbarDock(1850f, 540f, 1920, 1080))
        assertEquals(Pair("right", "bottom"), UiScaleHelper.resolveToolbarDock(1850f, 920f, 1920, 1080))
    }

    @Test
    fun parseScalePercentageInputValidatesAndClamps() {
        assertEquals(85, UiScaleHelper.parseScalePercentageInput("85"))
        assertEquals(125, UiScaleHelper.parseScalePercentageInput(" 125% "))
        assertEquals(25, UiScaleHelper.parseScalePercentageInput("5"))
        assertEquals(200, UiScaleHelper.parseScalePercentageInput("350"))
        assertNull(UiScaleHelper.parseScalePercentageInput(""))
        assertNull(UiScaleHelper.parseScalePercentageInput("abc"))
    }

    @Test
    fun middleEdgeImageCropUpdatesSrcCropAndAnchorsOppositeEdge() {
        val bmp = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888)
        val initCrop = RectF(0f, 0f, 1f, 1f)
        // Image centered at (500, 300), width = 400 -> left edge = 300, right edge = 700
        val resRight = WhiteboardImage.computeMiddleEdgeCrop(
            handle = ImageHandleType.RIGHT_CENTER,
            currentWorldX = 600f, // crop right half from 700 -> 600 (300w)
            currentWorldY = 300f,
            initCenterX = 500f,
            initCenterY = 300f,
            initW = 400f,
            initH = 200f,
            initRot = 0f,
            initCrop = initCrop,
            anchorX = 300f, // anchored left edge
            anchorY = 300f
        )
        assertEquals(300f, resRight.width, 0.5f)
        assertEquals(200f, resRight.height, 0.5f)
        assertEquals(450f, resRight.centerX, 0.5f) // left edge stays 300
        assertEquals(0f, resRight.cropRect.left, 0.001f)
        assertEquals(0.75f, resRight.cropRect.right, 0.001f)

        val img = WhiteboardImage(bitmap = bmp, x = resRight.centerX, y = resRight.centerY, width = resRight.width, height = resRight.height, srcCropRect = resRight.cropRect)
        val pixelRect = img.getSrcPixelRect()
        assertEquals(0, pixelRect.left)
        assertEquals(300, pixelRect.right)
        assertEquals(0, pixelRect.top)
        assertEquals(200, pixelRect.bottom)

        // Cannot over-stretch beyond 1.0f on middle edge drag
        val clampedRight = WhiteboardImage.computeMiddleEdgeCrop(
            handle = ImageHandleType.RIGHT_CENTER,
            currentWorldX = 950f,
            currentWorldY = 300f,
            initCenterX = 500f,
            initCenterY = 300f,
            initW = 400f,
            initH = 200f,
            initRot = 0f,
            initCrop = initCrop,
            anchorX = 300f,
            anchorY = 300f
        )
        assertEquals(1.0f, clampedRight.cropRect.right, 0.001f)
        assertEquals(400f, clampedRight.width, 0.5f)
    }

    @Test
    fun middleEdgeResizeAndUndoWorkOnCanvasForImageTextAndShape() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        val canvas = WhiteboardCanvasView(ctx)
        canvas.layout(0, 0, 1200, 800)

        // 1. Add image centered at (400, 400), 200x200 -> selected with 8 dots
        val bmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        canvas.addImageAtCenter(bmp)
        // Position image explicitly at (400, 400), size 200x200
        val imgField = WhiteboardCanvasView::class.java.getDeclaredField("images").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val imagesList = imgField.get(canvas) as MutableList<WhiteboardImage>
        val img = imagesList.first()
        img.x = 400f
        img.y = 400f
        img.width = 200f
        img.height = 200f

        // Drag RIGHT_CENTER handle at world (500, 400) inward to (450, 400) -> crops right 25%
        val down = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 500f, 400f, 0)
        val move = MotionEvent.obtain(0L, 16L, MotionEvent.ACTION_MOVE, 450f, 400f, 0)
        val up = MotionEvent.obtain(0L, 32L, MotionEvent.ACTION_UP, 450f, 400f, 0)
        canvas.onTouchEvent(down)
        canvas.onTouchEvent(move)
        canvas.onTouchEvent(up)
        down.recycle()
        move.recycle()
        up.recycle()

        assertEquals(0.75f, img.srcCropRect.right, 0.02f)
        assertEquals(150f, img.width, 2f)
        assertEquals(200f, img.height, 0.5f)

        // Undo restores full uncropped image
        canvas.undo()
        assertEquals(1.0f, img.srcCropRect.right, 0.001f)
        assertEquals(200f, img.width, 0.5f)

        // Redo reapplies crop
        canvas.redo()
        assertEquals(0.75f, img.srcCropRect.right, 0.02f)

        // 2. Text middle-edge width resize keeps fontSize intact
        val txt = WhiteboardText(text = "Hello World", x = 600f, y = 200f, width = 200f, height = 80f, fontSize = 40f, color = Color.WHITE, isSelected = true)
        val textsField = WhiteboardCanvasView::class.java.getDeclaredField("texts").apply { isAccessible = true }
        val selTextField = WhiteboardCanvasView::class.java.getDeclaredField("selectedText").apply { isAccessible = true }
        val selImgField = WhiteboardCanvasView::class.java.getDeclaredField("selectedImage").apply { isAccessible = true }
        img.isSelected = false
        selImgField.set(canvas, null)
        @Suppress("UNCHECKED_CAST")
        (textsField.get(canvas) as MutableList<WhiteboardText>).add(txt)
        selTextField.set(canvas, txt)

        val tDown = MotionEvent.obtain(100L, 100L, MotionEvent.ACTION_DOWN, 700f, 200f, 0)
        val tMove = MotionEvent.obtain(100L, 116L, MotionEvent.ACTION_MOVE, 820f, 200f, 0)
        val tUp = MotionEvent.obtain(100L, 132L, MotionEvent.ACTION_UP, 820f, 200f, 0)
        canvas.onTouchEvent(tDown)
        canvas.onTouchEvent(tMove)
        canvas.onTouchEvent(tUp)
        tDown.recycle()
        tMove.recycle()
        tUp.recycle()

        assertEquals(320f, txt.width, 2f)
        assertEquals(40f, txt.fontSize, 0.01f)

        // 3. Tapping a shape under LASSO_SELECT selects it into an 8-dot group, and edge resize keeps strokeWidth crisp
        txt.isSelected = false
        selTextField.set(canvas, null)
        val shape = DrawingStroke(
            color = Color.WHITE,
            strokeWidth = 10f,
            toolType = ToolType.SHAPE,
            shapeType = ShapeType.RECTANGLE,
            startPoint = DrawingPoint(100f, 100f),
            endPoint = DrawingPoint(200f, 200f)
        )
        canvas.strokes.add(shape)
        canvas.toolState.toolType = ToolType.LASSO_SELECT

        val sDown = MotionEvent.obtain(200L, 200L, MotionEvent.ACTION_DOWN, 150f, 100f, 0)
        val sUp = MotionEvent.obtain(200L, 220L, MotionEvent.ACTION_UP, 150f, 100f, 0)
        canvas.onTouchEvent(sDown)
        canvas.onTouchEvent(sUp)
        sDown.recycle()
        sUp.recycle()

        assertNotNull(canvas.activeSelectionGroup)
        assertEquals(1, canvas.activeSelectionGroup!!.strokes.size)

        // Resize single-axis scale leaves strokeWidth crisp
        shape.scale(1.8f, 1.0f, 100f, 150f)
        assertEquals(10f, shape.strokeWidth, 0.01f)
    }

    @Test
    fun minimizedZoomPillHasSingleMagnifyingGlassAndClickableBrowserScaleInput() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        val inflater = LayoutInflater.from(ctx)

        val settingsRoot = inflater.inflate(R.layout.dialog_settings, null, false)
        val tvScale = settingsRoot.findViewById<TextView>(R.id.tvBrowserScaleValue)
        assertNotNull(tvScale)
        assertTrue(tvScale.isClickable)

        val zoomPill = inflater.inflate(R.layout.activity_main, null, false)
            .findViewById<LinearLayout>(R.id.llZoomUnhideOption)
        assertNotNull(zoomPill)
        assertEquals(2, zoomPill.childCount)
        assertTrue(zoomPill.getChildAt(0) is ImageButton)
        assertEquals(R.id.btnZoomExpand, zoomPill.getChildAt(0).id)
        assertEquals(R.id.tvZoomPillPercent, zoomPill.getChildAt(1).id)
        assertNull(zoomPill.findViewById<View>(resourcesIdByName(ctx, "btnZoomLogo")))
    }

    private fun resourcesIdByName(ctx: android.content.Context, name: String): Int =
        ctx.resources.getIdentifier(name, "id", ctx.packageName)
}
