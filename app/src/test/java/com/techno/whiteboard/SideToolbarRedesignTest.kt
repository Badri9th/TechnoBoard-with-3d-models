package com.techno.whiteboard

import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import com.techno.whiteboard.canvas.WhiteboardCanvasView
import com.techno.whiteboard.ui.SidePopoverOption
import com.techno.whiteboard.ui.SideToolbarPopoverHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w1280dp-h720dp-mdpi")
class SideToolbarRedesignTest {

    private fun themedContext() =
        ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_TechnoWhiteboard)

    @Test
    fun sidePopoverShowsDirectionalArrowAndSingleLineOptions() {
        val ctx = themedContext()
        val host = FrameLayout(ctx)
        val anchor = View(ctx)
        host.addView(anchor, FrameLayout.LayoutParams(32, 32))
        host.measure(
            View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY)
        )
        host.layout(0, 0, 1280, 720)

        var dismissed = false
        val popup = SideToolbarPopoverHelper.showList(
            context = ctx,
            anchor = anchor,
            headerTitle = "Export & Board",
            dockedLeft = true,
            options = listOf(
                SidePopoverOption("Save as PNG", R.drawable.ic_export, badgeText = "1×") {},
                SidePopoverOption("Clear Canvas", R.drawable.ic_clear, isDanger = true) {}
            ),
            onDismiss = { dismissed = true }
        )

        val content = popup.contentView
        assertEquals("EXPORT & BOARD", content.findViewById<TextView>(R.id.tvPopoverHeader).text.toString())
        assertEquals(View.VISIBLE, content.findViewById<View>(R.id.ivPopoverArrowLeft).visibility)
        assertEquals(View.GONE, content.findViewById<View>(R.id.ivPopoverArrowRight).visibility)
        popup.dismiss()
        assertTrue(dismissed)

        val rightPopup = SideToolbarPopoverHelper.showList(
            context = ctx,
            anchor = anchor,
            headerTitle = "Import File",
            dockedLeft = false,
            options = listOf(
                SidePopoverOption("PDF Document", R.drawable.ic_pdf, badgeText = ".pdf") {}
            )
        )
        assertEquals(View.GONE, rightPopup.contentView.findViewById<View>(R.id.ivPopoverArrowLeft).visibility)
        assertEquals(View.VISIBLE, rightPopup.contentView.findViewById<View>(R.id.ivPopoverArrowRight).visibility)
        rightPopup.dismiss()
    }

    @Test
    fun splitAndBackgroundPopoverLayoutsInflateCleanly() {
        val inflater = LayoutInflater.from(themedContext())
        val splitView = inflater.inflate(R.layout.popover_split_layout, null)
        assertNotNull(splitView.findViewById<View>(R.id.tileSplit1))
        assertNotNull(splitView.findViewById<View>(R.id.tileSplit2))
        assertNotNull(splitView.findViewById<View>(R.id.tileSplit3))
        assertNotNull(splitView.findViewById<View>(R.id.tileSplit4))

        val bgView = inflater.inflate(R.layout.popover_background_picker, null)
        assertNotNull(bgView.findViewById<View>(R.id.llPopBgScope))
        assertNotNull(bgView.findViewById<View>(R.id.llPopBgColorsRow1))
        assertNotNull(bgView.findViewById<View>(R.id.llPopBgColorsRow2))
        assertNotNull(bgView.findViewById<View>(R.id.llPopBgPatternGrid))
    }

    @Test
    fun exportToBitmapSupportsHighResScale() {
        val canvas = WhiteboardCanvasView(themedContext())
        canvas.layout(0, 0, 400, 300)

        val standard = canvas.exportToBitmap(scale = 1f)
        val highRes = canvas.exportToBitmap(scale = 2f)
        assertEquals(400, standard.width)
        assertEquals(300, standard.height)
        assertEquals(800, highRes.width)
        assertEquals(600, highRes.height)
    }

    @Test
    fun settingsDropdownHelperRendersOptionsAndSelectsItem() {
        val ctx = themedContext()
        val host = FrameLayout(ctx)
        val anchor = View(ctx)
        host.addView(anchor, FrameLayout.LayoutParams(220, 36))
        host.measure(
            View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY)
        )
        host.layout(0, 0, 1280, 720)

        var pickedKey: String? = null
        val popup = com.techno.whiteboard.ui.SettingsDropdownHelper.show(
            context = ctx,
            anchor = anchor,
            items = listOf(
                com.techno.whiteboard.ui.SettingsDropdownItem("GRID", "Green Math Grid", android.graphics.Color.parseColor("#164E3D"), R.drawable.ic_pat_grid),
                com.techno.whiteboard.ui.SettingsDropdownItem("DOTS", "Dark Slate Dots", android.graphics.Color.parseColor("#1E293B"), R.drawable.ic_pat_dots)
            ),
            selectedKey = "GRID",
            onSelected = { pickedKey = it.key }
        )

        val panel = popup.contentView as android.widget.LinearLayout
        assertEquals(2, panel.childCount)
        assertEquals(View.VISIBLE, panel.getChildAt(0).findViewById<View>(R.id.ivSidePopoverCheck).visibility)
        assertEquals(View.GONE, panel.getChildAt(1).findViewById<View>(R.id.ivSidePopoverCheck).visibility)

        panel.getChildAt(1).performClick()
        assertEquals("DOTS", pickedKey)
    }

    @Test
    fun draggableEdgeToolbarDoesNotTreatButtonsAsEdgeDragZones() {
        val ctx = themedContext()
        val bar = com.techno.whiteboard.ui.DraggableEdgeToolbarLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(5, 8, 5, 6)
        }
        val splitBtn = android.widget.ImageButton(ctx).apply {
            id = R.id.btnGlobalSplit
            isClickable = true
        }
        val templatesBtn = android.widget.ImageButton(ctx).apply {
            id = R.id.btnGlobalTemplates
            isClickable = true
        }
        val collapseBtn = android.widget.ImageButton(ctx).apply {
            id = R.id.btnGlobalCollapse
            isClickable = true
        }
        bar.addView(splitBtn, android.widget.LinearLayout.LayoutParams(32, 32))
        bar.addView(templatesBtn, android.widget.LinearLayout.LayoutParams(32, 32))
        bar.addView(collapseBtn, android.widget.LinearLayout.LayoutParams(32, 22))
        bar.measure(
            View.MeasureSpec.makeMeasureSpec(42, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        bar.layout(0, 0, bar.measuredWidth, bar.measuredHeight)

        // Even the topmost pixel of Split and bottommost pixel of Collapse must NOT be swallowed as edge drags
        for (btn in listOf(splitBtn, templatesBtn, collapseBtn)) {
            val cx = (btn.left + btn.right) / 2f
            assertEquals("Top edge of ${btn.id} must stay clickable", false, bar.isTouchInEdgeZone(cx, btn.top.toFloat()))
            assertEquals("Center of ${btn.id} must stay clickable", false, bar.isTouchInEdgeZone(cx, (btn.top + btn.bottom) / 2f))
            assertEquals("Bottom edge of ${btn.id} must stay clickable", false, bar.isTouchInEdgeZone(cx, btn.bottom.toFloat()))
        }
        // Empty outer edge outside child buttons should still trigger drag
        assertTrue(bar.isTouchInEdgeZone(1f, 2f))
    }

    @Test
    fun redesignedFloatingBrowserExposesOverflowQuickChipsAndRoundedWebClipping() {
        val ctx = themedContext()
        val browser = com.techno.whiteboard.search.FloatingBrowserView(ctx)
        assertNotNull(browser.findViewById<View>(R.id.btnBrowserOverflow))
        assertNotNull(browser.findViewById<View>(R.id.llBrowserQuickBar))
        assertNotNull(browser.findViewById<View>(R.id.chipQuickImages))
        assertNotNull(browser.findViewById<View>(R.id.chipQuickYoutube))
        assertNotNull(browser.findViewById<View>(R.id.chipQuickWiki))
        assertNotNull(browser.findViewById<View>(R.id.chipQuickColor))
        assertNotNull(browser.findViewById<View>(R.id.ivBrowserCornerGrip))
        val webView = browser.findViewById<View>(R.id.webView)
        assertNotNull(webView)
        assertTrue("WebView parent must clip bottom corners to match glass shell", (webView.parent as View).clipToOutline)
    }

    @Test
    fun bottomToolbarDatePillAndZoomPopoverInflateWithDarkGlassIds() {
        val inflater = LayoutInflater.from(themedContext())
        val main = inflater.inflate(R.layout.activity_main, null)
        assertNotNull(main.findViewById<View>(R.id.llUnifiedBottomToolbar))
        assertNotNull(main.findViewById<View>(R.id.btnUnifiedPen))
        assertNotNull(main.findViewById<View>(R.id.llTodayDateCorner))
        assertNotNull(main.findViewById<View>(R.id.ivTodayDateIcon))
        assertNotNull(main.findViewById<TextView>(R.id.tvTodayDateCorner))
        assertNotNull(main.findViewById<View>(R.id.llZoomUnhideOption))
        assertEquals("100%", main.findViewById<TextView>(R.id.tvZoomPillPercent).text.toString())

        val zoomPop = inflater.inflate(R.layout.popup_menu_zoom_presets, null)
        assertNotNull(zoomPop.findViewById<View>(R.id.btnPopoverZoomOut))
        assertNotNull(zoomPop.findViewById<TextView>(R.id.tvPopoverZoomValue))
        assertNotNull(zoomPop.findViewById<View>(R.id.btnPopoverZoomIn))
        assertNotNull(zoomPop.findViewById<View>(R.id.btnPopoverZoomReset))
        assertNotNull(zoomPop.findViewById<View>(R.id.btnZoom100))
        assertNotNull(zoomPop.findViewById<View>(R.id.btnZoomFit))

        // Icon-first Split Screen Top Toolbar + inline 1-tap zone pills
        assertNotNull(main.findViewById<View>(R.id.ivSplitModeIcon))
        assertNotNull(main.findViewById<View>(R.id.btnSplitZone1))
        assertNotNull(main.findViewById<View>(R.id.btnSplitZone2))
        assertNotNull(main.findViewById<View>(R.id.btnSplitZone3))
        assertNotNull(main.findViewById<View>(R.id.btnSplitZone4))
    }

    @Test
    fun settingsAboutTabAndBuyMeAChaiButtonInflateCleanly() {
        val inflater = LayoutInflater.from(themedContext())
        val settings = inflater.inflate(R.layout.dialog_settings, null)
        assertNotNull(settings.findViewById<View>(R.id.llCatAbout))
        assertNotNull(settings.findViewById<View>(R.id.panelAbout))
        assertNotNull(settings.findViewById<TextView>(R.id.tvAboutAppVersion))
        assertNotNull(settings.findViewById<View>(R.id.btnAboutInstagram))
        assertNotNull(settings.findViewById<View>(R.id.btnAboutLinkedIn))
        assertNotNull(settings.findViewById<View>(R.id.btnAboutEmail))
        assertNotNull(settings.findViewById<View>(R.id.btnAboutGitHub))
        assertNotNull(settings.findViewById<View>(R.id.btnAboutBuyMeAChai))
        assertNotNull(settings.findViewById<View>(R.id.btnAboutReleases))
        assertNotNull(settings.findViewById<View>(R.id.ivAboutUpiLogo))
        assertNotNull(settings.findViewById<View>(R.id.swBetaUpdates))

        val main = inflater.inflate(R.layout.activity_main, null)
        assertNotNull(main.findViewById<View>(R.id.vSplashGlowRing))
        assertNotNull(main.findViewById<View>(R.id.vSplashAccentBar))
        assertEquals("Developed By Badri9th", main.findViewById<TextView>(R.id.tvSplashDevelopedBy).text.toString())

        val sigView = main.findViewById<com.techno.whiteboard.ui.SplashSignatureRevealView>(R.id.vSplashSignatureReveal)
        assertNotNull(sigView)
        sigView.layout(0, 0, 320, 320)
        val bmp = android.graphics.Bitmap.createBitmap(320, 320, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        for (p in listOf(0f, 0.5f, 1f)) {
            sigView.revealProgress = p
            sigView.draw(c)
        }
    }

    @Test
    fun snipOverlayWrapsHintAndDesktopModePreservesScale() {
        val ctx = themedContext()
        val snip = com.techno.whiteboard.search.SnipOverlayView(ctx).apply {
            isSnipActive = true
            layout(0, 0, 220, 180)
        }
        val bmp = android.graphics.Bitmap.createBitmap(220, 180, android.graphics.Bitmap.Config.ARGB_8888)
        snip.draw(android.graphics.Canvas(bmp))

        ctx.getSharedPreferences("techno_whiteboard_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .putInt("floating_browser_default_scale", 80)
            .commit()
        val browser = com.techno.whiteboard.search.FloatingBrowserView(ctx)
        browser.setDesktopMode(true, reload = false)
        assertTrue(browser.isDesktopModeEnabled())
        assertEquals("80%", browser.findViewById<TextView>(R.id.tvBrowserZoomLevel).text.toString())
        val webView = browser.findViewById<android.webkit.WebView>(R.id.webView)
        assertEquals(false, webView.settings.loadWithOverviewMode)
    }
}
