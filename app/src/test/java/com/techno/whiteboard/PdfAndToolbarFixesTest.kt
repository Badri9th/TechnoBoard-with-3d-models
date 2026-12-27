package com.techno.whiteboard

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.MotionEvent
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import com.techno.whiteboard.canvas.WhiteboardCanvasView
import com.techno.whiteboard.model.ToolType
import com.techno.whiteboard.pdf.PdfNavigationLogic
import com.techno.whiteboard.ui.DraggableEdgeToolbarLayout
import com.techno.whiteboard.ui.UiScaleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class PdfAndToolbarFixesTest {

    @Test
    fun phoneWithLowOverrideDpiStaysAt1xWhileSmartboardScalesUp() {
        // Real phone MVQGNNHUKFKFQGCY with wm density 249 (1.556x) in landscape -> 1028x462dp
        val phoneScale = UiScaleHelper.computeResponsiveScale(1600, 720, 249f / 160f)
        assertEquals(1.0f, phoneScale, 0.01f)

        // True tablet (2560x1600 @ 2.0f -> 1280x800dp, short edge >= 540dp) scales up proportionally
        val tabletScale = UiScaleHelper.computeResponsiveScale(2560, 1600, 2.0f)
        assertEquals(1280f / 780f, tabletScale, 0.03f)

        // 75" Smartboard (1920x1080dp) scales up to 2.40x
        val boardScale = UiScaleHelper.computeResponsiveScale(3840, 2160, 2.0f)
        assertEquals(2.40f, boardScale, 0.01f)
    }

    @Test
    fun explicitHighlighterToolIsNotDowngradedToPenByFingerTouch() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        val canvas = WhiteboardCanvasView(ctx)
        canvas.isDualTipStylusEnabled = true
        canvas.toolState.toolType = ToolType.HIGHLIGHTER

        val props = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_FINGER
        })
        val coords = arrayOf(MotionEvent.PointerCoords().apply {
            x = 200f
            y = 200f
            touchMajor = 8f // small finger contact (<= broad threshold)
        })
        val fingerEvent = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 1, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
        try {
            assertEquals(ToolType.HIGHLIGHTER, canvas.resolveEffectiveTool(fingerEvent, 0))
        } finally {
            fingerEvent.recycle()
        }
    }

    @Test
    fun pdfNavigationLogicSupportsSingleTwoPageAndDirectJump() {
        // Single page mode on 5-page PDF
        assertFalse(PdfNavigationLogic.hasPreviousPage(0))
        assertTrue(PdfNavigationLogic.hasNextPage(0, 5, twoPageMode = false))
        assertEquals(1, PdfNavigationLogic.computeNextPageIndex(0, 5, twoPageMode = false))
        assertEquals(0, PdfNavigationLogic.computePrevPageIndex(1, twoPageMode = false))
        assertEquals(3, PdfNavigationLogic.computeJumpPageIndex(4, 5, twoPageMode = false))
        assertNull(PdfNavigationLogic.computeJumpPageIndex(6, 5, twoPageMode = false))
        assertEquals("Page 4 / 5", PdfNavigationLogic.formatPageIndicator(3, 5, twoPageMode = false))

        // Two-page mode on 5-page PDF: spreads [0,1], [2,3], [4]
        assertTrue(PdfNavigationLogic.hasNextPage(0, 5, twoPageMode = true))
        assertEquals(2, PdfNavigationLogic.computeNextPageIndex(0, 5, twoPageMode = true))
        assertEquals("Pages 1–2 / 5", PdfNavigationLogic.formatPageIndicator(0, 5, twoPageMode = true))
        assertEquals("Pages 3–4 / 5", PdfNavigationLogic.formatPageIndicator(2, 5, twoPageMode = true))
        assertEquals(4, PdfNavigationLogic.computeNextPageIndex(2, 5, twoPageMode = true))
        assertFalse(PdfNavigationLogic.hasNextPage(4, 5, twoPageMode = true))
        assertEquals("Page 5 / 5", PdfNavigationLogic.formatPageIndicator(4, 5, twoPageMode = true))

        // Jumping to page 4 in 2P mode lands on spread starting at index 2 (pages 3–4)
        assertEquals(2, PdfNavigationLogic.computeJumpPageIndex(4, 5, twoPageMode = true))
    }

    @Test
    fun fitPdfToScreenScalesLargePdfDownToFitCanvasViewport() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        val canvas = WhiteboardCanvasView(ctx)
        canvas.layout(0, 0, 1200, 700)
        canvas.pdfBitmap = Bitmap.createBitmap(1600, 2200, Bitmap.Config.ARGB_8888)

        canvas.fitPdfToScreen(topInsetPx = 80f, bottomInsetPx = 80f, sideInsetPx = 60f)
        // Available height is 540px vs 2200px PDF -> scale ~ 540/2200 = 0.245f
        assertTrue(canvas.getZoomFactor() < 0.35f)
        assertEquals(540f / 2200f, canvas.getZoomFactor(), 0.02f)
    }

    @Test
    fun toolbarAndPdfControlsLayoutsHaveEdgeHoldAndGoToPageViews() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        val root = LayoutInflater.from(ctx).inflate(R.layout.activity_main, null, false)

        val toolbar = root.findViewById<LinearLayout>(R.id.llGlobalToolbar)
        assertTrue(toolbar is DraggableEdgeToolbarLayout)
        assertTrue(toolbar.isClickable)

        val indicator = root.findViewById<TextView>(R.id.tvPdfPageIndicator)
        val layoutBtn = root.findViewById<TextView>(R.id.btnPdfLayoutToggle)
        assertNotNull(indicator)
        assertTrue(indicator.isClickable)
        assertNotNull(layoutBtn)
        assertEquals("1P", layoutBtn.text.toString())
    }

    @Test
    fun splitTopToolbarAndDropdownLayout_verifyRedesignedStructure() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        val root = LayoutInflater.from(ctx).inflate(R.layout.activity_main, null, false)

        val splitTop = root.findViewById<LinearLayout>(R.id.llSplitTopToolbar)
        assertNotNull(splitTop)
        assertNotNull(splitTop.findViewById<android.view.View>(R.id.ivSplitTopDragGrip))
        assertNotNull(splitTop.findViewById<android.view.View>(R.id.btnSplitModeSelect))
        assertEquals("2-Way", splitTop.findViewById<TextView>(R.id.tvSplitModeTitle).text.toString())
        assertNotNull(splitTop.findViewById<android.view.View>(R.id.btnSplitActiveZoneToggle))
        assertNotNull(splitTop.findViewById<android.view.View>(R.id.viewSplitZoneDot))
        assertNotNull(splitTop.findViewById<android.view.View>(R.id.llSplitZonePills))
        assertNotNull(splitTop.findViewById<android.view.View>(R.id.btnSplitZone1))
        assertNotNull(splitTop.findViewById<android.view.View>(R.id.btnSplitZone2))
        assertEquals("1 Bar", splitTop.findViewById<TextView>(R.id.tvSplitToolbarsStatus).text.toString())
        assertNotNull(splitTop.findViewById<android.view.View>(R.id.btnSplitBrowserMenu))
        assertNotNull(splitTop.findViewById<android.view.View>(R.id.btnSplitExitToFull))

        // Verify TopToolbarDropdownHelper renders cohesive dark dropdown rows
        val dropdownRoot = LayoutInflater.from(ctx).inflate(R.layout.popup_top_dropdown, null, false)
        assertNotNull(dropdownRoot.findViewById<TextView>(R.id.tvDropdownHeader))
        assertNotNull(dropdownRoot.findViewById<LinearLayout>(R.id.llDropdownItems))

        val rowRoot = LayoutInflater.from(ctx).inflate(R.layout.item_top_dropdown_row, null, false)
        assertNotNull(rowRoot.findViewById<TextView>(R.id.tvDropdownTitle))
        assertNotNull(rowRoot.findViewById<TextView>(R.id.tvDropdownSubtitle))
        assertNotNull(rowRoot.findViewById<TextView>(R.id.tvDropdownBadge))
        assertNotNull(rowRoot.findViewById<android.widget.ImageView>(R.id.ivDropdownCheck))
    }
}
