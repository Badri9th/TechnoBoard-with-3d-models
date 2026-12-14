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

            val hitX = cardRect.centerX()
            val drawHitY = cardRect.top + cardRect.height() * 0.17f
            assertEquals(
                "Draw button should hit at top row for angle=$angle",
                ImageHandleType.ACTION_DRAW,
                img.getHandleHit(hitX, drawHitY, 1.0f)
            )

            val copyHitY = cardRect.top + cardRect.height() * 0.50f
            assertEquals(
                "Copy button should hit at middle row for angle=$angle",
                ImageHandleType.ACTION_COPY,
                img.getHandleHit(hitX, copyHitY, 1.0f)
            )

            val deleteHitY = cardRect.top + cardRect.height() * 0.83f
            assertEquals(
                "Delete button should hit at bottom row for angle=$angle",
                ImageHandleType.ACTION_DELETE,
                img.getHandleHit(hitX, deleteHitY, 1.0f)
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

    @Test
    fun drawModeOnSelectedImageDrawsInsideImageAndExitsOnExitTap() {
        val canvas = WhiteboardCanvasView(themedContext())
        canvas.layout(0, 0, 1400, 900)
        canvas.toolState.toolType = ToolType.PEN

        // Default recognition settings must be disabled
        assertEquals(false, canvas.isShapeRecognitionEnabled)
        assertEquals(false, canvas.isHandwritingToTextEnabled)

        val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val img = WhiteboardImage(bitmap = bmp, x = 300f, y = 300f, width = 200f, height = 200f)
        canvas.images.add(img)

        // Hold to select image
        val t0 = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 300f, 300f, 0)
        canvas.dispatchTouchEvent(down)
        ShadowLooper.idleMainLooper(350, TimeUnit.MILLISECONDS)
        val up = MotionEvent.obtain(t0, t0 + 350, MotionEvent.ACTION_UP, 300f, 300f, 0)
        canvas.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
        assertEquals(img, getSelectedImage(canvas))

        // Tap "Draw" row on action card
        val drawRow = img.getDrawRowRect(1.0f)
        val t1 = SystemClock.uptimeMillis() + 50
        val drawDown = MotionEvent.obtain(t1, t1, MotionEvent.ACTION_DOWN, drawRow.centerX(), drawRow.centerY(), 0)
        val drawUp = MotionEvent.obtain(t1, t1 + 20, MotionEvent.ACTION_UP, drawRow.centerX(), drawRow.centerY(), 0)
        canvas.dispatchTouchEvent(drawDown)
        canvas.dispatchTouchEvent(drawUp)
        drawDown.recycle()
        drawUp.recycle()
        assertEquals(img, canvas.getDrawingTargetImage())

        // Draw inside image: should create stroke without moving image
        val initX = img.x
        val t2 = SystemClock.uptimeMillis() + 100
        val penDown = MotionEvent.obtain(t2, t2, MotionEvent.ACTION_DOWN, 260f, 260f, 0)
        val penMove = MotionEvent.obtain(t2, t2 + 20, MotionEvent.ACTION_MOVE, 340f, 340f, 0)
        val penUp = MotionEvent.obtain(t2, t2 + 40, MotionEvent.ACTION_UP, 340f, 340f, 0)
        canvas.dispatchTouchEvent(penDown)
        canvas.dispatchTouchEvent(penMove)
        canvas.dispatchTouchEvent(penUp)
        penDown.recycle()
        penMove.recycle()
        penUp.recycle()
        assertEquals(initX, img.x, 0.1f)
        assertEquals(1, canvas.strokes.size)

        // Tap "Exit" (same top slot) to leave Draw mode
        val t3 = SystemClock.uptimeMillis() + 160
        val exitDown = MotionEvent.obtain(t3, t3, MotionEvent.ACTION_DOWN, drawRow.centerX(), drawRow.centerY(), 0)
        val exitUp = MotionEvent.obtain(t3, t3 + 20, MotionEvent.ACTION_UP, drawRow.centerX(), drawRow.centerY(), 0)
        canvas.dispatchTouchEvent(exitDown)
        canvas.dispatchTouchEvent(exitUp)
        exitDown.recycle()
        exitUp.recycle()
        assertNull(canvas.getDrawingTargetImage())
    }

    @Test
    fun shapePackManagerInstallsAndValidatesBundle() {
        val ctx = themedContext()
        assertEquals(false, com.techno.whiteboard.shapes.ShapePackManager.isPackDownloaded(ctx))
        val sampleJson = """{"pack_id":"v1","version":1,"shapes":[{"id":"CIRCLE"},{"id":"TRIANGLE"}]}"""
        assertTrue(com.techno.whiteboard.shapes.ShapePackManager.markPackInstalledFromJson(ctx, sampleJson))
        assertEquals(2, com.techno.whiteboard.shapes.ShapePackManager.getDownloadedShapeCount(ctx))
        // Old v1 (2 shapes) must NOT count as up-to-date v2 100-shape pack
        assertEquals(false, com.techno.whiteboard.shapes.ShapePackManager.isPackDownloaded(ctx))

        val repoPack = java.io.File("../shape_recognition_pack.json").takeIf { it.exists() }
            ?: java.io.File("shape_recognition_pack.json")
        if (repoPack.exists()) {
            assertTrue(com.techno.whiteboard.shapes.ShapePackManager.markPackInstalledFromJson(ctx, repoPack.readText()))
            assertTrue(com.techno.whiteboard.shapes.ShapePackManager.isPackDownloaded(ctx))
            assertEquals(100, com.techno.whiteboard.shapes.ShapePackManager.getDownloadedShapeCount(ctx))
            val loaded = com.techno.whiteboard.shapes.ShapePackManager.getLoadedShapes(ctx)
            assertEquals(100, loaded.size)
            assertTrue(loaded.all { it.id.isNotBlank() && it.label.isNotBlank() && it.category.isNotBlank() })
            assertEquals(8, com.techno.whiteboard.shapes.ShapePackManager.getPackPreviewSummary().size)
        }
    }

    @Test
    fun canvasAutoSaveManagerPersistsAndRestoresStrokesTextsAndImages() {
        val ctx = themedContext()
        val sourceBoard = com.techno.whiteboard.ui.SplitBoardContainer(ctx)
        val c0 = sourceBoard.getCanvasForZone(0)
        val stroke = com.techno.whiteboard.model.DrawingStroke(color = android.graphics.Color.CYAN, strokeWidth = 6f).apply {
            points.add(com.techno.whiteboard.model.DrawingPoint(10f, 20f))
            points.add(com.techno.whiteboard.model.DrawingPoint(80f, 90f))
        }
        c0.strokes.add(stroke)
        c0.texts.add(com.techno.whiteboard.model.WhiteboardText(text = "Saved Note", x = 120f, y = 140f, width = 200f, height = 60f))
        val bmp = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
        c0.images.add(WhiteboardImage(bitmap = bmp, x = 220f, y = 240f, width = 100f, height = 100f))

        com.techno.whiteboard.canvas.CanvasAutoSaveManager.save(ctx, sourceBoard)

        val restoredBoard = com.techno.whiteboard.ui.SplitBoardContainer(ctx)
        assertTrue(com.techno.whiteboard.canvas.CanvasAutoSaveManager.restore(ctx, restoredBoard))
        val rc0 = restoredBoard.getCanvasForZone(0)
        assertEquals(1, rc0.strokes.size)
        assertEquals(2, rc0.strokes[0].points.size)
        assertEquals(1, rc0.texts.size)
        assertEquals("Saved Note", rc0.texts[0].text)
        assertEquals(1, rc0.images.size)
        assertEquals(220f, rc0.images[0].x, 0.1f)
    }

    @Test
    fun all100ShapeThumbnailsDrawAndTodayDateViewsExist() {
        val ctx = themedContext()
        val repoPack = java.io.File("../shape_recognition_pack.json").takeIf { it.exists() }
            ?: java.io.File("shape_recognition_pack.json")
        if (repoPack.exists()) {
            assertTrue(com.techno.whiteboard.shapes.ShapePackManager.markPackInstalledFromJson(ctx, repoPack.readText()))
            val shapes = com.techno.whiteboard.shapes.ShapePackManager.getLoadedShapes(ctx)
            assertEquals(100, shapes.size)
            val bmp = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            for (entry in shapes) {
                val thumb = com.techno.whiteboard.shapes.ShapeThumbnailView(ctx, entry.id)
                thumb.layout(0, 0, 64, 48)
                thumb.draw(canvas)
            }
        }
        val settingsRoot = LayoutInflater.from(ctx).inflate(R.layout.dialog_settings, null, false)
        assertNotNull(settingsRoot.findViewById<View>(R.id.swShowTodayDate))
    }

    @Test
    fun splitModeBrowserAndScoreboardStayStrictlyWithinAssignedZone() {
        val ctx = themedContext()
        val root = android.widget.FrameLayout(ctx)
        val splitBoard = com.techno.whiteboard.ui.SplitBoardContainer(ctx).apply {
            id = R.id.splitBoardContainer
        }
        val overlayHost = android.widget.FrameLayout(ctx)
        root.addView(splitBoard, android.widget.FrameLayout.LayoutParams(1200, 800))
        root.addView(overlayHost, android.widget.FrameLayout.LayoutParams(1200, 800))

        splitBoard.setSplitMode(com.techno.whiteboard.model.SplitMode.SPLIT_2)
        root.measure(
            View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, 1200, 800)

        val z1Bounds = splitBoard.getZoneBounds(0)
        val z2Bounds = splitBoard.getZoneBounds(1)
        assertTrue(z1Bounds.right < z2Bounds.left)

        // Zone 1 Browser cannot cross into Zone 2
        val b1 = com.techno.whiteboard.search.FloatingBrowserView(ctx).apply {
            setTargetZone("Zone 1", 0)
        }
        overlayHost.addView(b1)
        val b1Safe = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(
            b1, 300f, 360f, restrictToZoneIndex = b1.getResolvedZoneIndex()
        )
        assertTrue(b1Safe.minX >= z1Bounds.left)
        assertTrue(b1Safe.maxX + 300f <= z1Bounds.right)

        // Zone 2 Scoreboard cannot cross into Zone 1
        val sb2 = com.techno.whiteboard.ui.ZoneScoreboardView(ctx).apply {
            zoneIndex = 1
        }
        overlayHost.addView(sb2)
        val sb2Safe = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(
            sb2, 120f, 34f, restrictToZoneIndex = sb2.zoneIndex
        )
        assertTrue(sb2Safe.minX >= z2Bounds.left)
        assertTrue(sb2Safe.maxX + 120f <= z2Bounds.right)
    }

    @Test
    fun singleCanvasContentIsIsolatedFromSplitScreenZones() {
        val ctx = themedContext()
        val splitBoard = com.techno.whiteboard.ui.SplitBoardContainer(ctx)
        splitBoard.measure(
            View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY)
        )
        splitBoard.layout(0, 0, 1200, 800)

        // Draw on Single Canvas (FULL_SCREEN)
        val fullCanvas = splitBoard.getActiveCanvas()
        assertEquals(splitBoard.getFullScreenCanvas(), fullCanvas)
        fullCanvas.strokes.add(
            com.techno.whiteboard.model.DrawingStroke(id = "single-1", color = 0xFFFFFFFF.toInt())
        )
        assertEquals(1, fullCanvas.strokes.size)

        // Switch to SPLIT_2 -> Zone 1 must NOT show Single Canvas content
        splitBoard.setSplitMode(com.techno.whiteboard.model.SplitMode.SPLIT_2)
        val splitZone0 = splitBoard.getActiveCanvas()
        assertEquals(splitBoard.getSplitZoneCanvas(0), splitZone0)
        assertEquals(0, splitZone0.strokes.size)

        // Draw in Split Zone 1, then switch back to Single Canvas
        splitZone0.strokes.add(
            com.techno.whiteboard.model.DrawingStroke(id = "split-1", color = 0xFF00FF00.toInt())
        )
        splitBoard.setSplitMode(com.techno.whiteboard.model.SplitMode.FULL_SCREEN)
        assertEquals(1, splitBoard.getActiveCanvas().strokes.size)
        assertEquals("single-1", splitBoard.getActiveCanvas().strokes[0].id)
    }

    @Test
    fun autoSavePreservesFullScreenAndSplitZoneBoardsIndependently() {
        val ctx = themedContext()
        val splitBoard = com.techno.whiteboard.ui.SplitBoardContainer(ctx)
        splitBoard.getFullScreenCanvas().strokes.add(
            com.techno.whiteboard.model.DrawingStroke(id = "fs-saved", color = 0xFFFFFFFF.toInt())
        )
        splitBoard.getSplitZoneCanvas(0).strokes.add(
            com.techno.whiteboard.model.DrawingStroke(id = "z0-saved", color = 0xFFFF0000.toInt())
        )
        splitBoard.setSplitMode(com.techno.whiteboard.model.SplitMode.SPLIT_2)

        com.techno.whiteboard.canvas.CanvasAutoSaveManager.save(ctx, splitBoard)

        val restoredBoard = com.techno.whiteboard.ui.SplitBoardContainer(ctx)
        assertTrue(com.techno.whiteboard.canvas.CanvasAutoSaveManager.restore(ctx, restoredBoard))
        assertEquals(com.techno.whiteboard.model.SplitMode.SPLIT_2, restoredBoard.splitMode)
        assertEquals(1, restoredBoard.getFullScreenCanvas().strokes.size)
        assertEquals("fs-saved", restoredBoard.getFullScreenCanvas().strokes[0].id)
        assertEquals(1, restoredBoard.getSplitZoneCanvas(0).strokes.size)
        assertEquals("z0-saved", restoredBoard.getSplitZoneCanvas(0).strokes[0].id)
    }

    @Test
    fun unifiedToolbarSyncsSelectedToolAcrossAllSplitZones() {
        val ctx = themedContext()
        val splitBoard = com.techno.whiteboard.ui.SplitBoardContainer(ctx)
        splitBoard.setSplitMode(com.techno.whiteboard.model.SplitMode.SPLIT_2)
        splitBoard.setSeparateToolbarsEnabled(false)
        splitBoard.measure(
            View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY)
        )
        splitBoard.layout(0, 0, 1200, 800)

        // Select Eraser on active Zone 0 and sync unified toolbar state
        val z0 = splitBoard.getSplitZoneCanvas(0)
        val z1 = splitBoard.getSplitZoneCanvas(1)
        z0.toolState.toolType = ToolType.ERASER_STROKE
        z0.toolState.eraserRadius = 48f
        splitBoard.syncToolStateToAllSplitZones(z0)

        assertEquals(ToolType.ERASER_STROKE, z1.toolState.toolType)
        assertEquals(48f, z1.toolState.eraserRadius, 0.01f)

        // Touching Zone 1 while Zone 0 changed tool must also pick up Zone 0's tool
        z0.toolState.toolType = ToolType.HIGHLIGHTER
        val t0 = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 100f, 100f, 0)
        val up = MotionEvent.obtain(t0, t0 + 20, MotionEvent.ACTION_UP, 100f, 100f, 0)
        z1.dispatchTouchEvent(down)
        z1.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
        assertEquals(ToolType.HIGHLIGHTER, z1.toolState.toolType)

        // In Separate Toolbars mode, zones keep independent tools
        splitBoard.setSeparateToolbarsEnabled(true)
        z0.toolState.toolType = ToolType.PEN
        z1.toolState.toolType = ToolType.ERASER_STROKE
        splitBoard.syncToolStateToAllSplitZones(z0)
        assertEquals(ToolType.ERASER_STROKE, z1.toolState.toolType)
    }

    @Test
    fun scoreboardSupportsCustomGroupNamesLeaderCrownAndRankings() {
        val ctx = themedContext()
        com.techno.whiteboard.model.ScoreboardManager.resetAllScores()
        com.techno.whiteboard.model.ScoreboardManager.setGroupName(0, "Team Red")
        com.techno.whiteboard.model.ScoreboardManager.setGroupName(1, "Team Blue")

        assertEquals(false, com.techno.whiteboard.model.ScoreboardManager.isLeader(0, 2))
        com.techno.whiteboard.model.ScoreboardManager.incrementScore(1, 3)
        assertEquals(true, com.techno.whiteboard.model.ScoreboardManager.isLeader(1, 2))
        assertEquals(false, com.techno.whiteboard.model.ScoreboardManager.isLeader(0, 2))
        assertEquals(listOf(1, 0), com.techno.whiteboard.model.ScoreboardManager.getRankedZones(2))

        val zoneSb = com.techno.whiteboard.ui.ZoneScoreboardView(ctx).apply { zoneIndex = 1 }
        assertEquals("Team Blue", zoneSb.findViewById<TextView>(R.id.tvZoneBadge).text.toString())
        assertEquals("3", zoneSb.findViewById<TextView>(R.id.tvZoneScore).text.toString())
        assertEquals(View.VISIBLE, zoneSb.findViewById<View>(R.id.ivZoneLeader).visibility)

        val unifiedSb = com.techno.whiteboard.ui.FloatingScoreboardView(ctx).apply { visibleZoneCount = 2 }
        assertEquals("Team Red", unifiedSb.findViewById<TextView>(R.id.tvUnifiedBadgeZ1).text.toString())
        assertEquals(View.GONE, unifiedSb.findViewById<View>(R.id.ivUnifiedLeaderZ1).visibility)
        assertEquals(View.VISIBLE, unifiedSb.findViewById<View>(R.id.ivUnifiedLeaderZ2).visibility)

        com.techno.whiteboard.model.ScoreboardManager.resetAllScores()
        com.techno.whiteboard.model.ScoreboardManager.setGroupName(0, "Group 1")
        com.techno.whiteboard.model.ScoreboardManager.setGroupName(1, "Group 2")
    }

    @Test
    fun unifiedScoreboardWithWrapContentIsFreelyDraggable() {
        val ctx = themedContext()
        val host = FrameLayout(ctx)
        val sb = com.techno.whiteboard.ui.FloatingScoreboardView(ctx).apply { visibleZoneCount = 2 }
        host.addView(
            sb,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        host.measure(
            View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY)
        )
        host.layout(0, 0, 1200, 800)

        val bounds = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(
            sb,
            sb.width.toFloat(),
            sb.height.toFloat()
        )
        assertTrue("Unified scoreboard must have horizontal drag range", bounds.maxX > bounds.minX)
        assertTrue("Unified scoreboard must have vertical drag range", bounds.maxY > bounds.minY)
    }
}
