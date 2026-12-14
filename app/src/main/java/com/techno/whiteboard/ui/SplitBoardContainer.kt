package com.techno.whiteboard.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.ContextCompat
import com.techno.whiteboard.R
import com.techno.whiteboard.canvas.WhiteboardCanvasView
import com.techno.whiteboard.model.PatternType
import com.techno.whiteboard.model.ScoreboardManager
import com.techno.whiteboard.model.ScoreboardMode
import com.techno.whiteboard.model.ShapeType
import com.techno.whiteboard.model.SplitMode
import com.techno.whiteboard.model.TemplateType
import com.techno.whiteboard.model.ToolType

class SplitBoardContainer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    var splitMode: SplitMode = SplitMode.FULL_SCREEN
        private set

    var activeZoneIndex: Int = 0
        private set

    var showSeparateToolbars: Boolean = false
        private set

    // Dedicated single-canvas board (isolated from split-screen zones 0..3)
    private lateinit var fullScreenHolder: ZoneHolder
    // Up to 4 split-screen zones
    private val zoneContainers = mutableListOf<ZoneHolder>()
    private val dividerViews = mutableListOf<View>()

    private fun allHolders(): List<ZoneHolder> = zoneContainers + fullScreenHolder

    // Callbacks
    var onSearchRequested: ((WhiteboardCanvasView) -> Unit)? = null
    var onColorPickerRequested: ((WhiteboardCanvasView) -> Unit)? = null
    var onPenCustomizeRequested: ((WhiteboardCanvasView) -> Unit)? = null
    var onHighlighterCustomizeRequested: ((WhiteboardCanvasView) -> Unit)? = null
    var onEraserCustomizeRequested: ((WhiteboardCanvasView) -> Unit)? = null
    var onShapeCustomizeRequested: ((WhiteboardCanvasView) -> Unit)? = null
    var onActiveZoneChanged: ((Int, WhiteboardCanvasView) -> Unit)? = null
    var onToolbarModeChanged: ((Boolean) -> Unit)? = null
    var onScoreboardModeChangeRequested: ((ScoreboardMode) -> Unit)? = null
    var onCustomColorWheelRequested: ((Int, String, Int?, (Int) -> Unit) -> Unit)? = null
    var scoreboardOverlayHost: FrameLayout? = null

    // Palette colors for cycling or selecting
    private val quickColors = intArrayOf(
        Color.WHITE,
        Color.parseColor("#EF4444"), // Red
        Color.parseColor("#3B82F6"), // Blue
        Color.parseColor("#10B981"), // Green
        Color.parseColor("#FBBF24"), // Yellow
        Color.BLACK
    )

    inner class ZoneHolder(
        val container: FrameLayout,
        val canvas: WhiteboardCanvasView,
        val toolbar: View,
        val scoreboard: ZoneScoreboardView,
        val zoneIndex: Int
    ) {
        var currentColorIndex = 0

        val btnPen: ImageButton = toolbar.findViewById(R.id.btnSplitPen)
        val btnHighlighter: ImageButton = toolbar.findViewById(R.id.btnSplitHighlighter)
        val btnEraser: ImageButton = toolbar.findViewById(R.id.btnSplitEraser)
        val btnShapes: ImageButton = toolbar.findViewById(R.id.btnSplitShapes)
        val btnHand: ImageButton = toolbar.findViewById(R.id.btnSplitHand)
        val btnSearch: ImageButton = toolbar.findViewById(R.id.btnSplitSearch)
        val btnUndo: ImageButton = toolbar.findViewById(R.id.btnSplitUndo)
        val btnRedo: ImageButton = toolbar.findViewById(R.id.btnSplitRedo)
        val btnClear: ImageButton = toolbar.findViewById(R.id.btnSplitClear)
        val colorDot: View = toolbar.findViewById(R.id.viewSplitColorDot)
        val splitDivider: View? = toolbar.findViewById(R.id.viewSplitDivider)
        val toolbarRoot: ViewGroup? = toolbar.findViewById(R.id.splitToolbarRoot)
        val customizerManager: ZoneCustomizerManager = ZoneCustomizerManager(this, this@SplitBoardContainer)

        fun adaptForSplitMode(mode: SplitMode) {
            val density = container.resources.displayMetrics.density
            val (btnSizeDp, dotSizeDp, paddingDp, dividerMarginDp) = when (mode) {
                SplitMode.SPLIT_2 -> listOf(34, 18, 5, 3)
                SplitMode.SPLIT_3 -> listOf(28, 16, 4, 3)
                SplitMode.SPLIT_4 -> listOf(23, 14, 3, 2)
                SplitMode.FULL_SCREEN -> listOf(34, 18, 5, 3)
            }

            val btnSizePx = (btnSizeDp * density).toInt()
            val dotSizePx = (dotSizeDp * density).toInt()
            val paddingPx = (paddingDp * density).toInt()
            val divMarginPx = (dividerMarginDp * density).toInt()

            val buttons = listOf(btnHand, btnPen, btnHighlighter, btnEraser, btnShapes, btnSearch, btnUndo, btnRedo)
            for (btn in buttons) {
                val lp = btn.layoutParams
                lp.width = btnSizePx
                lp.height = btnSizePx
                btn.layoutParams = lp
                btn.setPadding(paddingPx, paddingPx, paddingPx, paddingPx)
            }

            val dotLp = colorDot.layoutParams as? ViewGroup.MarginLayoutParams
            if (dotLp != null) {
                dotLp.width = dotSizePx
                dotLp.height = dotSizePx
                dotLp.marginStart = divMarginPx
                dotLp.marginEnd = divMarginPx + (2 * density).toInt()
                colorDot.layoutParams = dotLp
            }

            val divLp = splitDivider?.layoutParams as? ViewGroup.MarginLayoutParams
            if (divLp != null) {
                divLp.height = (btnSizeDp * 0.65f * density).toInt()
                divLp.marginStart = divMarginPx
                divLp.marginEnd = divMarginPx
                splitDivider?.layoutParams = divLp
            }

            val innerPaddingStartEnd = when (mode) {
                SplitMode.SPLIT_4 -> (3 * density).toInt()
                SplitMode.SPLIT_3 -> (4 * density).toInt()
                else -> (6 * density).toInt()
            }
            val innerPaddingTopBottom = (2 * density).toInt()
            toolbarRoot?.setPadding(innerPaddingStartEnd, innerPaddingTopBottom, innerPaddingStartEnd, innerPaddingTopBottom)

            toolbar.post {
                toolbar.pivotX = toolbar.width / 2f
                toolbar.pivotY = toolbar.height.toFloat()
                toolbar.scaleX = this@SplitBoardContainer.currentToolbarScale
                toolbar.scaleY = this@SplitBoardContainer.currentToolbarScale
            }
        }

        fun updateButtonStates() {
            val activeColor = Color.parseColor("#3B82F6")
            val inactiveColor = Color.parseColor("#94A3B8")

            btnPen.setColorFilter(if (canvas.toolState.toolType == ToolType.PEN) activeColor else inactiveColor)
            val isHighlighter = canvas.toolState.toolType == ToolType.HIGHLIGHTER || canvas.toolState.toolType == ToolType.LASER_PEN
            btnHighlighter.setColorFilter(if (isHighlighter) activeColor else inactiveColor)
            val isEraser = canvas.toolState.toolType == ToolType.ERASER_STROKE || canvas.toolState.toolType == ToolType.ERASER_AREA
            btnEraser.setColorFilter(if (isEraser) activeColor else inactiveColor)
            btnShapes.setColorFilter(if (canvas.toolState.toolType == ToolType.SHAPE) activeColor else inactiveColor)
            val isHand = canvas.toolState.toolType == ToolType.PAN_ZOOM || canvas.toolState.toolType == ToolType.LASSO_SELECT
            btnHand.setColorFilter(if (isHand) activeColor else inactiveColor)
            if (canvas.toolState.toolType == ToolType.LASSO_SELECT) {
                btnHand.setImageResource(R.drawable.ic_lasso)
            } else {
                btnHand.setImageResource(R.drawable.ic_hand)
            }

            // Update color dot
            val dotStroke = if (canvas.toolState.color == Color.WHITE) Color.parseColor("#94A3B8") else Color.WHITE
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(canvas.toolState.color)
                setStroke((1.5f * container.resources.displayMetrics.density).toInt(), dotStroke)
            }
            colorDot.background = bg
        }

        fun setupListeners() {
            btnPen.setOnClickListener {
                setActiveZone(zoneIndex)
                if (canvas.toolState.toolType == ToolType.PEN) {
                    customizerManager.toggle(ZoneCustomizerType.PEN)
                } else {
                    canvas.toolState.toolType = ToolType.PEN
                    customizerManager.hide()
                    updateButtonStates()
                }
            }

            btnPen.setOnLongClickListener {
                setActiveZone(zoneIndex)
                canvas.toolState.toolType = ToolType.PEN
                updateButtonStates()
                customizerManager.show(ZoneCustomizerType.PEN)
                true
            }

            btnHighlighter.setOnClickListener {
                setActiveZone(zoneIndex)
                val isHighlighter = canvas.toolState.toolType == ToolType.HIGHLIGHTER || canvas.toolState.toolType == ToolType.LASER_PEN
                if (isHighlighter) {
                    customizerManager.toggle(ZoneCustomizerType.HIGHLIGHTER)
                } else {
                    canvas.toolState.toolType = ToolType.HIGHLIGHTER
                    customizerManager.hide()
                    updateButtonStates()
                }
            }

            btnHighlighter.setOnLongClickListener {
                setActiveZone(zoneIndex)
                if (canvas.toolState.toolType != ToolType.HIGHLIGHTER && canvas.toolState.toolType != ToolType.LASER_PEN) {
                    canvas.toolState.toolType = ToolType.HIGHLIGHTER
                }
                updateButtonStates()
                customizerManager.show(ZoneCustomizerType.HIGHLIGHTER)
                true
            }

            btnEraser.setOnClickListener {
                setActiveZone(zoneIndex)
                val isEraser = canvas.toolState.toolType == ToolType.ERASER_STROKE || canvas.toolState.toolType == ToolType.ERASER_AREA
                if (isEraser) {
                    customizerManager.toggle(ZoneCustomizerType.ERASER)
                } else {
                    canvas.toolState.toolType = ToolType.ERASER_STROKE
                    customizerManager.hide()
                    updateButtonStates()
                }
            }

            btnEraser.setOnLongClickListener {
                setActiveZone(zoneIndex)
                canvas.toolState.toolType = ToolType.ERASER_STROKE
                updateButtonStates()
                customizerManager.show(ZoneCustomizerType.ERASER)
                true
            }

            colorDot.setOnClickListener {
                setActiveZone(zoneIndex)
                customizerManager.toggle(ZoneCustomizerType.COLOR)
            }

            btnShapes.setOnClickListener { v ->
                setActiveZone(zoneIndex)
                if (canvas.toolState.toolType == ToolType.SHAPE) {
                    onShapeCustomizeRequested?.invoke(canvas)
                } else {
                    canvas.toolState.toolType = ToolType.SHAPE
                    if (canvas.toolState.shapeType == ShapeType.NONE) {
                        canvas.toolState.shapeType = ShapeType.RECTANGLE
                    }
                    updateButtonStates()
                    onShapeCustomizeRequested?.invoke(canvas)
                }
            }
            btnShapes.setOnLongClickListener { v ->
                setActiveZone(zoneIndex)
                canvas.toolState.toolType = ToolType.SHAPE
                if (canvas.toolState.shapeType == ShapeType.NONE) {
                    canvas.toolState.shapeType = ShapeType.RECTANGLE
                }
                updateButtonStates()
                onShapeCustomizeRequested?.invoke(canvas)
                true
            }

            var lastHandClickTime = 0L
            var currentHandToolType = ToolType.PAN_ZOOM
            val handDoubleClickHandler = android.os.Handler(android.os.Looper.getMainLooper())
            var pendingHandSingleClickRunnable: Runnable? = null

            btnHand.setOnClickListener {
                setActiveZone(zoneIndex)
                val now = System.currentTimeMillis()
                val isCurrentlyHandOrLasso = (canvas.toolState.toolType == ToolType.PAN_ZOOM || canvas.toolState.toolType == ToolType.LASSO_SELECT)

                if (now - lastHandClickTime < 320L) {
                    pendingHandSingleClickRunnable?.let { handDoubleClickHandler.removeCallbacks(it) }
                    pendingHandSingleClickRunnable = null
                    lastHandClickTime = 0L

                    if (currentHandToolType == ToolType.LASSO_SELECT) {
                        currentHandToolType = ToolType.PAN_ZOOM
                        canvas.toolState.toolType = ToolType.PAN_ZOOM
                        canvas.clearSelection()
                        btnHand.setImageResource(R.drawable.ic_hand)
                    } else {
                        currentHandToolType = ToolType.LASSO_SELECT
                        canvas.toolState.toolType = ToolType.LASSO_SELECT
                        btnHand.setImageResource(R.drawable.ic_lasso)
                    }
                    customizerManager.hide()
                    updateButtonStates()
                } else {
                    lastHandClickTime = now
                    if (isCurrentlyHandOrLasso) {
                        pendingHandSingleClickRunnable?.let { handDoubleClickHandler.removeCallbacks(it) }
                        val runnable = Runnable {
                            if (canvas.toolState.toolType == ToolType.PAN_ZOOM || canvas.toolState.toolType == ToolType.LASSO_SELECT) {
                                canvas.toolState.toolType = ToolType.PEN
                                canvas.clearSelection()
                                customizerManager.hide()
                                updateButtonStates()
                            }
                        }
                        pendingHandSingleClickRunnable = runnable
                        handDoubleClickHandler.postDelayed(runnable, 220L)
                    } else {
                        canvas.toolState.toolType = currentHandToolType
                        btnHand.setImageResource(
                            if (currentHandToolType == ToolType.LASSO_SELECT) R.drawable.ic_lasso else R.drawable.ic_hand
                        )
                        customizerManager.hide()
                        updateButtonStates()
                    }
                }
            }

            btnSearch.setOnClickListener {
                setActiveZone(zoneIndex)
                onSearchRequested?.invoke(canvas)
            }

            btnUndo.setOnClickListener {
                setActiveZone(zoneIndex)
                canvas.undo()
            }
            btnRedo.setOnClickListener {
                setActiveZone(zoneIndex)
                canvas.redo()
            }
            btnClear.setOnClickListener {
                setActiveZone(zoneIndex)
                canvas.clearCanvas()
            }

            // Tooltips with clear descriptions
            androidx.appcompat.widget.TooltipCompat.setTooltipText(btnPen, "Pen Tool (Hold for options)")
            androidx.appcompat.widget.TooltipCompat.setTooltipText(colorDot, "Color Palette & Wheel")
            androidx.appcompat.widget.TooltipCompat.setTooltipText(btnHighlighter, "Highlighter & Laser (Hold for options)")
            androidx.appcompat.widget.TooltipCompat.setTooltipText(btnEraser, "Eraser Tool (Hold for options)")
            TooltipHelper.setupTooltip(btnShapes, "Geometric Shapes", "Draw geometric shapes: Lines, Arrows, Rectangles, Circles, Triangles, and Axes.")
            TooltipHelper.setupTooltip(btnSearch, "Elements", "3D Objects, Excalidraw libraries, and educational icons.")
            TooltipHelper.setupTooltip(btnUndo, "Undo", "Revert the last stroke or action.")
            TooltipHelper.setupTooltip(btnRedo, "Redo", "Restore the previously reverted action.")
            TooltipHelper.setupTooltip(btnClear, "Clear Canvas", "Erase all strokes and images from this whiteboard zone.")

            updateButtonStates()
        }
    }

    private val scoreUpdateListener = {
        for (holder in zoneContainers) {
            holder.scoreboard.updateZoneDisplay()
        }
    }

    private val scoreboardModeListener = { mode: ScoreboardMode ->
        setPerZoneScoreboardsVisible(mode == ScoreboardMode.SEPARATE)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ScoreboardManager.addScoreListener(scoreUpdateListener)
        ScoreboardManager.addModeListener(scoreboardModeListener)
        setPerZoneScoreboardsVisible(ScoreboardManager.mode == ScoreboardMode.SEPARATE)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        ScoreboardManager.removeScoreListener(scoreUpdateListener)
        ScoreboardManager.removeModeListener(scoreboardModeListener)
        val host = scoreboardOverlayHost
        if (host != null) {
            for (holder in zoneContainers) {
                if (holder.scoreboard.parent == host) {
                    host.removeView(holder.scoreboard)
                }
            }
        }
    }

    init {
        fullScreenHolder = createZoneHolder(zoneIndex = 0, isFullScreenBoard = true)
        addView(fullScreenHolder.container)

        // Initialize 4 split-screen zones ready to be displayed
        for (i in 0..3) {
            val holder = createZoneHolder(zoneIndex = i, isFullScreenBoard = false)
            zoneContainers.add(holder)
            addView(holder.container)
        }

        // Initialize 3 dividers with prominent styling and spacing
        for (i in 0..2) {
            val div = View(context).apply {
                setBackgroundResource(R.drawable.bg_split_divider)
                visibility = GONE
                isClickable = true
            }
            dividerViews.add(div)
            addView(div)
        }

        setSplitMode(SplitMode.FULL_SCREEN)
    }

    private fun createZoneHolder(zoneIndex: Int, isFullScreenBoard: Boolean): ZoneHolder {
        val frame = FrameLayout(context)
        val canvas = WhiteboardCanvasView(context).apply {
            isPalmToEraseEnabled = this@SplitBoardContainer.isPalmToEraseActive
        }
        val toolbar = LayoutInflater.from(context).inflate(R.layout.layout_split_toolbar, frame, false).apply {
            if (isFullScreenBoard) visibility = GONE
        }
        val scoreboard = ZoneScoreboardView(context).apply {
            this.zoneIndex = zoneIndex
            visibility = GONE
            val density = resources.displayMetrics.density
            val lp = LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ).apply {
                topMargin = (48 * density).toInt()
            }
            layoutParams = lp
            elevation = 15f * density

            onSwitchToUnifiedRequested = {
                onScoreboardModeChangeRequested?.invoke(ScoreboardMode.UNIFIED)
            }
            onCloseRequested = {
                onScoreboardModeChangeRequested?.invoke(ScoreboardMode.OFF)
            }
        }

        canvas.onTouchDownListener = {
            if (isFullScreenBoard) {
                fullScreenHolder.customizerManager.hide()
            } else {
                if (!showSeparateToolbars) {
                    val activeTool = getActiveCanvas().toolState
                    if (canvas.toolState !== activeTool) {
                        canvas.toolState.copyFrom(activeTool)
                    }
                }
                setActiveZone(zoneIndex)
                zoneContainers.getOrNull(zoneIndex)?.customizerManager?.hide()
            }
        }

        frame.addView(canvas, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        frame.addView(toolbar)
        frame.addView(scoreboard)

        val holder = ZoneHolder(frame, canvas, toolbar, scoreboard, zoneIndex)
        holder.setupListeners()
        return holder
    }

    fun setPerZoneScoreboardsVisible(visible: Boolean) {
        val count = getVisibleZoneCount()
        val host = scoreboardOverlayHost
        for (i in zoneContainers.indices) {
            val sb = zoneContainers[i].scoreboard
            if (i < count && splitMode != SplitMode.FULL_SCREEN && visible) {
                if (host != null) {
                    if (sb.parent != host) {
                        (sb.parent as? ViewGroup)?.removeView(sb)
                        host.addView(sb)
                    }
                }
                sb.visibility = VISIBLE
                sb.elevation = 42f * resources.displayMetrics.density
                sb.bringToFront()
                sb.updateZoneDisplay()
                post {
                    val zoneBounds = getZoneBounds(i)
                    val density = resources.displayMetrics.density
                    val sbW = (if (sb.width > 0) sb.width.toFloat() else (120 * density))
                    val sbH = (if (sb.height > 0) sb.height.toFloat() else (34 * density))
                    val safe = FloatingWindowBoundsHelper.computeSafeBounds(
                        sb,
                        sbW,
                        sbH,
                        restrictToZoneIndex = i
                    )
                    if (sb.x == 0f && sb.y == 0f) {
                        sb.x = (zoneBounds.left + (zoneBounds.width() - sbW) / 2f).coerceIn(safe.minX, safe.maxX)
                        sb.y = safe.minY
                    } else {
                        sb.x = sb.x.coerceIn(safe.minX, safe.maxX)
                        sb.y = sb.y.coerceIn(safe.minY, safe.maxY)
                    }
                }
            } else {
                sb.visibility = GONE
                if (host != null && sb.parent == host) {
                    host.removeView(sb)
                }
            }
        }
    }

    fun getVisibleZoneCount(): Int {
        return when (splitMode) {
            SplitMode.FULL_SCREEN -> 1
            SplitMode.SPLIT_2 -> 2
            SplitMode.SPLIT_3 -> 3
            SplitMode.SPLIT_4 -> 4
        }
    }

    fun setSplitMode(mode: SplitMode) {
        this.splitMode = mode
        if (activeZoneIndex >= getVisibleZoneCount()) {
            activeZoneIndex = 0
        }
        for (holder in allHolders()) {
            holder.customizerManager.hide()
            holder.adaptForSplitMode(mode)
        }
        updateZoneBorderStyles()
        updateToolbarsVisibility()
        syncToolStateToAllSplitZones()
        setPerZoneScoreboardsVisible(ScoreboardManager.mode == ScoreboardMode.SEPARATE)
        clampVisibleZoneScoreboards()
        onActiveZoneChanged?.invoke(activeZoneIndex, getActiveCanvas())
        requestLayout()
    }

    fun setActiveZone(index: Int) {
        val count = getVisibleZoneCount()
        val target = index.coerceIn(0, maxOf(0, count - 1))
        if (activeZoneIndex != target) {
            activeZoneIndex = target
            updateZoneBorderStyles()
            onActiveZoneChanged?.invoke(activeZoneIndex, getActiveCanvas())
        }
    }

    fun setSeparateToolbarsEnabled(enabled: Boolean) {
        showSeparateToolbars = enabled
        if (!enabled) {
            for (holder in zoneContainers) {
                holder.customizerManager.hide()
            }
            syncToolStateToAllSplitZones()
        }
        updateToolbarsVisibility()
    }

    fun syncToolStateToAllSplitZones(source: WhiteboardCanvasView = getActiveCanvas()) {
        if (splitMode == SplitMode.FULL_SCREEN || showSeparateToolbars) return
        for (holder in zoneContainers) {
            if (holder.canvas !== source) {
                holder.canvas.toolState.copyFrom(source.toolState)
            }
        }
        updateAllZoneToolbarStates()
    }

    fun updateToolbarsVisibility() {
        fullScreenHolder.toolbar.visibility = GONE
        val count = getVisibleZoneCount()
        for (i in zoneContainers.indices) {
            if (i < count && splitMode != SplitMode.FULL_SCREEN) {
                zoneContainers[i].toolbar.visibility = if (showSeparateToolbars) VISIBLE else GONE
            } else {
                zoneContainers[i].toolbar.visibility = GONE
            }
        }
        onToolbarModeChanged?.invoke(showSeparateToolbars)
        clampVisibleZoneScoreboards()
    }

    fun clampVisibleZoneScoreboards() {
        if (splitMode == SplitMode.FULL_SCREEN) return
        val count = getVisibleZoneCount()
        post {
            val density = resources.displayMetrics.density
            for (i in 0 until count) {
                val sb = zoneContainers[i].scoreboard
                if (sb.visibility != VISIBLE) continue
                val sbW = (if (sb.width > 0) sb.width.toFloat() else (120 * density))
                val sbH = (if (sb.height > 0) sb.height.toFloat() else (34 * density))
                val safe = FloatingWindowBoundsHelper.computeSafeBounds(
                    sb,
                    sbW,
                    sbH,
                    restrictToZoneIndex = i
                )
                sb.x = sb.x.coerceIn(safe.minX, safe.maxX)
                sb.y = sb.y.coerceIn(safe.minY, safe.maxY)
            }
        }
    }

    private val zoneAccentColors = intArrayOf(
        Color.parseColor("#38BDF8"), // Zone 1: Sky Blue
        Color.parseColor("#10B981"), // Zone 2: Emerald Green
        Color.parseColor("#F59E0B"), // Zone 3: Amber Gold
        Color.parseColor("#A855F7")  // Zone 4: Violet Purple
    )

    fun getZoneAccentColor(zoneIndex: Int): Int =
        zoneAccentColors[zoneIndex.coerceIn(0, zoneAccentColors.lastIndex)]

    fun updateZoneBorderStyles() {
        val density = resources.displayMetrics.density
        if (splitMode == SplitMode.FULL_SCREEN) {
            for (holder in zoneContainers) {
                holder.container.foreground = null
                holder.toolbar.setBackgroundResource(R.drawable.bg_toolbar)
            }
            return
        }
        val count = getVisibleZoneCount()
        for (i in zoneContainers.indices) {
            val holder = zoneContainers[i]
            if (i < count) {
                val baseColor = getZoneAccentColor(i)
                val isActive = (i == activeZoneIndex)
                val strokeColor = if (isActive) {
                    baseColor
                } else {
                    Color.argb(
                        145,
                        Color.red(baseColor),
                        Color.green(baseColor),
                        Color.blue(baseColor)
                    )
                }
                val borderDrawable = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    cornerRadius = 10f * density
                    setStroke(((if (isActive) 3f else 1.75f) * density).toInt().coerceAtLeast(2), strokeColor)
                }
                holder.container.foreground = borderDrawable

                val toolbarBg = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.parseColor("#E60F172A"))
                    cornerRadius = 18f * density
                    setStroke(((if (isActive) 1.75f else 1.1f) * density).toInt().coerceAtLeast(1), strokeColor)
                }
                holder.toolbar.background = toolbarBg
            } else {
                holder.container.foreground = null
            }
        }
    }

    fun updateAllZoneToolbarStates() {
        for (holder in allHolders()) {
            holder.updateButtonStates()
        }
    }

    fun setGlobalTemplate(template: TemplateType) {
        for (zone in allHolders()) {
            zone.canvas.templateType = template
        }
    }

    fun setGlobalBackgroundColor(color: Int) {
        for (zone in allHolders()) {
            zone.canvas.canvasBackgroundColor = color
        }
    }

    fun setGlobalPattern(pattern: PatternType) {
        for (zone in allHolders()) {
            zone.canvas.patternType = pattern
        }
    }

    fun setActiveZoneBackgroundColor(color: Int) {
        getActiveCanvas().canvasBackgroundColor = color
    }

    fun setActiveZonePattern(pattern: PatternType) {
        getActiveCanvas().patternType = pattern
    }

    private var isPalmToEraseActive: Boolean = true

    fun setDualTipStylusEnabled(enabled: Boolean) {
        for (zone in allHolders()) {
            zone.canvas.isDualTipStylusEnabled = enabled
        }
    }

    fun setPalmToEraseEnabled(enabled: Boolean) {
        isPalmToEraseActive = enabled
        for (zone in allHolders()) {
            zone.canvas.isPalmToEraseEnabled = enabled
        }
    }

    fun setStylusAndRecognitionSettings(
        circleToSelect: Boolean,
        scribbleToErase: Boolean,
        twoFingerUndo: Boolean,
        smoothInk: Boolean,
        shapeRecognition: Boolean,
        handwritingToText: Boolean,
        autoConvertText: Boolean,
        threeFingerGestures: Boolean = true
    ) {
        for (zone in allHolders()) {
            zone.canvas.isCircleToSelectEnabled = circleToSelect
            zone.canvas.isScribbleToEraseEnabled = scribbleToErase
            zone.canvas.isTwoFingerTapUndoEnabled = twoFingerUndo
            zone.canvas.isThreeFingerGesturesEnabled = threeFingerGestures
            zone.canvas.isSmoothInkEnabled = smoothInk
            zone.canvas.isShapeRecognitionEnabled = shapeRecognition
            zone.canvas.isHandwritingToTextEnabled = handwritingToText
            zone.canvas.isAutoConvertTextEnabled = autoConvertText
        }
    }

    fun setOnEditTextRequestedListener(
        listener: (com.techno.whiteboard.model.WhiteboardText, WhiteboardCanvasView) -> Unit
    ) {
        for (zone in allHolders()) {
            zone.canvas.onEditTextRequested = { textItem ->
                listener(textItem, zone.canvas)
            }
        }
    }

    var currentToolbarScale: Float = 1.0f

    fun setToolbarsScale(scale: Float) {
        currentToolbarScale = scale
        for (holder in allHolders()) {
            holder.toolbar.post {
                holder.toolbar.pivotX = holder.toolbar.width / 2f
                holder.toolbar.pivotY = holder.toolbar.height.toFloat()
                holder.toolbar.scaleX = scale
                holder.toolbar.scaleY = scale
            }
        }
    }

    fun getActiveCanvas(): WhiteboardCanvasView {
        if (splitMode == SplitMode.FULL_SCREEN) {
            return fullScreenHolder.canvas
        }
        return zoneContainers[activeZoneIndex.coerceIn(0, 3)].canvas
    }

    fun getCanvasForZone(index: Int): WhiteboardCanvasView {
        if (splitMode == SplitMode.FULL_SCREEN && index == 0) {
            return fullScreenHolder.canvas
        }
        return zoneContainers[index.coerceIn(0, 3)].canvas
    }

    fun getFullScreenCanvas(): WhiteboardCanvasView = fullScreenHolder.canvas

    fun getSplitZoneCanvas(index: Int): WhiteboardCanvasView {
        return zoneContainers[index.coerceIn(0, 3)].canvas
    }

    fun getZoneBounds(index: Int): android.graphics.RectF {
        if (splitMode == SplitMode.FULL_SCREEN) {
            return android.graphics.RectF(0f, 0f, width.toFloat(), height.toFloat())
        }
        val safeIdx = index.coerceIn(0, 3)
        if (safeIdx < zoneContainers.size) {
            val holder = zoneContainers[safeIdx]
            val c = holder.container
            if (c.visibility == VISIBLE && c.width > 0) {
                val left = c.left.toFloat()
                val top = c.top.toFloat()
                val right = c.right.toFloat()
                val tb = holder.toolbar
                val bottom = if (tb.visibility == VISIBLE && tb.top > 0) {
                    (c.top + tb.top).toFloat()
                } else {
                    c.bottom.toFloat()
                }
                return android.graphics.RectF(left, top, right, bottom)
            }
        }
        return android.graphics.RectF(0f, 0f, width.toFloat(), height.toFloat())
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)

        val density = resources.displayMetrics.density
        val divW = (8 * density).toInt()

        if (splitMode == SplitMode.FULL_SCREEN) {
            val fullWidthSpec = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY)
            val fullHeightSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
            fullScreenHolder.container.measure(fullWidthSpec, fullHeightSpec)
            return
        }

        val count = getVisibleZoneCount()
        val zoneW = if (count > 1) {
            val totalDivW = divW * (count - 1)
            (width - totalDivW) / count
        } else {
            width
        }

        val zoneWidthSpec = MeasureSpec.makeMeasureSpec(zoneW, MeasureSpec.EXACTLY)
        val zoneHeightSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)

        for (i in zoneContainers.indices) {
            if (i < count) {
                zoneContainers[i].container.measure(zoneWidthSpec, zoneHeightSpec)
            }
        }

        val divWidthSpec = MeasureSpec.makeMeasureSpec(divW, MeasureSpec.EXACTLY)
        val divHeightSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        for (i in 0 until (count - 1).coerceAtLeast(0)) {
            dividerViews[i].measure(divWidthSpec, divHeightSpec)
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val w = right - left
        val h = bottom - top
        val density = resources.displayMetrics.density
        val divW = (8 * density).toInt()

        // Hide all dividers first
        for (div in dividerViews) div.visibility = GONE

        when (splitMode) {
            SplitMode.FULL_SCREEN -> {
                fullScreenHolder.container.visibility = VISIBLE
                fullScreenHolder.container.layout(0, 0, w, h)
                for (holder in zoneContainers) {
                    holder.container.visibility = GONE
                }
            }

            SplitMode.SPLIT_2 -> {
                fullScreenHolder.container.visibility = GONE
                val totalDivW = divW
                val zoneW = (w - totalDivW) / 2

                // Zone 0 (Left)
                zoneContainers[0].container.visibility = VISIBLE
                zoneContainers[0].container.layout(0, 0, zoneW, h)

                // Divider 0
                dividerViews[0].visibility = VISIBLE
                dividerViews[0].layout(zoneW, 0, zoneW + divW, h)
                dividerViews[0].bringToFront()

                // Zone 1 (Right)
                zoneContainers[1].container.visibility = VISIBLE
                zoneContainers[1].container.layout(zoneW + divW, 0, w, h)

                zoneContainers[2].container.visibility = GONE
                zoneContainers[3].container.visibility = GONE
            }

            SplitMode.SPLIT_3 -> {
                val totalDivW = divW * 2
                val zoneW = (w - totalDivW) / 3

                // Zone 0
                zoneContainers[0].container.visibility = VISIBLE
                zoneContainers[0].container.layout(0, 0, zoneW, h)

                // Divider 0
                dividerViews[0].visibility = VISIBLE
                dividerViews[0].layout(zoneW, 0, zoneW + divW, h)
                dividerViews[0].bringToFront()

                // Zone 1
                zoneContainers[1].container.visibility = VISIBLE
                zoneContainers[1].container.layout(zoneW + divW, 0, zoneW * 2 + divW, h)

                // Divider 1
                dividerViews[1].visibility = VISIBLE
                dividerViews[1].layout(zoneW * 2 + divW, 0, zoneW * 2 + divW * 2, h)
                dividerViews[1].bringToFront()

                // Zone 2
                zoneContainers[2].container.visibility = VISIBLE
                zoneContainers[2].container.layout(zoneW * 2 + divW * 2, 0, w, h)

                zoneContainers[3].container.visibility = GONE
            }

            SplitMode.SPLIT_4 -> {
                val totalDivW = divW * 3
                val zoneW = (w - totalDivW) / 4

                // Zone 0: Column 1
                zoneContainers[0].container.visibility = VISIBLE
                zoneContainers[0].container.layout(0, 0, zoneW, h)

                // Divider 0
                dividerViews[0].visibility = VISIBLE
                dividerViews[0].layout(zoneW, 0, zoneW + divW, h)
                dividerViews[0].bringToFront()

                // Zone 1: Column 2
                zoneContainers[1].container.visibility = VISIBLE
                zoneContainers[1].container.layout(zoneW + divW, 0, zoneW * 2 + divW, h)

                // Divider 1
                dividerViews[1].visibility = VISIBLE
                dividerViews[1].layout(zoneW * 2 + divW, 0, zoneW * 2 + divW * 2, h)
                dividerViews[1].bringToFront()

                // Zone 2: Column 3
                zoneContainers[2].container.visibility = VISIBLE
                zoneContainers[2].container.layout(zoneW * 2 + divW * 2, 0, zoneW * 3 + divW * 2, h)

                // Divider 2
                dividerViews[2].visibility = VISIBLE
                dividerViews[2].layout(zoneW * 3 + divW * 2, 0, zoneW * 3 + divW * 3, h)
                dividerViews[2].bringToFront()

                // Zone 3: Column 4
                zoneContainers[3].container.visibility = VISIBLE
                zoneContainers[3].container.layout(zoneW * 3 + divW * 3, 0, w, h)
            }
        }
    }
}
