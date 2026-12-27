package com.techno.whiteboard.canvas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.Toast
import androidx.appcompat.widget.PopupMenu
import androidx.core.graphics.withMatrix
import com.techno.whiteboard.R
import com.techno.whiteboard.model.DrawingPoint
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.EraserMode
import com.techno.whiteboard.model.ImageHandleType
import com.techno.whiteboard.model.PatternType
import com.techno.whiteboard.model.PenStyle
import com.techno.whiteboard.model.ShapeType
import com.techno.whiteboard.model.TemplateType
import com.techno.whiteboard.model.ToolType
import com.techno.whiteboard.model.UserToolState
import com.techno.whiteboard.model.WhiteboardImage
import com.techno.whiteboard.model.WhiteboardSelectionGroup
import com.techno.whiteboard.model.ImageTransformState
import com.techno.whiteboard.model.TextTransformState
import com.techno.whiteboard.model.WhiteboardText
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class LaserPoint(
    val x: Float,
    val y: Float,
    val timestamp: Long = System.currentTimeMillis()
)

class WhiteboardCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Canvas Element Lists
    val strokes = mutableListOf<DrawingStroke>()
    private val undoStack = mutableListOf<CanvasAction>()
    private val redoStack = mutableListOf<CanvasAction>()
    val images = mutableListOf<WhiteboardImage>()
    val texts = mutableListOf<WhiteboardText>()
    var pdfBitmap: Bitmap? = null
    var onEditTextRequested: ((WhiteboardText) -> Unit)? = null

    // Multi-touch active strokes
    private val activeStrokes = mutableMapOf<Int, DrawingStroke>()
    private val activeLaserPoints = mutableListOf<LaserPoint>()

    // Current Tool State for this Canvas
    val toolState = UserToolState()
    var onTouchDownListener: (() -> Unit)? = null

    // Background Color and Pattern
    var canvasBackgroundColor: Int = Color.WHITE
        set(value) {
            field = value
            invalidate()
        }

    var patternType: PatternType = PatternType.NONE
        set(value) {
            field = value
            invalidate()
        }

    var templateType: TemplateType
        get() = when (patternType) {
            PatternType.NONE -> when (canvasBackgroundColor) {
                Color.parseColor("#164E3D"), Color.parseColor("#1B4332") -> TemplateType.GREEN_CHALKBOARD
                Color.parseColor("#1E293B"), Color.BLACK, Color.parseColor("#090D16") -> TemplateType.BLACKBOARD
                else -> TemplateType.PLAIN_WHITE
            }
            PatternType.GRID -> TemplateType.MATH_GRID
            PatternType.LINED_NOTEBOOK_MARGIN -> TemplateType.LINED_NOTEBOOK
            PatternType.DOTTED -> TemplateType.DOTTED
            else -> TemplateType.PLAIN_WHITE
        }
        set(value) {
            when (value) {
                TemplateType.PLAIN_WHITE -> {
                    canvasBackgroundColor = Color.WHITE
                    patternType = PatternType.NONE
                }
                TemplateType.BLACKBOARD -> {
                    canvasBackgroundColor = Color.parseColor("#1E293B")
                    patternType = PatternType.NONE
                }
                TemplateType.GREEN_CHALKBOARD -> {
                    canvasBackgroundColor = Color.parseColor("#164E3D")
                    patternType = PatternType.NONE
                }
                TemplateType.MATH_GRID -> {
                    canvasBackgroundColor = Color.WHITE
                    patternType = PatternType.GRID
                }
                TemplateType.LINED_NOTEBOOK -> {
                    canvasBackgroundColor = Color.WHITE
                    patternType = PatternType.LINED_NOTEBOOK_MARGIN
                }
                TemplateType.DOTTED -> {
                    canvasBackgroundColor = Color.parseColor("#F8FAFC")
                    patternType = PatternType.DOTTED
                }
            }
            invalidate()
        }

    // 2D Matrix Infinite Canvas Transformation
    private val worldMatrix = Matrix()
    private val inverseMatrix = Matrix()
    private var scaleFactor = 1.0f
    private var transX = 0f
    private var transY = 0f

    var onZoomChangeListener: ((Float) -> Unit)? = null
    private var lastPanTouchX = 0f
    private var lastPanTouchY = 0f
    private var lastTwoFingerMidX = 0f
    private var lastTwoFingerMidY = 0f

    // Pinch-to-zoom detector
    private val scaleGestureDetector: ScaleGestureDetector
    private var isScaling = false

    // Hardware rendering paints
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        isDither = true
        isFilterBitmap = true
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val shapeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val highlighterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_OVER)
    }

    private val templateGridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }

    private val templateMarginPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#F87171") // Red margin line
    }

    private val eraserIndicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#38BDF8")
        pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }

    private val eraserFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#2238BDF8")
    }

    private val lassoStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#EF4444")
        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }

    private val lassoFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#22EF4444")
    }

    // Redesigned Image Selection UI (Paints & Drawables)
    private val selectionDashedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#818CF8")
    }

    private val selectionHandleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#EEF2FF")
    }

    private val selectionHandleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#818CF8")
    }

    private val selectionStemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#818CF8")
    }

    private val actionCardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val actionCardShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#18000000")
    }

    private val actionCardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#E2E8F0")
    }

    private val actionCardDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#F1F5F9")
    }

    private val actionCardDeleteTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EF4444")
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val actionCardCopyTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334155")
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val actionCardAccentTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0284C7")
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val handwritingPillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        style = Paint.Style.FILL
    }

    private val handwritingPillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
    }

    private val handwritingPillBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0EA5E9")
        style = Paint.Style.FILL
    }

    private val handwritingPillBadgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val handwritingPillPreviewTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    private val deleteIconDrawable by lazy {
        androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_delete)?.mutate()
    }

    private val duplicateIconDrawable by lazy {
        androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_duplicate)?.mutate()
    }

    private val rotateIconDrawable by lazy {
        androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_rotate)?.mutate()
    }

    private val lockIconDrawable by lazy {
        androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_lock)?.mutate()
    }

    private val unlockIconDrawable by lazy {
        androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_unlock)?.mutate()
    }

    private val imageBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#38BDF8")
    }

    private val handleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val handleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2563EB")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val resizeHandleBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2563EB")
        style = Paint.Style.FILL
    }

    private val laserGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val laserCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val laserCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val laserDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val menuButtonBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
        style = Paint.Style.FILL
    }

    private val menuButtonBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }

    private val menuButtonIconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        strokeCap = Paint.Cap.ROUND
    }

    // Eraser pointer tracker for visual feedback
    private val activeEraserPoints = mutableMapOf<Int, PointF>()
    private val dragSessionRemovedStrokes = mutableListOf<DrawingStroke>()
    private val dragSessionAddedStrokes = mutableListOf<DrawingStroke>()
    private val selectionLassoPoints = mutableListOf<PointF>()
    private var isSelectingLasso = false
    private val lassoRenderPath = Path()

    var isDualTipStylusEnabled: Boolean = true
    var isPalmToEraseEnabled: Boolean = true
    var isCircleToSelectEnabled: Boolean = true
    var isScribbleToEraseEnabled: Boolean = true
    var isTwoFingerTapUndoEnabled: Boolean = true
    var isThreeFingerGesturesEnabled: Boolean = true
    var isSmoothInkEnabled: Boolean = true
    var isShapeRecognitionEnabled: Boolean = false
    var isHandwritingToTextEnabled: Boolean = false
    private var drawingTargetImage: WhiteboardImage? = null

    fun getDrawingTargetImage(): WhiteboardImage? = drawingTargetImage

    private fun clampWorldPointToImage(img: WhiteboardImage, pt: PointF): PointF {
        val local = WhiteboardImage.unrotatePoint(pt.x, pt.y, img.x, img.y, -img.rotation)
        val dst = img.getDstRect()
        val clampedX = local.x.coerceIn(dst.left, dst.right)
        val clampedY = local.y.coerceIn(dst.top, dst.bottom)
        return if (img.rotation != 0f) {
            WhiteboardImage.unrotatePoint(clampedX, clampedY, img.x, img.y, img.rotation)
        } else {
            PointF(clampedX, clampedY)
        }
    }
    var isAutoConvertTextEnabled: Boolean = false

    // Stylus Draw & Hold (~0.4s) state for Circle-to-Select and Shape Recognition
    private var holdPointerId: Int = -1
    private var holdOriginScreenX: Float = 0f
    private var holdOriginScreenY: Float = 0f
    private var isSmartLassoFromHold: Boolean = false
    private var snappedShapePointerId: Int = -1
    private val holdHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val holdCheckRunnable = Runnable { onStylusHoldTriggered() }

    // Two-finger tap undo state
    private var firstFingerDownTimeMs: Long = 0L
    private var firstFingerDownX: Float = 0f
    private var firstFingerDownY: Float = 0f
    private var secondFingerDownX: Float = 0f
    private var secondFingerDownY: Float = 0f
    private var twoFingerTapCandidate: Boolean = false
    private var maxPointerCountInGesture: Int = 0

    // Three-finger swipe gesture state (Swipe Left = Undo, Right = Redo, Down = Clear)
    private var threeFingerSwipeActive: Boolean = false
    private var threeFingerSwipeConsumed: Boolean = false
    private var threeFingerStartX: Float = 0f
    private var threeFingerStartY: Float = 0f

    // Tracks which active eraser pointers are palm-driven and their effective eraser radius (in world coords)
    private val activePalmPointers = mutableMapOf<Int, Float>()

    private val palmIndicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#38BDF8")
    }

    private val palmFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#2238BDF8")
    }

    // Session tracking for active stylus presence
    private var hasStylusEverBeenSeen: Boolean = false
    private var lastStylusTimestampMs: Long = 0L

    /**
     * Determines whether a given touch event pointer represents a palm / fist contact.
     * Supports:
     * 1) Android 11+ (API 30+) MotionEvent.TOOL_TYPE_PALM (toolType == 5).
     * 2) Physical touch contact dimension (> 18-20mm touchMajor / toolMajor on smart board IR or digitizer frames).
     * 3) Normalized contact size (size >= 0.18f on capacitive screens/tablets).
     */
    fun isPalmContact(event: MotionEvent, actionIndex: Int): Boolean {
        if (!isPalmToEraseEnabled) return false

        // On emulators and unit-test environments, simulated virtual touches report synthetic size/touchMajor without real palm contact.
        val isEmulator = Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
                         Build.HARDWARE.contains("goldfish", ignoreCase = true) ||
                         Build.HARDWARE.contains("robolectric", ignoreCase = true) ||
                         Build.FINGERPRINT.startsWith("generic", ignoreCase = true) ||
                         Build.FINGERPRINT.contains("robolectric", ignoreCase = true)
        if (isEmulator) return false

        val toolType = event.getToolType(actionIndex)
        // Active stylus fine tip is never a palm
        if (toolType == MotionEvent.TOOL_TYPE_STYLUS) return false

        // 1. Hardware TOOL_TYPE_PALM (constant 5 in Android 11+)
        if (toolType == 5) return true

        val dm = resources.displayMetrics
        val pxPerMm = if (dm.xdpi > 20f && dm.xdpi < 1000f) {
            dm.xdpi / 25.4f
        } else {
            dm.density * 160f / 25.4f
        }
        val palmThresholdPx = maxOf(36f * dm.density, 18f * pxPerMm)

        val touchMajor = event.getTouchMajor(actionIndex)
        val toolMajor = event.getToolMajor(actionIndex)
        var contactSize = maxOf(touchMajor, toolMajor)
        if (contactSize <= 0f) {
            val axisTouch = event.getAxisValue(MotionEvent.AXIS_TOUCH_MAJOR, actionIndex)
            val axisTool = event.getAxisValue(MotionEvent.AXIS_TOOL_MAJOR, actionIndex)
            contactSize = maxOf(axisTouch, axisTool)
        }

        if (contactSize >= palmThresholdPx) return true

        val size = event.getSize(actionIndex)
        if (size >= 0.18f) return true
        if (size > 0f && (size * minOf(dm.widthPixels, dm.heightPixels)) >= palmThresholdPx) {
            return true
        }

        return false
    }

    /**
     * Computes the effective palm eraser radius in canvas world coordinates.
     */
    fun getPalmEraserRadius(event: MotionEvent, actionIndex: Int): Float {
        val dm = resources.displayMetrics
        val touchMajor = event.getTouchMajor(actionIndex)
        val toolMajor = event.getToolMajor(actionIndex)
        var contactSize = maxOf(touchMajor, toolMajor)
        if (contactSize <= 0f) {
            val axisTouch = event.getAxisValue(MotionEvent.AXIS_TOUCH_MAJOR, actionIndex)
            val axisTool = event.getAxisValue(MotionEvent.AXIS_TOOL_MAJOR, actionIndex)
            contactSize = maxOf(axisTouch, axisTool)
        }
        if (contactSize <= 0f) {
            val size = event.getSize(actionIndex)
            if (size > 0f) {
                contactSize = size * minOf(dm.widthPixels, dm.heightPixels)
            }
        }
        val baseRadiusPx = if (contactSize > 40f * dm.density) {
            contactSize / 2f
        } else {
            48f * dm.density
        }
        return maxOf(28f * dm.density, baseRadiusPx) / scaleFactor
    }

    /**
     * Dual-Tip Smart Board Stylus logic:
     * - Front side of stylus: writes as PEN (fine tip).
     * - Back side of stylus: writes as HIGHLIGHTER (broad tip / tail end).
     *
     * Works seamlessly whether PEN or HIGHLIGHTER is selected on the bottom toolbar.
     * Accurately supports:
     *   1) Active/EMR/USI styluses: TOOL_TYPE_ERASER, barrel buttons, TOOL_TYPE_STYLUS fine front tip.
     *   2) Passive capacitive dual-ended pens: fine front tip (< 4.2mm) vs broad rubber dome back (> 4.2mm).
     *   3) Smart board interactive flat panels (Techno Technikknow, SMART, Promethean, ViewSonic)
     *      with dual IR pens (fine 2-3mm front tip vs broad 7-10mm back tip).
     *   4) Palm contact automatically mapped to area eraser.
     */
    fun resolveEffectiveTool(event: MotionEvent, actionIndex: Int): ToolType {
        // Palm contact (> 18mm or TOOL_TYPE_PALM or size >= 0.18) -> acts as palm eraser
        if (isPalmToEraseEnabled && isPalmContact(event, actionIndex)) {
            return ToolType.ERASER_AREA
        }

        if (!isDualTipStylusEnabled) {
            return toolState.toolType
        }

        // Only apply dual-tip pen/highlighter switching when user is in PEN mode.
        // If user explicitly chose HIGHLIGHTER, ERASER, SHAPE, PAN_ZOOM, or LASSO_SELECT, honor that tool directly.
        if (toolState.toolType != ToolType.PEN) {
            return toolState.toolType
        }

        val toolType = event.getToolType(actionIndex)
        val buttonState = event.buttonState

        if (toolType == MotionEvent.TOOL_TYPE_STYLUS) {
            hasStylusEverBeenSeen = true
            lastStylusTimestampMs = SystemClock.uptimeMillis()
        }

        val dm = resources.displayMetrics
        val pxPerMm = if (dm.xdpi > 20f && dm.xdpi < 1000f) {
            dm.xdpi / 25.4f
        } else {
            dm.density * 160f / 25.4f
        }

        // Contact dimension calculation across all hardware reporting axes
        val touchMajor = event.getTouchMajor(actionIndex)
        val toolMajor = event.getToolMajor(actionIndex)
        var contactSize = maxOf(touchMajor, toolMajor)
        if (contactSize <= 0f) {
            val axisTouch = event.getAxisValue(MotionEvent.AXIS_TOUCH_MAJOR, actionIndex)
            val axisTool = event.getAxisValue(MotionEvent.AXIS_TOOL_MAJOR, actionIndex)
            contactSize = maxOf(axisTouch, axisTool)
        }
        if (contactSize <= 0f && toolType != MotionEvent.TOOL_TYPE_STYLUS) {
            val size = event.getSize(actionIndex)
            if (size > 0f) {
                contactSize = size * minOf(dm.widthPixels, dm.heightPixels)
            }
        }

        // Physical millimeter thresholds:
        // Fine front tip: 1.5mm - 3.0mm
        // Broad back tip: 6.0mm - 10.0mm
        val fineBroadThresholdPx = maxOf(8f, 4.2f * pxPerMm)

        android.util.Log.d("DualTipStylus", "toolType=$toolType, contactSize=$contactSize, touchMajor=$touchMajor, toolMajor=$toolMajor, size=${event.getSize(actionIndex)}, buttonState=$buttonState, fineBroadThreshold=$fineBroadThresholdPx")

        // 1. BACK SIDE: Active stylus physical tail/eraser tip
        if (toolType == MotionEvent.TOOL_TYPE_ERASER) {
            return ToolType.HIGHLIGHTER
        }

        // 2. BACK SIDE: Stylus barrel button pressed while touching
        if (toolType == MotionEvent.TOOL_TYPE_STYLUS &&
            (buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY)) != 0
        ) {
            return ToolType.HIGHLIGHTER
        }

        // 3. BACK SIDE: Stylus reporting broad physical contact (broad tip on smart board IR/digitizer)
        if (toolType == MotionEvent.TOOL_TYPE_STYLUS && touchMajor > fineBroadThresholdPx) {
            return ToolType.HIGHLIGHTER
        }

        // 4. FRONT SIDE: Stylus fine tip -> writes as PEN
        if (toolType == MotionEvent.TOOL_TYPE_STYLUS) {
            return ToolType.PEN
        }

        // 5. BACK SIDE: Stylus session active (recent active stylus touch within 60s)
        // When user is holding an active stylus, non-stylus touch (FINGER / tail cap) is the BACK SIDE
        val recentStylusUse = hasStylusEverBeenSeen && (SystemClock.uptimeMillis() - lastStylusTimestampMs < 60_000L)
        if (recentStylusUse) {
            return ToolType.HIGHLIGHTER
        }

        // 6. BACK SIDE: Passive smart board or capacitive broad tip (6-10mm contact > threshold)
        if (contactSize > fineBroadThresholdPx) {
            return ToolType.HIGHLIGHTER
        }

        // 7. FRONT SIDE: Passive fine tip contact on smart board or disc tip (<= threshold)
        if (contactSize > 0f && contactSize <= fineBroadThresholdPx) {
            return ToolType.PEN
        }

        // 8. When toolbar is explicitly set to HIGHLIGHTER and not a fine tip
        if (toolState.toolType == ToolType.HIGHLIGHTER) {
            return ToolType.HIGHLIGHTER
        }

        // Default fallback (e.g. finger drawing when PEN is selected and no stylus detected)
        return ToolType.PEN
    }

    // Selected image interaction state
    private enum class ImageTouchMode { NONE, DRAG_MOVE, DRAG_RESIZE, DRAG_ROTATE }
    private var imageTouchMode = ImageTouchMode.NONE
    private var selectedImage: WhiteboardImage? = null
    private var activeHandleType = ImageHandleType.NONE
    private var imageDragStartWorld = PointF()
    private var initialImagePos = PointF()
    private var initialImageRot = 0f
    private var initialImageW = 1f
    private var initialImageH = 1f
    private var initialImageCrop = RectF(0f, 0f, 1f, 1f)
    private var resizeInitialW = 1f
    private var resizeInitialH = 1f
    private var resizeAspectRatio = 1f
    private var resizeFixedAnchorX = 0f
    private var resizeFixedAnchorY = 0f

    // Active selection group (Lasso selection)
    var activeSelectionGroup: WhiteboardSelectionGroup? = null
    private var groupTouchMode = ImageTouchMode.NONE
    private var groupDragStartWorld = PointF()
    private var initialGroupPos = PointF()
    private var initialGroupRot = 0f
    private var initialGroupW = 1f
    private var initialGroupH = 1f
    private var initialGroupStrokes = mutableListOf<DrawingStroke>()
    private var initialGroupImages = mutableListOf<WhiteboardImage>()
    private var initialGroupTexts = mutableListOf<WhiteboardText>()

    // Active single text selection / manipulation state
    var selectedText: WhiteboardText? = null
    private var textTouchMode = ImageTouchMode.NONE
    private var textDragStartWorld = PointF()
    private var initialTextPos = PointF()
    private var initialTextRot = 0f
    private var initialTextW = 1f
    private var initialTextH = 1f
    private var initialTextFontSize = 44f
    private var lastTextTapTimeMs = 0L
    private var lastTappedTextId: String? = null

    // Handwriting-to-Text clustering & floating 'Abc' pill state
    private val pendingHandwritingStrokes = mutableListOf<DrawingStroke>()
    var pendingHandwritingCandidateText: String? = null
        private set
    private var pendingHandwritingClusterBounds: RectF? = null
    private var handwritingPillScreenRect = RectF()
    private var handwritingSessionGeneration: Long = 0L
    private val handwritingPauseRunnable = Runnable { onHandwritingPauseTriggered() }

    // Click-and-hold (300ms) image/document selection so single taps/drags draw directly on documents
    private var pendingImageSelectHold: WhiteboardImage? = null
    private var pendingImageHoldPointerId: Int = -1
    private var pendingImageHoldScreenX = 0f
    private var pendingImageHoldScreenY = 0f
    private val imageSelectHoldHandler = Handler(Looper.getMainLooper())
    private val imageSelectHoldRunnable = Runnable { onImageSelectHoldTriggered() }

    // Action types for Undo/Redo
    sealed class CanvasAction {
        data class AddStroke(val stroke: DrawingStroke) : CanvasAction()
        data class RemoveStrokes(val strokes: List<DrawingStroke>) : CanvasAction()
        data class ReplaceStrokes(val removed: List<DrawingStroke>, val added: List<DrawingStroke>) : CanvasAction()
        data class AddImage(val image: WhiteboardImage) : CanvasAction()
        data class RemoveImage(val image: WhiteboardImage) : CanvasAction()
        data class TransformImage(
            val image: WhiteboardImage,
            val oldX: Float,
            val oldY: Float,
            val oldW: Float,
            val oldH: Float,
            val oldRot: Float,
            val newX: Float,
            val newY: Float,
            val newW: Float,
            val newH: Float,
            val newRot: Float,
            val oldCropRect: RectF = RectF(0f, 0f, 1f, 1f),
            val newCropRect: RectF = RectF(0f, 0f, 1f, 1f)
        ) : CanvasAction()
        data class AddText(val textItem: WhiteboardText) : CanvasAction()
        data class RemoveText(val textItem: WhiteboardText) : CanvasAction()
        data class TransformText(
            val textItem: WhiteboardText,
            val oldX: Float,
            val oldY: Float,
            val oldW: Float,
            val oldH: Float,
            val oldFontSize: Float,
            val oldRot: Float,
            val newX: Float,
            val newY: Float,
            val newW: Float,
            val newH: Float,
            val newFontSize: Float,
            val newRot: Float
        ) : CanvasAction()
        data class EditTextContent(
            val textItem: WhiteboardText,
            val oldText: String,
            val oldW: Float,
            val oldH: Float,
            val newText: String,
            val newW: Float,
            val newH: Float
        ) : CanvasAction()
        data class ConvertStrokesToText(
            val removedStrokes: List<DrawingStroke>,
            val addedText: WhiteboardText
        ) : CanvasAction()
        data class AddStrokesAndImages(
            val strokes: List<DrawingStroke>,
            val images: List<WhiteboardImage>,
            val texts: List<WhiteboardText> = emptyList()
        ) : CanvasAction()
        data class RemoveStrokesAndImages(
            val strokes: List<DrawingStroke>,
            val images: List<WhiteboardImage>,
            val texts: List<WhiteboardText> = emptyList()
        ) : CanvasAction()
        data class TransformGroup(
            val oldStrokes: List<Pair<DrawingStroke, DrawingStroke>>,
            val newStrokes: List<Pair<DrawingStroke, DrawingStroke>>,
            val oldImages: List<ImageTransformState>,
            val newImages: List<ImageTransformState>,
            val oldTexts: List<TextTransformState> = emptyList(),
            val newTexts: List<TextTransformState> = emptyList()
        ) : CanvasAction()
        data class ClearAll(
            val strokes: List<DrawingStroke>,
            val images: List<WhiteboardImage>,
            val texts: List<WhiteboardText> = emptyList()
        ) : CanvasAction()
    }

    init {
        // Hardware acceleration
        setLayerType(LAYER_TYPE_HARDWARE, null)

        scaleGestureDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            private var lastFocusX = 0f
            private var lastFocusY = 0f

            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                isScaling = true
                lastFocusX = detector.focusX
                lastFocusY = detector.focusY
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val factor = detector.scaleFactor
                val newScale = (scaleFactor * factor).coerceIn(0.2f, 5.0f)
                val focusX = detector.focusX
                val focusY = detector.focusY

                val deltaX = focusX - lastFocusX
                val deltaY = focusY - lastFocusY

                // Zoom centered around the touch gesture focus point + pan delta
                transX = focusX - (focusX - transX) * (newScale / scaleFactor) + deltaX
                transY = focusY - (focusY - transY) * (newScale / scaleFactor) + deltaY
                scaleFactor = newScale

                lastFocusX = focusX
                lastFocusY = focusY

                updateMatrix()
                invalidate()
                onZoomChangeListener?.invoke(scaleFactor)
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        })
    }

    private fun updateMatrix() {
        worldMatrix.reset()
        worldMatrix.postTranslate(transX, transY)
        worldMatrix.postScale(scaleFactor, scaleFactor, transX, transY)
        worldMatrix.invert(inverseMatrix)
    }

    fun screenToWorld(screenX: Float, screenY: Float): PointF {
        val pts = floatArrayOf(screenX, screenY)
        inverseMatrix.mapPoints(pts)
        return PointF(pts[0], pts[1])
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val actionIndex = event.actionIndex
        val pointerId = event.getPointerId(actionIndex)

        // 1. If in Free Move / Pan-Zoom mode:
        if (toolState.toolType == ToolType.PAN_ZOOM) {
            scaleGestureDetector.onTouchEvent(event)
            if (isScaling) {
                return true
            }
            when (action) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    lastPanTouchX = event.x
                    lastPanTouchY = event.y
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - lastPanTouchX
                    val dy = event.y - lastPanTouchY
                    transX += dx
                    transY += dy
                    lastPanTouchX = event.x
                    lastPanTouchY = event.y
                    updateMatrix()
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                    lastPanTouchX = 0f
                    lastPanTouchY = 0f
                    return true
                }
            }
            return true
        }

        val density = resources.displayMetrics.density

        // 2. Pinch-to-zoom & pan & two-finger tap undo: only if 2+ FINGERS are down and NO stylus or palm is active:
        val hasStylus = (0 until event.pointerCount).any {
            val t = event.getToolType(it)
            t == MotionEvent.TOOL_TYPE_STYLUS || t == MotionEvent.TOOL_TYPE_ERASER
        }
        val hasPalm = isPalmToEraseEnabled && (0 until event.pointerCount).any {
            isPalmContact(event, it)
        }

        if (action == MotionEvent.ACTION_DOWN) {
            twoFingerTapCandidate = false
            maxPointerCountInGesture = 1
            if (!hasStylus && !hasPalm && event.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER) {
                firstFingerDownTimeMs = SystemClock.uptimeMillis()
                firstFingerDownX = event.getX(0)
                firstFingerDownY = event.getY(0)
            }
        } else if (action == MotionEvent.ACTION_POINTER_DOWN) {
            maxPointerCountInGesture = max(maxPointerCountInGesture, event.pointerCount)
            if (isTwoFingerTapUndoEnabled &&
                event.pointerCount == 2 &&
                !hasStylus &&
                !hasPalm &&
                (SystemClock.uptimeMillis() - firstFingerDownTimeMs) < 250L &&
                hypot(event.getX(0) - firstFingerDownX, event.getY(0) - firstFingerDownY) < 28f * density
            ) {
                twoFingerTapCandidate = true
                secondFingerDownX = event.getX(1)
                secondFingerDownY = event.getY(1)
            } else if (event.pointerCount > 2) {
                twoFingerTapCandidate = false
            }

            if (isThreeFingerGesturesEnabled && event.pointerCount == 3 && !hasStylus && !hasPalm) {
                activeStrokes.clear()
                activeEraserPoints.clear()
                cancelHoldCheck()
                twoFingerTapCandidate = false
                threeFingerSwipeActive = true
                threeFingerSwipeConsumed = false
                threeFingerStartX = (event.getX(0) + event.getX(1) + event.getX(2)) / 3f
                threeFingerStartY = (event.getY(0) + event.getY(1) + event.getY(2)) / 3f
                invalidate()
                return true
            }
        }

        if (threeFingerSwipeActive) {
            if (action == MotionEvent.ACTION_MOVE && event.pointerCount >= 3 && !threeFingerSwipeConsumed) {
                val cx = (event.getX(0) + event.getX(1) + event.getX(2)) / 3f
                val cy = (event.getY(0) + event.getY(1) + event.getY(2)) / 3f
                val dx = cx - threeFingerStartX
                val dy = cy - threeFingerStartY
                val horizThresh = 55f * density
                val vertThresh = 70f * density

                when {
                    dx <= -horizThresh && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.35f -> {
                        threeFingerSwipeConsumed = true
                        if (undoStack.isNotEmpty()) {
                            undo()
                            performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        }
                    }
                    dx >= horizThresh && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.35f -> {
                        threeFingerSwipeConsumed = true
                        if (redoStack.isNotEmpty()) {
                            redo()
                            performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        }
                    }
                    dy >= vertThresh && kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.35f -> {
                        threeFingerSwipeConsumed = true
                        if (strokes.isNotEmpty() || images.isNotEmpty() || texts.isNotEmpty()) {
                            clearCanvas()
                            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        }
                    }
                }
                return true
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                threeFingerSwipeActive = false
                threeFingerSwipeConsumed = false
                return true
            } else if (event.pointerCount >= 3) {
                return true
            }
        }

        if (twoFingerTapCandidate && (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
            val withinTime = (SystemClock.uptimeMillis() - firstFingerDownTimeMs) < 380L
            val wasCleanTap = (action == MotionEvent.ACTION_UP) && withinTime && !isScaling && maxPointerCountInGesture == 2
            twoFingerTapCandidate = false
            if (wasCleanTap) {
                activeStrokes.clear()
                activeEraserPoints.clear()
                cancelHoldCheck()
                if (undoStack.isNotEmpty()) {
                    undo()
                    performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                }
                invalidate()
                return true
            }
        }

        if (!hasStylus && !hasPalm && event.pointerCount >= 2) {
            if (twoFingerTapCandidate && action == MotionEvent.ACTION_MOVE) {
                val moved0 = hypot(event.getX(0) - firstFingerDownX, event.getY(0) - firstFingerDownY)
                val moved1 = hypot(event.getX(1) - secondFingerDownX, event.getY(1) - secondFingerDownY)
                if (moved0 > 28f * density || moved1 > 28f * density) {
                    twoFingerTapCandidate = false
                }
            }
            if (activeStrokes.isNotEmpty() || activeEraserPoints.isNotEmpty()) {
                activeStrokes.clear()
                activeEraserPoints.clear()
                cancelHoldCheck()
                invalidate()
            }
            scaleGestureDetector.onTouchEvent(event)
            if (isScaling) {
                twoFingerTapCandidate = false
            }
            return true
        }

        // 3. Normal drawing / erasing / shapes (supports multi-touch stylus & finger drawing):
        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                onTouchDownListener?.invoke()
                val worldPt = screenToWorld(event.getX(actionIndex), event.getY(actionIndex))
                handlePointerDown(pointerId, worldPt, event, actionIndex)
            }
            MotionEvent.ACTION_MOVE -> {
                handlePointerMove(event)
            }
            MotionEvent.ACTION_POINTER_UP -> {
                handlePointerUp(pointerId)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handleAllPointersUp()
            }
        }

        invalidate()
        return true
    }

    private fun computeResizeAnchor(handle: ImageHandleType, cx: Float, cy: Float, w: Float, h: Float) {
        val halfW = w / 2f
        val halfH = h / 2f
        when (handle) {
            ImageHandleType.TOP_LEFT -> { resizeFixedAnchorX = cx + halfW; resizeFixedAnchorY = cy + halfH }
            ImageHandleType.TOP_RIGHT -> { resizeFixedAnchorX = cx - halfW; resizeFixedAnchorY = cy + halfH }
            ImageHandleType.BOTTOM_LEFT -> { resizeFixedAnchorX = cx + halfW; resizeFixedAnchorY = cy - halfH }
            ImageHandleType.BOTTOM_RIGHT -> { resizeFixedAnchorX = cx - halfW; resizeFixedAnchorY = cy - halfH }
            ImageHandleType.TOP_CENTER -> { resizeFixedAnchorX = cx; resizeFixedAnchorY = cy + halfH }
            ImageHandleType.BOTTOM_CENTER -> { resizeFixedAnchorX = cx; resizeFixedAnchorY = cy - halfH }
            ImageHandleType.LEFT_CENTER -> { resizeFixedAnchorX = cx + halfW; resizeFixedAnchorY = cy }
            ImageHandleType.RIGHT_CENTER -> { resizeFixedAnchorX = cx - halfW; resizeFixedAnchorY = cy }
            else -> {}
        }
    }

    private fun handlePointerDown(pointerId: Int, worldPt: PointF, event: MotionEvent, actionIndex: Int) {
        if (isPalmToEraseEnabled && isPalmContact(event, actionIndex)) {
            val palmRadius = getPalmEraserRadius(event, actionIndex)
            activePalmPointers[pointerId] = palmRadius
            activeEraserPoints[pointerId] = worldPt
            dragSessionRemovedStrokes.clear()
            dragSessionAddedStrokes.clear()
            performErase(worldPt, palmRadius)
            invalidate()
            return
        }

        // -1. Check if user tapped the floating 'Abc' Handwriting-to-Text pill (in screen coords)
        val rawScreenX = event.getX(actionIndex)
        val rawScreenY = event.getY(actionIndex)
        if (!handwritingPillScreenRect.isEmpty && pendingHandwritingCandidateText != null) {
            val tapPad = 14f * resources.displayMetrics.density
            val hitPillRect = RectF(
                handwritingPillScreenRect.left - tapPad,
                handwritingPillScreenRect.top - tapPad,
                handwritingPillScreenRect.right + tapPad,
                handwritingPillScreenRect.bottom + tapPad
            )
            if (hitPillRect.contains(rawScreenX, rawScreenY)) {
                val candidate = pendingHandwritingCandidateText!!
                val cluster = pendingHandwritingStrokes.filter { strokes.contains(it) }
                clearPendingHandwriting()
                if (cluster.isNotEmpty()) {
                    convertHandwritingStrokesToText(cluster, candidate)
                    performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                }
                invalidate()
                return
            }
        }

        val effectiveTool = resolveEffectiveTool(event, actionIndex)

        // 0. Check if user tapped on ACTIVE SELECTION GROUP (handles, inside, or outside)
        if (activeSelectionGroup != null) {
            val grp = activeSelectionGroup!!
            val showToText = isHandwritingToTextEnabled && grp.strokes.any { it.toolType == ToolType.PEN && it.shapeType == ShapeType.NONE }
            val handle = grp.getHandleHit(worldPt.x, worldPt.y, scaleFactor, showToTextAction = showToText)
            if (handle != ImageHandleType.NONE) {
                when (handle) {
                    ImageHandleType.ACTION_DELETE -> {
                        strokes.removeAll(grp.strokes.toSet())
                        images.removeAll(grp.images.toSet())
                        texts.removeAll(grp.texts.toSet())
                        undoStack.add(CanvasAction.RemoveStrokesAndImages(grp.strokes.toList(), grp.images.toList(), grp.texts.toList()))
                        redoStack.clear()
                        activeSelectionGroup = null
                        groupTouchMode = ImageTouchMode.NONE
                        activeHandleType = ImageHandleType.NONE
                        invalidate()
                        return
                    }
                    ImageHandleType.ACTION_COPY -> {
                        val copyOffset = 30f / scaleFactor
                        val newStrokes = grp.strokes.map { val c = it.deepCopy(); c.translate(copyOffset, copyOffset); c }.toMutableList()
                        val newImages = grp.images.map { val c = it.deepCopy(); c.translate(copyOffset, copyOffset); c }.toMutableList()
                        val newTexts = grp.texts.map { it.deepCopy(copyOffset, copyOffset) }.toMutableList()
                        strokes.addAll(newStrokes)
                        images.addAll(newImages)
                        texts.addAll(newTexts)
                        val newGrp = WhiteboardSelectionGroup(newStrokes, newImages, newTexts)
                        newGrp.calculateBounds()
                        activeSelectionGroup = newGrp
                        undoStack.add(CanvasAction.AddStrokesAndImages(newStrokes.toList(), newImages.toList(), newTexts.toList()))
                        redoStack.clear()
                        groupTouchMode = ImageTouchMode.NONE
                        activeHandleType = ImageHandleType.NONE
                        invalidate()
                        return
                    }
                    ImageHandleType.ACTION_TO_TEXT -> {
                        val penStrokes = grp.strokes.filter { it.toolType == ToolType.PEN && it.shapeType == ShapeType.NONE }
                        activeSelectionGroup = null
                        groupTouchMode = ImageTouchMode.NONE
                        activeHandleType = ImageHandleType.NONE
                        if (penStrokes.isNotEmpty()) {
                            HandwritingRecognitionManager.recognizeStrokes(penStrokes) { recognized ->
                                if (!recognized.isNullOrBlank() && penStrokes.all { strokes.contains(it) }) {
                                    convertHandwritingStrokesToText(penStrokes, recognized)
                                } else {
                                }
                                invalidate()
                            }
                        }
                        invalidate()
                        return
                    }
                    ImageHandleType.ROTATION -> {
                        groupTouchMode = ImageTouchMode.DRAG_ROTATE
                        activeHandleType = ImageHandleType.ROTATION
                        initialGroupPos = PointF(grp.x, grp.y)
                        initialGroupRot = grp.rotation
                        initialGroupW = grp.width
                        initialGroupH = grp.height
                        initialGroupStrokes = grp.strokes.map { it.deepCopy() }.toMutableList()
                        initialGroupImages = grp.images.map { it.deepCopy() }.toMutableList()
                        initialGroupTexts = grp.texts.map { it.deepCopy() }.toMutableList()
                        groupDragStartWorld = PointF(worldPt.x, worldPt.y)
                        invalidate()
                        return
                    }
                    else -> {
                        groupTouchMode = ImageTouchMode.DRAG_RESIZE
                        activeHandleType = handle
                        initialGroupPos = PointF(grp.x, grp.y)
                        initialGroupRot = grp.rotation
                        initialGroupW = grp.width
                        initialGroupH = grp.height
                        initialGroupStrokes = grp.strokes.map { it.deepCopy() }.toMutableList()
                        initialGroupImages = grp.images.map { it.deepCopy() }.toMutableList()
                        initialGroupTexts = grp.texts.map { it.deepCopy() }.toMutableList()
                        resizeAspectRatio = initialGroupW / max(1f, initialGroupH)
                        computeResizeAnchor(handle, initialGroupPos.x, initialGroupPos.y, initialGroupW, initialGroupH)
                        invalidate()
                        return
                    }
                }
            } else if (grp.contains(worldPt.x, worldPt.y)) {
                groupTouchMode = ImageTouchMode.DRAG_MOVE
                activeHandleType = ImageHandleType.NONE
                groupDragStartWorld = PointF(worldPt.x, worldPt.y)
                initialGroupPos = PointF(grp.x, grp.y)
                initialGroupRot = grp.rotation
                initialGroupW = grp.width
                initialGroupH = grp.height
                initialGroupStrokes = grp.strokes.map { it.deepCopy() }.toMutableList()
                initialGroupImages = grp.images.map { it.deepCopy() }.toMutableList()
                initialGroupTexts = grp.texts.map { it.deepCopy() }.toMutableList()
                invalidate()
                return
            } else {
                activeSelectionGroup = null
                groupTouchMode = ImageTouchMode.NONE
                activeHandleType = ImageHandleType.NONE
                invalidate()
            }
        }

        // 1A. Check handles on currently SELECTED TEXT
        if (selectedText != null) {
            val txt = selectedText!!
            val handle = txt.getHandleHit(worldPt.x, worldPt.y, scaleFactor)
            if (handle != ImageHandleType.NONE) {
                when (handle) {
                    ImageHandleType.ACTION_DELETE -> {
                        texts.remove(txt)
                        undoStack.add(CanvasAction.RemoveText(txt))
                        redoStack.clear()
                        selectedText = null
                        textTouchMode = ImageTouchMode.NONE
                        activeHandleType = ImageHandleType.NONE
                        invalidate()
                        return
                    }
                    ImageHandleType.ACTION_COPY -> {
                        val copyOffset = 30f / scaleFactor
                        val copy = txt.deepCopy(copyOffset, copyOffset).apply { isSelected = true }
                        txt.isSelected = false
                        texts.add(copy)
                        selectedText = copy
                        undoStack.add(CanvasAction.AddText(copy))
                        redoStack.clear()
                        textTouchMode = ImageTouchMode.NONE
                        activeHandleType = ImageHandleType.NONE
                        invalidate()
                        return
                    }
                    ImageHandleType.ACTION_EDIT -> {
                        onEditTextRequested?.invoke(txt)
                        return
                    }
                    ImageHandleType.ROTATION -> {
                        textTouchMode = ImageTouchMode.DRAG_ROTATE
                        activeHandleType = ImageHandleType.ROTATION
                        initialTextPos = PointF(txt.x, txt.y)
                        initialTextRot = txt.rotation
                        initialTextW = txt.width
                        initialTextH = txt.height
                        initialTextFontSize = txt.fontSize
                        textDragStartWorld = PointF(worldPt.x, worldPt.y)
                        invalidate()
                        return
                    }
                    else -> {
                        textTouchMode = ImageTouchMode.DRAG_RESIZE
                        activeHandleType = handle
                        initialTextPos = PointF(txt.x, txt.y)
                        initialTextRot = txt.rotation
                        initialTextW = txt.width
                        initialTextH = txt.height
                        initialTextFontSize = txt.fontSize
                        resizeAspectRatio = initialTextW / max(1f, initialTextH)
                        computeResizeAnchor(handle, initialTextPos.x, initialTextPos.y, initialTextW, initialTextH)
                        invalidate()
                        return
                    }
                }
            }
        }

        // 1. Check if user tapped any handle or action menu on the SELECTED image
        if (selectedImage != null) {
            val handle = selectedImage!!.getHandleHit(worldPt.x, worldPt.y, scaleFactor)
            if (handle != ImageHandleType.NONE) {
                when (handle) {
                    ImageHandleType.ACTION_LOCK_TOGGLE -> {
                        val img = selectedImage!!
                        img.isLocked = !img.isLocked
                        imageTouchMode = ImageTouchMode.NONE
                        activeHandleType = ImageHandleType.NONE
                        invalidate()
                        return
                    }
                    ImageHandleType.ACTION_DRAW -> {
                        val img = selectedImage!!
                        drawingTargetImage = if (drawingTargetImage == img) null else img
                        imageTouchMode = ImageTouchMode.NONE
                        activeHandleType = ImageHandleType.NONE
                        invalidate()
                        return
                    }
                    ImageHandleType.ACTION_DELETE -> {
                        val img = selectedImage!!
                        drawingTargetImage = null
                        images.remove(img)
                        undoStack.add(CanvasAction.RemoveImage(img))
                        redoStack.clear()
                        selectedImage = null
                        imageTouchMode = ImageTouchMode.NONE
                        activeHandleType = ImageHandleType.NONE
                        invalidate()
                        return
                    }
                    ImageHandleType.ACTION_COPY -> {
                        val img = selectedImage!!
                        drawingTargetImage = null
                        val copyOffset = 30f / scaleFactor
                        val copy = img.deepCopy().apply {
                            x = img.x + copyOffset
                            y = img.y + copyOffset
                            isSelected = true
                        }
                        img.isSelected = false
                        images.add(copy)
                        selectedImage = copy
                        undoStack.add(CanvasAction.AddImage(copy))
                        redoStack.clear()
                        imageTouchMode = ImageTouchMode.NONE
                        activeHandleType = ImageHandleType.NONE
                        invalidate()
                        return
                    }
                    ImageHandleType.ROTATION -> {
                        imageTouchMode = ImageTouchMode.DRAG_ROTATE
                        activeHandleType = ImageHandleType.ROTATION
                        initialImagePos = PointF(selectedImage!!.x, selectedImage!!.y)
                        initialImageRot = selectedImage!!.rotation
                        initialImageW = selectedImage!!.width
                        initialImageH = selectedImage!!.height
                        initialImageCrop = RectF(selectedImage!!.srcCropRect)
                        imageDragStartWorld = PointF(worldPt.x, worldPt.y)
                        invalidate()
                        return
                    }
                    else -> {
                        // One of the 8 resize handles (4 corners = scale, 4 middle dots = crop)
                        imageTouchMode = ImageTouchMode.DRAG_RESIZE
                        activeHandleType = handle
                        initialImagePos = PointF(selectedImage!!.x, selectedImage!!.y)
                        initialImageRot = selectedImage!!.rotation
                        initialImageW = selectedImage!!.width
                        initialImageH = selectedImage!!.height
                        initialImageCrop = RectF(selectedImage!!.srcCropRect)
                        resizeAspectRatio = initialImageW / max(1f, initialImageH)
                        computeResizeAnchor(handle, initialImagePos.x, initialImagePos.y, initialImageW, initialImageH)
                        invalidate()
                        return
                    }
                }
            }
        }

        // If in Draw-on-Image mode, only allow bottom toolbar tools inside drawingTargetImage
        val activeDrawImg = drawingTargetImage
        if (activeDrawImg != null) {
            if (!activeDrawImg.contains(worldPt.x, worldPt.y)) {
                return
            }
            // Fall through directly to active tool below (do not drag/move image)
        } else {
            // 2. Did user tap inside a text or image item? (Skip selection grab when explicitly drawing a Shape/Connector)
        val allowObjectSelect = effectiveTool != ToolType.SHAPE
        val hitText = if (allowObjectSelect && effectiveTool != ToolType.LASSO_SELECT) texts.lastOrNull { it.contains(worldPt.x, worldPt.y) } else null
        if (hitText != null) {
            selectTextAndBringToFront(hitText)
            imageTouchMode = ImageTouchMode.NONE
            val nowMs = SystemClock.uptimeMillis()
            if (lastTappedTextId == hitText.id && (nowMs - lastTextTapTimeMs) < 350L) {
                lastTappedTextId = null
                textTouchMode = ImageTouchMode.NONE
                onEditTextRequested?.invoke(hitText)
                invalidate()
                return
            }
            lastTappedTextId = hitText.id
            lastTextTapTimeMs = nowMs

            textTouchMode = ImageTouchMode.DRAG_MOVE
            activeHandleType = ImageHandleType.NONE
            textDragStartWorld = PointF(worldPt.x, worldPt.y)
            initialTextPos = PointF(hitText.x, hitText.y)
            initialTextRot = hitText.rotation
            initialTextW = hitText.width
            initialTextH = hitText.height
            initialTextFontSize = hitText.fontSize
            invalidate()
            return
        }

        // 2B. Did user tap inside an image/document?
        // If NOT already selected, require click-and-hold (300ms) to select so single tap/drag draws/annotates directly on top!
        val hitImg = if (allowObjectSelect && effectiveTool != ToolType.LASSO_SELECT) images.lastOrNull { it.contains(worldPt.x, worldPt.y) } else null
        if (activeDrawImg == null && hitImg != null && selectedImage == hitImg) {
            selectImageAndBringToFront(hitImg)
            textTouchMode = ImageTouchMode.NONE
            imageTouchMode = if (hitImg.isLocked) ImageTouchMode.NONE else ImageTouchMode.DRAG_MOVE
            activeHandleType = ImageHandleType.NONE
            imageDragStartWorld = PointF(worldPt.x, worldPt.y)
            initialImagePos = PointF(hitImg.x, hitImg.y)
            initialImageRot = hitImg.rotation
            initialImageW = hitImg.width
            initialImageH = hitImg.height
            initialImageCrop = RectF(hitImg.srcCropRect)
            invalidate()
            return
        }

        // If already-selected Text/Image was tapped inside (even under Lasso), drag-move it instead of restarting lasso
        if (selectedText != null && selectedText!!.contains(worldPt.x, worldPt.y)) {
            textTouchMode = ImageTouchMode.DRAG_MOVE
            activeHandleType = ImageHandleType.NONE
            textDragStartWorld = PointF(worldPt.x, worldPt.y)
            initialTextPos = PointF(selectedText!!.x, selectedText!!.y)
            initialTextRot = selectedText!!.rotation
            initialTextW = selectedText!!.width
            initialTextH = selectedText!!.height
            initialTextFontSize = selectedText!!.fontSize
            invalidate()
            return
        }
        if (activeDrawImg == null && selectedImage != null && selectedImage!!.contains(worldPt.x, worldPt.y)) {
            imageTouchMode = if (selectedImage!!.isLocked) ImageTouchMode.NONE else ImageTouchMode.DRAG_MOVE
            activeHandleType = ImageHandleType.NONE
            imageDragStartWorld = PointF(worldPt.x, worldPt.y)
            initialImagePos = PointF(selectedImage!!.x, selectedImage!!.y)
            initialImageRot = selectedImage!!.rotation
            initialImageW = selectedImage!!.width
            initialImageH = selectedImage!!.height
            initialImageCrop = RectF(selectedImage!!.srcCropRect)
            invalidate()
            return
        }

        // Start Lasso if Lasso tool is active (tap-to-select handled on UP if tiny drag)
        if (effectiveTool == ToolType.LASSO_SELECT) {
            selectedImage?.isSelected = false
            selectedImage = null
            selectedText?.isSelected = false
            selectedText = null
            selectionLassoPoints.clear()
            selectionLassoPoints.add(worldPt)
            isSelectingLasso = true
            invalidate()
            return
        } else {
            // Tapped on empty canvas or unselected image with drawing tool -> deselect previous selection
            var deselected = false
            if (selectedImage != null) {
                selectedImage?.isSelected = false
                selectedImage = null
                imageTouchMode = ImageTouchMode.NONE
                deselected = true
            }
            if (selectedText != null) {
                selectedText?.isSelected = false
                selectedText = null
                textTouchMode = ImageTouchMode.NONE
                deselected = true
            }
            if (deselected) {
                activeHandleType = ImageHandleType.NONE
                invalidate()
            }
            if (hitImg != null) {
                armImageSelectHold(pointerId, hitImg, rawScreenX, rawScreenY)
            } else {
                cancelImageSelectHold()
            }
        }
        }

        when (effectiveTool) {
            ToolType.PEN -> {
                val stroke = DrawingStroke(
                    color = toolState.color,
                    strokeWidth = toolState.strokeWidth,
                    toolType = ToolType.PEN,
                    penStyle = toolState.penStyle
                )
                stroke.points.add(DrawingPoint(worldPt.x, worldPt.y))
                activeStrokes[pointerId] = stroke
                if (activeStrokes.size == 1 && (isCircleToSelectEnabled || isShapeRecognitionEnabled) && toolState.penStyle == PenStyle.NORMAL) {
                    armHoldCheck(pointerId, event.getX(actionIndex), event.getY(actionIndex))
                } else {
                    cancelHoldCheck()
                }
            }
            ToolType.HIGHLIGHTER -> {
                val stroke = DrawingStroke(
                    color = toolState.highlighterColor,
                    strokeWidth = toolState.highlighterWidth,
                    toolType = ToolType.HIGHLIGHTER,
                    penStyle = toolState.highlighterStyle
                )
                stroke.points.add(DrawingPoint(worldPt.x, worldPt.y))
                activeStrokes[pointerId] = stroke
            }
            ToolType.LASER_PEN -> {
                activeLaserPoints.add(LaserPoint(worldPt.x, worldPt.y))
                postInvalidateOnAnimation()
            }
            ToolType.SHAPE -> {
                val fillCol = if (toolState.shapeFilled) {
                    if (toolState.shapeFillColor != Color.TRANSPARENT) {
                        toolState.shapeFillColor
                    } else {
                        Color.argb(90, Color.red(toolState.color), Color.green(toolState.color), Color.blue(toolState.color))
                    }
                } else Color.TRANSPARENT
                val stroke = DrawingStroke(
                    color = toolState.color,
                    strokeWidth = toolState.strokeWidth,
                    toolType = ToolType.SHAPE,
                    penStyle = toolState.penStyle,
                    shapeType = toolState.shapeType,
                    customShapeId = toolState.customShapeId,
                    startPoint = DrawingPoint(worldPt.x, worldPt.y),
                    endPoint = DrawingPoint(worldPt.x, worldPt.y),
                    isFilled = toolState.shapeFilled,
                    fillColor = fillCol
                )
                activeStrokes[pointerId] = stroke
            }
            ToolType.ERASER_STROKE, ToolType.ERASER_AREA -> {
                if (toolState.eraserMode == EraserMode.SELECTION) {
                    selectionLassoPoints.clear()
                    selectionLassoPoints.add(worldPt)
                    isSelectingLasso = true
                    invalidate()
                } else {
                    activeEraserPoints[pointerId] = worldPt
                    dragSessionRemovedStrokes.clear()
                    dragSessionAddedStrokes.clear()
                    performErase(worldPt, toolState.eraserRadius)
                }
            }
            ToolType.PAN_ZOOM -> {}
            ToolType.LASSO_SELECT -> {}
        }
    }

    private data class ResizedBox(val centerX: Float, val centerY: Float, val width: Float, val height: Float)

    private fun snapCompassAngle(currentPt: PointF, cx: Float, cy: Float): Float {
        val angleRad = atan2((currentPt.y - cy).toDouble(), (currentPt.x - cx).toDouble())
        var rot = Math.toDegrees(angleRad).toFloat() + 90f
        while (rot < 0f) rot += 360f
        rot %= 360f
        return when {
            rot < 3.5f || rot > 356.5f -> 0f
            kotlin.math.abs(rot - 90f) < 3.5f -> 90f
            kotlin.math.abs(rot - 180f) < 3.5f -> 180f
            kotlin.math.abs(rot - 270f) < 3.5f -> 270f
            else -> rot
        }
    }

    private fun computeResizedBox(
        handle: ImageHandleType,
        currentPt: PointF,
        initPos: PointF,
        initW: Float,
        initH: Float,
        initRot: Float,
        aspect: Float,
        maxSize: Float,
        freeEdges: Boolean = true
    ): ResizedBox {
        val localCur = WhiteboardImage.unrotatePoint(currentPt.x, currentPt.y, initPos.x, initPos.y, -initRot)
        var newW = initW
        var newH = initH
        var newLocalCenterX = initPos.x
        var newLocalCenterY = initPos.y

        when (handle) {
            ImageHandleType.BOTTOM_RIGHT -> {
                val scale = max(0.1f, (((localCur.x - resizeFixedAnchorX) / initW) + ((localCur.y - resizeFixedAnchorY) / initH)) / 2f)
                newW = (initW * scale).coerceIn(60f, maxSize)
                newH = newW / aspect
                newLocalCenterX = resizeFixedAnchorX + newW / 2f
                newLocalCenterY = resizeFixedAnchorY + newH / 2f
            }
            ImageHandleType.TOP_LEFT -> {
                val scale = max(0.1f, (((resizeFixedAnchorX - localCur.x) / initW) + ((resizeFixedAnchorY - localCur.y) / initH)) / 2f)
                newW = (initW * scale).coerceIn(60f, maxSize)
                newH = newW / aspect
                newLocalCenterX = resizeFixedAnchorX - newW / 2f
                newLocalCenterY = resizeFixedAnchorY - newH / 2f
            }
            ImageHandleType.TOP_RIGHT -> {
                val scale = max(0.1f, (((localCur.x - resizeFixedAnchorX) / initW) + ((resizeFixedAnchorY - localCur.y) / initH)) / 2f)
                newW = (initW * scale).coerceIn(60f, maxSize)
                newH = newW / aspect
                newLocalCenterX = resizeFixedAnchorX + newW / 2f
                newLocalCenterY = resizeFixedAnchorY - newH / 2f
            }
            ImageHandleType.BOTTOM_LEFT -> {
                val scale = max(0.1f, (((resizeFixedAnchorX - localCur.x) / initW) + ((localCur.y - resizeFixedAnchorY) / initH)) / 2f)
                newW = (initW * scale).coerceIn(60f, maxSize)
                newH = newW / aspect
                newLocalCenterX = resizeFixedAnchorX - newW / 2f
                newLocalCenterY = resizeFixedAnchorY + newH / 2f
            }
            ImageHandleType.RIGHT_CENTER -> {
                val scale = (localCur.x - resizeFixedAnchorX).coerceAtLeast(60f) / initW
                newW = (initW * scale).coerceIn(60f, maxSize)
                newH = if (freeEdges) initH else newW / aspect
                newLocalCenterX = resizeFixedAnchorX + newW / 2f
                newLocalCenterY = resizeFixedAnchorY
            }
            ImageHandleType.LEFT_CENTER -> {
                val scale = (resizeFixedAnchorX - localCur.x).coerceAtLeast(60f) / initW
                newW = (initW * scale).coerceIn(60f, maxSize)
                newH = if (freeEdges) initH else newW / aspect
                newLocalCenterX = resizeFixedAnchorX - newW / 2f
                newLocalCenterY = resizeFixedAnchorY
            }
            ImageHandleType.BOTTOM_CENTER -> {
                val scale = (localCur.y - resizeFixedAnchorY).coerceAtLeast(36f) / initH
                newH = (initH * scale).coerceIn(if (freeEdges) 36f else 60f, maxSize)
                newW = if (freeEdges) initW else newH * aspect
                newLocalCenterX = resizeFixedAnchorX
                newLocalCenterY = resizeFixedAnchorY + newH / 2f
            }
            ImageHandleType.TOP_CENTER -> {
                val scale = (resizeFixedAnchorY - localCur.y).coerceAtLeast(36f) / initH
                newH = (initH * scale).coerceIn(if (freeEdges) 36f else 60f, maxSize)
                newW = if (freeEdges) initW else newH * aspect
                newLocalCenterX = resizeFixedAnchorX
                newLocalCenterY = resizeFixedAnchorY - newH / 2f
            }
            else -> {}
        }

        val worldCenter = WhiteboardImage.unrotatePoint(newLocalCenterX, newLocalCenterY, initPos.x, initPos.y, initRot)
        return ResizedBox(worldCenter.x, worldCenter.y, newW, newH)
    }

    private fun handlePointerMove(event: MotionEvent) {
        if (groupTouchMode == ImageTouchMode.DRAG_MOVE && activeSelectionGroup != null) {
            val currentPt = screenToWorld(event.x, event.y)
            val dx = currentPt.x - groupDragStartWorld.x
            val dy = currentPt.y - groupDragStartWorld.y
            activeSelectionGroup!!.x = initialGroupPos.x + dx
            activeSelectionGroup!!.y = initialGroupPos.y + dy

            for (i in activeSelectionGroup!!.strokes.indices) {
                val target = activeSelectionGroup!!.strokes[i]
                val orig = initialGroupStrokes[i]
                target.restoreFrom(orig)
                target.translate(dx, dy)
            }
            for (i in activeSelectionGroup!!.images.indices) {
                val target = activeSelectionGroup!!.images[i]
                val orig = initialGroupImages[i]
                target.x = orig.x + dx
                target.y = orig.y + dy
            }
            for (i in activeSelectionGroup!!.texts.indices) {
                val target = activeSelectionGroup!!.texts[i]
                val orig = initialGroupTexts[i]
                target.x = orig.x + dx
                target.y = orig.y + dy
            }
            updateGroupBoundConnectors(activeSelectionGroup!!)
            invalidate()
            return
        } else if (groupTouchMode == ImageTouchMode.DRAG_ROTATE && activeSelectionGroup != null) {
            val currentPt = screenToWorld(event.x, event.y)
            val rot = snapCompassAngle(currentPt, initialGroupPos.x, initialGroupPos.y)
            val deltaRot = rot - initialGroupRot
            activeSelectionGroup!!.rotation = rot

            for (i in activeSelectionGroup!!.strokes.indices) {
                val target = activeSelectionGroup!!.strokes[i]
                val orig = initialGroupStrokes[i]
                target.restoreFrom(orig)
                target.rotate(deltaRot, initialGroupPos.x, initialGroupPos.y)
            }
            for (i in activeSelectionGroup!!.images.indices) {
                val target = activeSelectionGroup!!.images[i]
                val orig = initialGroupImages[i]
                target.x = orig.x
                target.y = orig.y
                target.rotation = orig.rotation
                target.rotateAround(deltaRot, initialGroupPos.x, initialGroupPos.y)
            }
            for (i in activeSelectionGroup!!.texts.indices) {
                val target = activeSelectionGroup!!.texts[i]
                val orig = initialGroupTexts[i]
                target.x = orig.x
                target.y = orig.y
                target.rotation = orig.rotation
                target.rotateAround(deltaRot, initialGroupPos.x, initialGroupPos.y)
            }
            updateGroupBoundConnectors(activeSelectionGroup!!)
            invalidate()
            return
        } else if (groupTouchMode == ImageTouchMode.DRAG_RESIZE && activeSelectionGroup != null) {
            val currentPt = screenToWorld(event.x, event.y)
            val resized = computeResizedBox(
                activeHandleType, currentPt, initialGroupPos,
                initialGroupW, initialGroupH, initialGroupRot, resizeAspectRatio, 6000f
            )
            val scaleFactorW = resized.width / initialGroupW
            val scaleFactorH = resized.height / initialGroupH
            val worldAnchor = WhiteboardImage.unrotatePoint(resizeFixedAnchorX, resizeFixedAnchorY, initialGroupPos.x, initialGroupPos.y, initialGroupRot)

            activeSelectionGroup!!.width = resized.width
            activeSelectionGroup!!.height = resized.height
            activeSelectionGroup!!.x = resized.centerX
            activeSelectionGroup!!.y = resized.centerY

            for (i in activeSelectionGroup!!.strokes.indices) {
                val target = activeSelectionGroup!!.strokes[i]
                val orig = initialGroupStrokes[i]
                target.restoreFrom(orig)
                target.scale(scaleFactorW, scaleFactorH, worldAnchor.x, worldAnchor.y)
            }
            for (i in activeSelectionGroup!!.images.indices) {
                val target = activeSelectionGroup!!.images[i]
                val orig = initialGroupImages[i]
                target.x = orig.x
                target.y = orig.y
                target.width = orig.width
                target.height = orig.height
                target.scale(scaleFactorW, scaleFactorH, worldAnchor.x, worldAnchor.y)
            }
            for (i in activeSelectionGroup!!.texts.indices) {
                val target = activeSelectionGroup!!.texts[i]
                val orig = initialGroupTexts[i]
                target.x = orig.x
                target.y = orig.y
                target.width = orig.width
                target.height = orig.height
                target.fontSize = orig.fontSize
                target.scale(scaleFactorW, scaleFactorH, worldAnchor.x, worldAnchor.y)
            }
            updateGroupBoundConnectors(activeSelectionGroup!!)
            invalidate()
            return
        }

        if (textTouchMode == ImageTouchMode.DRAG_MOVE && selectedText != null) {
            val currentPt = screenToWorld(event.x, event.y)
            selectedText?.x = initialTextPos.x + (currentPt.x - textDragStartWorld.x)
            selectedText?.y = initialTextPos.y + (currentPt.y - textDragStartWorld.y)
            ConnectorHelper.updateConnectorsForTarget(selectedText!!.id, selectedText!!.getDstRect(), strokes)
            invalidate()
            return
        } else if (textTouchMode == ImageTouchMode.DRAG_ROTATE && selectedText != null) {
            val currentPt = screenToWorld(event.x, event.y)
            selectedText!!.rotation = snapCompassAngle(currentPt, selectedText!!.x, selectedText!!.y)
            invalidate()
            return
        } else if (textTouchMode == ImageTouchMode.DRAG_RESIZE && selectedText != null) {
            val currentPt = screenToWorld(event.x, event.y)
            val resized = computeResizedBox(
                activeHandleType, currentPt, initialTextPos,
                initialTextW, initialTextH, initialTextRot, resizeAspectRatio, 4000f, freeEdges = true
            )
            if (activeHandleType.isMiddleEdge()) {
                selectedText!!.width = resized.width
                selectedText!!.fontSize = initialTextFontSize
                selectedText!!.height = if (activeHandleType == ImageHandleType.LEFT_CENTER || activeHandleType == ImageHandleType.RIGHT_CENTER) {
                    val paint = WhiteboardText.buildTextPaint(selectedText!!.fontSize, selectedText!!.color)
                    val layout = WhiteboardText.buildStaticLayout(selectedText!!.text, paint, resized.width)
                    max(initialTextFontSize * 1.4f, layout.height.toFloat() + 16f)
                } else {
                    resized.height
                }
                selectedText!!.x = resized.centerX
                selectedText!!.y = resized.centerY
            } else {
                val scaleFactorAvg = ((resized.width / initialTextW) + (resized.height / initialTextH)) / 2f
                selectedText!!.width = resized.width
                selectedText!!.height = resized.height
                selectedText!!.x = resized.centerX
                selectedText!!.y = resized.centerY
                selectedText!!.fontSize = (initialTextFontSize * scaleFactorAvg).coerceIn(14f, 220f)
            }
            ConnectorHelper.updateConnectorsForTarget(selectedText!!.id, selectedText!!.getDstRect(), strokes)
            invalidate()
            return
        }

        if (imageTouchMode == ImageTouchMode.DRAG_MOVE && selectedImage != null) {
            val currentPt = screenToWorld(event.x, event.y)
            selectedImage?.x = initialImagePos.x + (currentPt.x - imageDragStartWorld.x)
            selectedImage?.y = initialImagePos.y + (currentPt.y - imageDragStartWorld.y)
            ConnectorHelper.updateConnectorsForTarget(selectedImage!!.id, selectedImage!!.getDstRect(), strokes)
            invalidate()
            return
        } else if (imageTouchMode == ImageTouchMode.DRAG_ROTATE && selectedImage != null) {
            val currentPt = screenToWorld(event.x, event.y)
            selectedImage!!.rotation = snapCompassAngle(currentPt, selectedImage!!.x, selectedImage!!.y)
            invalidate()
            return
        } else if (imageTouchMode == ImageTouchMode.DRAG_RESIZE && selectedImage != null) {
            val currentPt = screenToWorld(event.x, event.y)
            if (activeHandleType.isMiddleEdge()) {
                val cropped = WhiteboardImage.computeMiddleEdgeCrop(
                    handle = activeHandleType,
                    currentWorldX = currentPt.x,
                    currentWorldY = currentPt.y,
                    initCenterX = initialImagePos.x,
                    initCenterY = initialImagePos.y,
                    initW = initialImageW,
                    initH = initialImageH,
                    initRot = initialImageRot,
                    initCrop = initialImageCrop,
                    anchorX = resizeFixedAnchorX,
                    anchorY = resizeFixedAnchorY
                )
                selectedImage!!.width = cropped.width
                selectedImage!!.height = cropped.height
                selectedImage!!.x = cropped.centerX
                selectedImage!!.y = cropped.centerY
                selectedImage!!.srcCropRect.set(cropped.cropRect)
            } else {
                val resized = computeResizedBox(
                    activeHandleType, currentPt, initialImagePos,
                    initialImageW, initialImageH, initialImageRot, resizeAspectRatio, 4000f, freeEdges = false
                )
                selectedImage!!.width = resized.width
                selectedImage!!.height = resized.height
                selectedImage!!.x = resized.centerX
                selectedImage!!.y = resized.centerY
            }
            ConnectorHelper.updateConnectorsForTarget(selectedImage!!.id, selectedImage!!.getDstRect(), strokes)
            invalidate()
            return
        }

        if (toolState.toolType == ToolType.LASER_PEN) {
            for (i in 0 until event.pointerCount) {
                for (h in 0 until event.historySize) {
                    val histPt = screenToWorld(event.getHistoricalX(i, h), event.getHistoricalY(i, h))
                    activeLaserPoints.add(LaserPoint(histPt.x, histPt.y))
                }
                val currentPt = screenToWorld(event.getX(i), event.getY(i))
                activeLaserPoints.add(LaserPoint(currentPt.x, currentPt.y))
            }
            postInvalidateOnAnimation()
            return
        }

        if (isSelectingLasso) {
            if (!isSmartLassoFromHold) {
                for (i in 0 until event.pointerCount) {
                    for (h in 0 until event.historySize) {
                        val histPt = screenToWorld(event.getHistoricalX(i, h), event.getHistoricalY(i, h))
                        selectionLassoPoints.add(histPt)
                    }
                    val currentPt = screenToWorld(event.getX(i), event.getY(i))
                    selectionLassoPoints.add(currentPt)
                }
                invalidate()
            }
            return
        }

        for (i in 0 until event.pointerCount) {
            val pId = event.getPointerId(i)

            if (pId == pendingImageHoldPointerId && pendingImageSelectHold != null) {
                val holdMoveTol = 14f * resources.displayMetrics.density
                if (hypot(event.getX(i) - pendingImageHoldScreenX, event.getY(i) - pendingImageHoldScreenY) > holdMoveTol) {
                    cancelImageSelectHold()
                }
            }

            // Dynamic palm detection during stroke motion
            if (isPalmToEraseEnabled && isPalmContact(event, i)) {
                val stroke = activeStrokes.remove(pId)
                if (pId == holdPointerId) cancelHoldCheck()
                if (stroke != null) {
                    invalidate()
                }
                val palmRadius = getPalmEraserRadius(event, i)
                activePalmPointers[pId] = palmRadius
                for (h in 0 until event.historySize) {
                    val histPt = screenToWorld(event.getHistoricalX(i, h), event.getHistoricalY(i, h))
                    performErase(histPt, palmRadius)
                }
                val currentPt = screenToWorld(event.getX(i), event.getY(i))
                activeEraserPoints[pId] = currentPt
                performErase(currentPt, palmRadius)
                continue
            }

            val stroke = activeStrokes[pId]

            if (stroke != null) {
                val minPointSpacing = if (isSmoothInkEnabled) (2.5f / scaleFactor) else 0f
                fun appendStrokePoint(rawPt: PointF) {
                    val pt = drawingTargetImage?.let { clampWorldPointToImage(it, rawPt) } ?: rawPt
                    if (stroke.toolType == ToolType.SHAPE) {
                        if (pId == snappedShapePointerId) {
                            if (stroke.shapeType == ShapeType.LINE || stroke.shapeType == ShapeType.ARROW) {
                                stroke.startPoint?.let { sp ->
                                    stroke.endPoint = ShapeRecognizer.snapLineEndpoint(sp, DrawingPoint(pt.x, pt.y))
                                    stroke.invalidateCache()
                                }
                            }
                        } else {
                            stroke.endPoint = DrawingPoint(pt.x, pt.y)
                            stroke.invalidateCache()
                        }
                    } else {
                        val pts = stroke.points
                        if (minPointSpacing <= 0f || pts.isEmpty() ||
                            hypot(pt.x - pts.last().x, pt.y - pts.last().y) >= minPointSpacing
                        ) {
                            pts.add(DrawingPoint(pt.x, pt.y))
                            stroke.invalidateCache()
                        }
                    }
                }

                // Historical batch sampling for ultra-smooth lines
                for (h in 0 until event.historySize) {
                    val histPt = screenToWorld(event.getHistoricalX(i, h), event.getHistoricalY(i, h))
                    appendStrokePoint(histPt)
                }

                val screenX = event.getX(i)
                val screenY = event.getY(i)
                val currentPt = screenToWorld(screenX, screenY)
                appendStrokePoint(currentPt)

                // Check stylus hold timer reset if moved past jitter tolerance
                if (pId == holdPointerId && activeStrokes.size == 1) {
                    val holdMoveTolerance = 14f * resources.displayMetrics.density
                    if (hypot(screenX - holdOriginScreenX, screenY - holdOriginScreenY) > holdMoveTolerance) {
                        armHoldCheck(pId, screenX, screenY)
                    }
                }
            } else if (activeEraserPoints.containsKey(pId)) {
                val isPalm = activePalmPointers.containsKey(pId)
                val eraseRadius = if (isPalm) (activePalmPointers[pId] ?: (55f * resources.displayMetrics.density / scaleFactor)) else toolState.eraserRadius
                for (h in 0 until event.historySize) {
                    val histPt = screenToWorld(event.getHistoricalX(i, h), event.getHistoricalY(i, h))
                    performErase(histPt, eraseRadius)
                }
                val currentPt = screenToWorld(event.getX(i), event.getY(i))
                activeEraserPoints[pId] = currentPt
                performErase(currentPt, eraseRadius)
            }
        }
    }

    private fun handlePointerUp(pointerId: Int) {
        if (pointerId == holdPointerId) cancelHoldCheck()
        if (pointerId == pendingImageHoldPointerId) cancelImageSelectHold()
        if (pointerId == snappedShapePointerId) snappedShapePointerId = -1
        finalizeStroke(pointerId)
        activePalmPointers.remove(pointerId)
        activeEraserPoints.remove(pointerId)
        if (isSelectingLasso) {
            if (toolState.toolType == ToolType.LASSO_SELECT || isSmartLassoFromHold) {
                isSmartLassoFromHold = false
                finalizeLassoSelectionGroup()
            } else if (toolState.eraserMode == EraserMode.SELECTION) {
                finalizeSelectionLasso()
            }
        } else if (activeEraserPoints.isEmpty()) {
            finalizeDragEraserSession()
        }
    }

    private fun handleAllPointersUp() {
        cancelHoldCheck()
        cancelImageSelectHold()
        snappedShapePointerId = -1
        for (pId in activeStrokes.keys.toList()) {
            finalizeStroke(pId)
        }
        if (isSelectingLasso) {
            if (toolState.toolType == ToolType.LASSO_SELECT || isSmartLassoFromHold) {
                isSmartLassoFromHold = false
                finalizeLassoSelectionGroup()
            } else if (toolState.eraserMode == EraserMode.SELECTION) {
                finalizeSelectionLasso()
            }
        } else {
            finalizeDragEraserSession()
        }
        activePalmPointers.clear()
        activeEraserPoints.clear()

        // Handle transform undo recording for activeSelectionGroup
        if (activeSelectionGroup != null && (groupTouchMode == ImageTouchMode.DRAG_MOVE || groupTouchMode == ImageTouchMode.DRAG_RESIZE || groupTouchMode == ImageTouchMode.DRAG_ROTATE)) {
            val grp = activeSelectionGroup!!
            if (initialGroupPos.x != grp.x || initialGroupPos.y != grp.y || initialGroupW != grp.width || initialGroupH != grp.height || initialGroupRot != grp.rotation) {
                val oldStrokesPairs = grp.strokes.zip(initialGroupStrokes).map { (target, orig) -> Pair(target, orig.deepCopy()) }
                val newStrokesPairs = grp.strokes.map { Pair(it, it.deepCopy()) }
                val oldImagesStates = grp.images.zip(initialGroupImages).map { (target, orig) ->
                    ImageTransformState(target, orig.x, orig.y, orig.width, orig.height, orig.rotation, RectF(orig.srcCropRect))
                }
                val newImagesStates = grp.images.map {
                    ImageTransformState(it, it.x, it.y, it.width, it.height, it.rotation, RectF(it.srcCropRect))
                }
                val oldTextsStates = grp.texts.zip(initialGroupTexts).map { (target, orig) -> TextTransformState(target, orig.text, orig.x, orig.y, orig.width, orig.height, orig.fontSize, orig.rotation) }
                val newTextsStates = grp.texts.map { TextTransformState(it, it.text, it.x, it.y, it.width, it.height, it.fontSize, it.rotation) }
                undoStack.add(CanvasAction.TransformGroup(oldStrokesPairs, newStrokesPairs, oldImagesStates, newImagesStates, oldTextsStates, newTextsStates))
                redoStack.clear()
            }
        }
        groupTouchMode = ImageTouchMode.NONE

        // Handle transform undo recording for selectedText
        if (selectedText != null && (textTouchMode == ImageTouchMode.DRAG_MOVE || textTouchMode == ImageTouchMode.DRAG_RESIZE || textTouchMode == ImageTouchMode.DRAG_ROTATE)) {
            val txt = selectedText!!
            if (initialTextPos.x != txt.x || initialTextPos.y != txt.y || initialTextW != txt.width || initialTextH != txt.height || initialTextRot != txt.rotation || initialTextFontSize != txt.fontSize) {
                undoStack.add(CanvasAction.TransformText(
                    txt,
                    initialTextPos.x, initialTextPos.y, initialTextW, initialTextH, initialTextFontSize, initialTextRot,
                    txt.x, txt.y, txt.width, txt.height, txt.fontSize, txt.rotation
                ))
                redoStack.clear()
            }
        }
        textTouchMode = ImageTouchMode.NONE

        // Handle transform undo recording for selectedImage
        if (selectedImage != null && (imageTouchMode == ImageTouchMode.DRAG_MOVE || imageTouchMode == ImageTouchMode.DRAG_RESIZE || imageTouchMode == ImageTouchMode.DRAG_ROTATE)) {
            val img = selectedImage!!
            if (initialImagePos.x != img.x || initialImagePos.y != img.y || initialImageW != img.width || initialImageH != img.height || initialImageRot != img.rotation || initialImageCrop != img.srcCropRect) {
                undoStack.add(CanvasAction.TransformImage(
                    img,
                    initialImagePos.x, initialImagePos.y, initialImageW, initialImageH, initialImageRot,
                    img.x, img.y, img.width, img.height, img.rotation,
                    RectF(initialImageCrop), RectF(img.srcCropRect)
                ))
                redoStack.clear()
            }
        }

        imageTouchMode = ImageTouchMode.NONE
        activeHandleType = ImageHandleType.NONE
    }

    private fun armHoldCheck(pointerId: Int, screenX: Float, screenY: Float) {
        holdHandler.removeCallbacks(holdCheckRunnable)
        holdPointerId = pointerId
        holdOriginScreenX = screenX
        holdOriginScreenY = screenY
        holdHandler.postDelayed(holdCheckRunnable, 400L)
    }

    private fun cancelHoldCheck() {
        holdHandler.removeCallbacks(holdCheckRunnable)
        holdPointerId = -1
    }

    private fun armImageSelectHold(pointerId: Int, image: WhiteboardImage, screenX: Float, screenY: Float) {
        imageSelectHoldHandler.removeCallbacks(imageSelectHoldRunnable)
        pendingImageSelectHold = image
        pendingImageHoldPointerId = pointerId
        pendingImageHoldScreenX = screenX
        pendingImageHoldScreenY = screenY
        imageSelectHoldHandler.postDelayed(imageSelectHoldRunnable, 300L)
    }

    private fun cancelImageSelectHold() {
        imageSelectHoldHandler.removeCallbacks(imageSelectHoldRunnable)
        pendingImageSelectHold = null
        pendingImageHoldPointerId = -1
    }

    private fun onImageSelectHoldTriggered() {
        val img = pendingImageSelectHold ?: return
        val pId = pendingImageHoldPointerId
        if (!images.contains(img) || pId == -1) {
            cancelImageSelectHold()
            return
        }
        val worldPt = screenToWorld(pendingImageHoldScreenX, pendingImageHoldScreenY)
        activeStrokes.remove(pId)
        activeEraserPoints.remove(pId)
        dragSessionRemovedStrokes.clear()
        dragSessionAddedStrokes.clear()
        cancelHoldCheck()
        cancelImageSelectHold()

        selectImageAndBringToFront(img)
        imageTouchMode = if (img.isLocked) ImageTouchMode.NONE else ImageTouchMode.DRAG_MOVE
        activeHandleType = ImageHandleType.NONE
        imageDragStartWorld = PointF(worldPt.x, worldPt.y)
        initialImagePos = PointF(img.x, img.y)
        initialImageRot = img.rotation
        initialImageW = img.width
        initialImageH = img.height
        initialImageCrop = RectF(img.srcCropRect)
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        invalidate()
    }

    private fun onStylusHoldTriggered() {
        val pId = holdPointerId
        if (pId == -1 || activeStrokes.size != 1) return
        val stroke = activeStrokes[pId] ?: return
        if (stroke.toolType != ToolType.PEN || stroke.penStyle != PenStyle.NORMAL) return

        // 1. Circle-to-Select (Smart Context + Hold): Closed loop enclosing >= 1 existing item
        if (isCircleToSelectEnabled && StylusGestureDetector.isClosedLassoLoop(stroke, scaleFactor)) {
            val polygon = stroke.points.map { PointF(it.x, it.y) }
            val (foundStrokes, foundImages) = StylusGestureDetector.findEnclosedContent(polygon, strokes, images)
            val foundTexts = StylusGestureDetector.findEnclosedTexts(polygon, texts)
            if (foundStrokes.isNotEmpty() || foundImages.isNotEmpty() || foundTexts.isNotEmpty()) {
                activeStrokes.remove(pId)
                cancelHoldCheck()
                selectedImage?.isSelected = false
                selectedImage = null
                selectedText?.isSelected = false
                selectedText = null
                selectionLassoPoints.clear()
                selectionLassoPoints.addAll(polygon)
                isSelectingLasso = true
                isSmartLassoFromHold = true
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                invalidate()
                return
            }
        }

        // 2. Shape Recognition (Draw & Hold ~0.4s): chevron on line/arc, table divider, or standalone shape
        if (isShapeRecognitionEnabled) {
            val tableMatch = ShapeRecognizer.tryRecognizeTableDivider(stroke.points, strokes, scaleFactor)
            if (tableMatch != null) {
                activeStrokes.remove(pId)
                cancelHoldCheck()
                applyTableDividerMatch(tableMatch)
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                invalidate()
                return
            }

            val chevronMatch = ShapeRecognizer.tryRecognizeChevronOnLine(stroke.points, strokes, scaleFactor)
            if (chevronMatch != null) {
                activeStrokes.remove(pId)
                cancelHoldCheck()
                applyAttachedArrowMatch(chevronMatch)
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                invalidate()
                return
            }

            val recognized = ShapeRecognizer.recognize(stroke.points, scaleFactor)
            if (recognized != null) {
                stroke.toolType = ToolType.SHAPE
                stroke.shapeType = recognized.shapeType
                stroke.startPoint = recognized.startPoint
                stroke.endPoint = recognized.endPoint
                stroke.curveSign = recognized.curveSign
                stroke.points.clear()
                stroke.invalidateCache()
                if (ConnectorHelper.isConnector(stroke)) {
                    ConnectorHelper.bindConnectorEndpoints(stroke, strokes, texts, images, 38f / scaleFactor)
                }
                snappedShapePointerId = pId
                holdPointerId = -1
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                invalidate()
                return
            }
        }

        holdPointerId = -1
    }

    internal fun getHandwritingPillScreenRect(): RectF = RectF(handwritingPillScreenRect)

    private fun clearPendingHandwriting() {
        holdHandler.removeCallbacks(handwritingPauseRunnable)
        pendingHandwritingStrokes.clear()
        pendingHandwritingCandidateText = null
        pendingHandwritingClusterBounds = null
        handwritingPillScreenRect.setEmpty()
        handwritingSessionGeneration++
    }

    private fun onHandwritingPauseTriggered() {
        if (!isHandwritingToTextEnabled) {
            clearPendingHandwriting()
            return
        }
        val cluster = pendingHandwritingStrokes.filter { strokes.contains(it) }
        if (cluster.isEmpty()) {
            clearPendingHandwriting()
            return
        }
        val gen = ++handwritingSessionGeneration
        HandwritingRecognitionManager.recognizeStrokes(cluster) { recognized ->
            if (gen != handwritingSessionGeneration) return@recognizeStrokes
            val liveCluster = cluster.filter { strokes.contains(it) }
            if (liveCluster.isEmpty() || recognized.isNullOrBlank()) {
                pendingHandwritingCandidateText = null
                pendingHandwritingClusterBounds = null
                handwritingPillScreenRect.setEmpty()
                invalidate()
                return@recognizeStrokes
            }
            if (isAutoConvertTextEnabled) {
                clearPendingHandwriting()
                convertHandwritingStrokesToText(liveCluster, recognized)
            } else {
                pendingHandwritingCandidateText = recognized
                pendingHandwritingClusterBounds = HandwritingRecognitionManager.computeClusterBounds(liveCluster)
                invalidate()
            }
        }
    }

    private fun updateGroupBoundConnectors(grp: WhiteboardSelectionGroup) {
        val movingStrokeIds = grp.strokes.map { it.id }.toSet()
        for (s in grp.strokes) {
            if (ConnectorHelper.isConnectableNode(s)) {
                ConnectorHelper.getRawShapeBounds(s)?.let { rect ->
                    ConnectorHelper.updateConnectorsForTarget(s.id, rect, strokes, movingStrokeIds)
                }
            }
        }
        for (img in grp.images) {
            ConnectorHelper.updateConnectorsForTarget(img.id, img.getDstRect(), strokes, movingStrokeIds)
        }
        for (txt in grp.texts) {
            ConnectorHelper.updateConnectorsForTarget(txt.id, txt.getDstRect(), strokes, movingStrokeIds)
        }
    }

    private fun applyTableDividerMatch(match: TableDividerMatch) {
        val target = match.targetTable
        val updated = match.updatedTable
        val idx = strokes.indexOf(target)
        if (idx >= 0) {
            strokes[idx] = updated
        } else {
            strokes.add(updated)
        }
        activeSelectionGroup?.strokes?.let { grpStrokes ->
            val gIdx = grpStrokes.indexOf(target)
            if (gIdx >= 0) {
                grpStrokes[gIdx] = updated
                activeSelectionGroup?.calculateBounds()
            }
        }
        undoStack.add(CanvasAction.ReplaceStrokes(listOf(target), listOf(updated)))
        redoStack.clear()
    }

    private fun applyAttachedArrowMatch(match: AttachedArrowMatch) {
        val target = match.targetStroke
        val arrowStroke = DrawingStroke(
            color = target.color,
            strokeWidth = target.strokeWidth,
            toolType = ToolType.SHAPE,
            penStyle = target.penStyle,
            shapeType = match.resultShapeType,
            startPoint = match.newStartPoint,
            endPoint = match.newEndPoint,
            curveSign = match.curveSign
        )
        ConnectorHelper.bindConnectorEndpoints(arrowStroke, strokes, texts, images, 38f / scaleFactor)
        val idx = strokes.indexOf(target)
        if (idx >= 0) {
            strokes[idx] = arrowStroke
        } else {
            strokes.add(arrowStroke)
        }
        pendingHandwritingStrokes.remove(target)
        if (pendingHandwritingStrokes.isEmpty()) clearPendingHandwriting()
        undoStack.add(CanvasAction.ReplaceStrokes(listOf(target), listOf(arrowStroke)))
        redoStack.clear()
    }

    fun convertHandwritingStrokesToText(cluster: List<DrawingStroke>, recognizedText: String) {
        val cleanText = recognizedText.trim()
        if (cluster.isEmpty() || cleanText.isBlank()) return
        if (cleanText.none { it.isLetterOrDigit() } && cleanText.length <= 2) return

        val bounds = HandwritingRecognitionManager.computeClusterBounds(cluster)
        var fontSize = HandwritingRecognitionManager.estimateFontSize(cluster)
        val rawColor = cluster.first().color
        val resolvedColor = if (rawColor == canvasBackgroundColor || Color.alpha(rawColor) < 32) {
            val lum = (Color.red(canvasBackgroundColor) * 299 + Color.green(canvasBackgroundColor) * 587 + Color.blue(canvasBackgroundColor) * 114) / 1000
            if (lum < 128) Color.WHITE else Color.BLACK
        } else {
            rawColor
        }
        // Preserve the user's handwritten single-line / wide layout instead of wrapping at 960f
        if (!cleanText.contains('\n') && bounds.width() > 40f) {
            val probePaint = WhiteboardText.buildTextPaint(fontSize, resolvedColor)
            val measuredW = probePaint.measureText(cleanText)
            if (measuredW > bounds.width()) {
                fontSize = (fontSize * (bounds.width() / measuredW)).coerceIn(20f, fontSize)
            }
        }
        val wrapWidth = max(960f, bounds.width() + 64f)
        val textItem = WhiteboardText.createFitted(
            text = cleanText,
            centerX = bounds.centerX(),
            centerY = bounds.centerY(),
            fontSize = fontSize,
            color = resolvedColor,
            maxWrapWidth = wrapWidth
        )
        strokes.removeAll(cluster.toSet())
        texts.add(textItem)
        undoStack.add(CanvasAction.ConvertStrokesToText(cluster.toList(), textItem))
        redoStack.clear()
        invalidate()
    }

    fun updateTextContent(textItem: WhiteboardText, newText: String) {
        val clean = newText.trimEnd()
        if (clean.isBlank() || clean == textItem.text) return
        val oldText = textItem.text
        val oldW = textItem.width
        val oldH = textItem.height
        textItem.text = clean
        textItem.refitToText()
        undoStack.add(
            CanvasAction.EditTextContent(
                textItem = textItem,
                oldText = oldText,
                oldW = oldW,
                oldH = oldH,
                newText = clean,
                newW = textItem.width,
                newH = textItem.height
            )
        )
        redoStack.clear()
        invalidate()
    }

    private fun finalizeStroke(pointerId: Int) {
        val stroke = activeStrokes.remove(pointerId) ?: return
        if (stroke.points.isEmpty() && (stroke.startPoint == null || stroke.endPoint == null)) return

        // Check Scribble-to-Erase before committing normal PEN ink
        if (isScribbleToEraseEnabled && stroke.toolType == ToolType.PEN && stroke.penStyle == PenStyle.NORMAL) {
            val strokeTargets = StylusGestureDetector.detectScribbleEraseTargets(stroke, strokes, scaleFactor)
            val textTargets = StylusGestureDetector.detectScribbleEraseTextTargets(stroke, texts, scaleFactor)
            if (strokeTargets.isNotEmpty() || textTargets.isNotEmpty()) {
                if (strokeTargets.isNotEmpty()) {
                    strokes.removeAll(strokeTargets.toSet())
                    pendingHandwritingStrokes.removeAll(strokeTargets.toSet())
                    if (pendingHandwritingStrokes.isEmpty()) clearPendingHandwriting()
                    undoStack.add(CanvasAction.RemoveStrokes(strokeTargets))
                }
                if (textTargets.isNotEmpty()) {
                    texts.removeAll(textTargets.toSet())
                    textTargets.forEach { if (selectedText == it) selectedText = null }
                    textTargets.forEach { undoStack.add(CanvasAction.RemoveText(it)) }
                }
                redoStack.clear()
                performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                invalidate()
                return
            }
        }

        if (isShapeRecognitionEnabled && stroke.toolType == ToolType.PEN && stroke.shapeType == ShapeType.NONE) {
            val tableMatch = ShapeRecognizer.tryRecognizeTableDivider(stroke.points, strokes, scaleFactor)
            if (tableMatch != null) {
                applyTableDividerMatch(tableMatch)
                performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                invalidate()
                return
            }

            val chevronMatch = ShapeRecognizer.tryRecognizeChevronOnLine(stroke.points, strokes, scaleFactor)
            if (chevronMatch != null) {
                applyAttachedArrowMatch(chevronMatch)
                performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                invalidate()
                return
            }
        }

        if (ConnectorHelper.isConnector(stroke)) {
            ConnectorHelper.bindConnectorEndpoints(stroke, strokes, texts, images, 38f / scaleFactor)
        }

        if (isSmoothInkEnabled && (stroke.toolType == ToolType.PEN || stroke.toolType == ToolType.HIGHLIGHTER)) {
            StylusGestureDetector.smoothStrokeInPlace(stroke)
        }

        strokes.add(stroke)
        undoStack.add(CanvasAction.AddStroke(stroke))
        redoStack.clear()

        if (isHandwritingToTextEnabled && stroke.toolType == ToolType.PEN && stroke.shapeType == ShapeType.NONE) {
            if (pendingHandwritingStrokes.isNotEmpty() &&
                !HandwritingRecognitionManager.shouldAppendToCluster(pendingHandwritingStrokes, stroke)
            ) {
                clearPendingHandwriting()
            } else {
                pendingHandwritingCandidateText = null
                pendingHandwritingClusterBounds = null
                handwritingPillScreenRect.setEmpty()
                handwritingSessionGeneration++
            }
            pendingHandwritingStrokes.add(stroke)
            holdHandler.removeCallbacks(handwritingPauseRunnable)
            holdHandler.postDelayed(handwritingPauseRunnable, 1500L)
        } else {
            clearPendingHandwriting()
        }
    }

    private fun performErase(point: PointF, radius: Float) {
        when (toolState.eraserMode) {
            EraserMode.PIXEL -> erasePixelsAtPoint(point, radius)
            EraserMode.ELEMENT -> eraseElementAtPoint(point, radius)
            EraserMode.SELECTION -> erasePixelsAtPoint(point, radius)
        }
    }

    private fun eraseElementAtPoint(point: PointF, radius: Float) {
        val removed = mutableListOf<DrawingStroke>()
        val it = strokes.iterator()
        while (it.hasNext()) {
            val stroke = it.next()
            if (stroke.intersects(point, radius)) {
                removed.add(stroke)
                it.remove()
            }
        }

        val txtIt = texts.iterator()
        while (txtIt.hasNext()) {
            val txt = txtIt.next()
            if (txt.intersects(point.x, point.y, radius)) {
                undoStack.add(CanvasAction.RemoveText(txt))
                redoStack.clear()
                txtIt.remove()
                if (selectedText == txt) selectedText = null
                invalidate()
            }
        }

        if (toolState.eraserEraseImages) {
            val imgIt = images.iterator()
            while (imgIt.hasNext()) {
                val img = imgIt.next()
                if (img.contains(point.x, point.y) || distanceToRect(point, img.getBounds()) <= radius) {
                    undoStack.add(CanvasAction.RemoveImage(img))
                    imgIt.remove()
                    if (selectedImage == img) selectedImage = null
                }
            }
        }

        if (removed.isNotEmpty()) {
            dragSessionRemovedStrokes.addAll(removed)
            invalidate()
        }
    }

    private fun erasePixelsAtPoint(point: PointF, radius: Float) {
        val newStrokesToAdd = mutableListOf<DrawingStroke>()
        val strokesToRemove = mutableListOf<DrawingStroke>()

        val it = strokes.iterator()
        while (it.hasNext()) {
            val stroke = it.next()
            val bounds = stroke.getBounds()
            val pad = radius + stroke.strokeWidth / 2f
            if (point.x < bounds.left - pad || point.x > bounds.right + pad ||
                point.y < bounds.top - pad || point.y > bounds.bottom + pad) {
                continue
            }

            if (stroke.toolType == ToolType.SHAPE) {
                if (stroke.intersects(point, radius)) {
                    strokesToRemove.add(stroke)
                    it.remove()
                }
                continue
            }

            val pts = stroke.points
            if (pts.isEmpty()) continue

            var hit = false
            val effR = radius + stroke.strokeWidth / 2f
            val effRSq = effR * effR

            for (p in pts) {
                val dx = p.x - point.x
                val dy = p.y - point.y
                if (dx * dx + dy * dy <= effRSq) {
                    hit = true
                    break
                }
            }

            if (!hit) {
                for (j in 0 until pts.size - 1) {
                    if (distToSegment(point, pts[j], pts[j + 1]) <= effR) {
                        hit = true
                        break
                    }
                }
            }

            if (hit) {
                strokesToRemove.add(stroke)
                it.remove()

                // Split stroke into sub-segments using segment-level circle clipping
                val subSegments = mutableListOf<MutableList<DrawingPoint>>()
                var currentSub = mutableListOf<DrawingPoint>()

                for (j in 0 until pts.size - 1) {
                    val p0 = pts[j]
                    val p1 = pts[j + 1]

                    val dx = p1.x - p0.x
                    val dy = p1.y - p0.y
                    val vx = p0.x - point.x
                    val vy = p0.y - point.y

                    val p0Inside = (vx * vx + vy * vy) <= effRSq
                    val p1Inside = ((p1.x - point.x) * (p1.x - point.x) + (p1.y - point.y) * (p1.y - point.y)) <= effRSq

                    val a = dx * dx + dy * dy
                    val b = 2f * (vx * dx + vy * dy)
                    val c = vx * vx + vy * vy - effRSq
                    val disc = b * b - 4f * a * c

                    if (a > 0f && disc > 0f) {
                        val sqrtD = kotlin.math.sqrt(disc.toDouble()).toFloat()
                        val t1 = (-b - sqrtD) / (2f * a)
                        val t2 = (-b + sqrtD) / (2f * a)

                        val hasT1 = t1 > 0.001f && t1 < 0.999f
                        val hasT2 = t2 > 0.001f && t2 < 0.999f

                        if (!p0Inside && !p1Inside && hasT1 && hasT2 && t1 < t2) {
                            currentSub.add(p0)
                            currentSub.add(DrawingPoint(p0.x + t1 * dx, p0.y + t1 * dy))
                            subSegments.add(currentSub)
                            currentSub = mutableListOf(DrawingPoint(p0.x + t2 * dx, p0.y + t2 * dy))
                            continue
                        } else if (!p0Inside && p1Inside && hasT1) {
                            currentSub.add(p0)
                            currentSub.add(DrawingPoint(p0.x + t1 * dx, p0.y + t1 * dy))
                            subSegments.add(currentSub)
                            currentSub = mutableListOf()
                            continue
                        } else if (p0Inside && !p1Inside && hasT2) {
                            currentSub = mutableListOf(DrawingPoint(p0.x + t2 * dx, p0.y + t2 * dy))
                            continue
                        }
                    }

                    if (!p0Inside) {
                        if (currentSub.isEmpty() || currentSub.last() != p0) {
                            currentSub.add(p0)
                        }
                    } else {
                        if (currentSub.isNotEmpty()) {
                            subSegments.add(currentSub)
                            currentSub = mutableListOf()
                        }
                    }
                }

                val lastPt = pts.last()
                val lastInside = ((lastPt.x - point.x) * (lastPt.x - point.x) + (lastPt.y - point.y) * (lastPt.y - point.y)) <= effRSq
                if (!lastInside) {
                    if (currentSub.isEmpty() || currentSub.last() != lastPt) {
                        currentSub.add(lastPt)
                    }
                }
                if (currentSub.isNotEmpty()) {
                    subSegments.add(currentSub)
                }

                for (seg in subSegments) {
                    if (seg.size >= 1) {
                        val finalSeg = if (seg.size == 1) {
                            mutableListOf(seg[0], DrawingPoint(seg[0].x + 0.1f, seg[0].y + 0.1f))
                        } else seg
                        val sub = DrawingStroke(
                            points = finalSeg,
                            color = stroke.color,
                            strokeWidth = stroke.strokeWidth,
                            toolType = stroke.toolType,
                            penStyle = stroke.penStyle
                        )
                        newStrokesToAdd.add(sub)
                    }
                }
            }
        }

        if (strokesToRemove.isNotEmpty() || newStrokesToAdd.isNotEmpty()) {
            strokes.addAll(newStrokesToAdd)
            for (rm in strokesToRemove) {
                if (!dragSessionAddedStrokes.remove(rm)) {
                    dragSessionRemovedStrokes.add(rm)
                }
            }
            dragSessionAddedStrokes.addAll(newStrokesToAdd)
            invalidate()
        }
    }

    private fun finalizeDragEraserSession() {
        if (dragSessionRemovedStrokes.isNotEmpty() || dragSessionAddedStrokes.isNotEmpty()) {
            val netRemoved = dragSessionRemovedStrokes.distinct().filter { !dragSessionAddedStrokes.contains(it) }
            val netAdded = dragSessionAddedStrokes.distinct().filter { strokes.contains(it) }
            if (netRemoved.isNotEmpty() || netAdded.isNotEmpty()) {
                undoStack.add(CanvasAction.ReplaceStrokes(netRemoved, netAdded))
                redoStack.clear()
            }
            dragSessionRemovedStrokes.clear()
            dragSessionAddedStrokes.clear()
        }
    }

    private fun finalizeLassoSelectionGroup() {
        isSelectingLasso = false
        val lassoSpan = if (selectionLassoPoints.size >= 2) {
            val p0 = selectionLassoPoints.first()
            selectionLassoPoints.maxOf { hypot(it.x - p0.x, it.y - p0.y) }
        } else 0f

        if (selectionLassoPoints.size >= 3 && lassoSpan >= 14f / scaleFactor) {
            val polygon = selectionLassoPoints.toList()
            val (selectedStrokes, rawSelectedImages) = StylusGestureDetector.findEnclosedContent(polygon, strokes, images)
            val selectedImages = rawSelectedImages.filter { !it.isLocked }.toMutableList()
            val selectedTexts = StylusGestureDetector.findEnclosedTexts(polygon, texts)

            if (selectedStrokes.isEmpty() && selectedTexts.isEmpty() && selectedImages.size == 1) {
                selectImageAndBringToFront(selectedImages.first())
            } else if (selectedStrokes.isEmpty() && selectedImages.isEmpty() && selectedTexts.size == 1) {
                selectTextAndBringToFront(selectedTexts.first())
            } else if (selectedStrokes.isNotEmpty() || selectedImages.isNotEmpty() || selectedTexts.isNotEmpty()) {
                selectedImage?.isSelected = false
                selectedImage = null
                selectedText?.isSelected = false
                selectedText = null
                selectedImages.forEach { if (images.remove(it)) images.add(it) }
                selectedStrokes.forEach { if (strokes.remove(it)) strokes.add(it) }
                selectedTexts.forEach { if (texts.remove(it)) texts.add(it) }
                val group = WhiteboardSelectionGroup(
                    strokes = selectedStrokes,
                    images = selectedImages,
                    texts = selectedTexts
                )
                group.calculateBounds()
                activeSelectionGroup = group
            } else {
                activeSelectionGroup = null
            }
        } else if (selectionLassoPoints.isNotEmpty()) {
            // Single tap with Lasso tool selects a tapped Text, Image, or Shape directly with 8 dots
            val tapPt = selectionLassoPoints.last()
            val hitText = texts.lastOrNull { it.contains(tapPt.x, tapPt.y) }
            val hitImg = if (hitText == null) images.lastOrNull { it.contains(tapPt.x, tapPt.y) } else null
            val hitShape = if (hitText == null && hitImg == null) {
                strokes.lastOrNull {
                    it.toolType == ToolType.SHAPE &&
                        (it.intersects(tapPt, 18f / scaleFactor) || it.getBounds().contains(tapPt.x, tapPt.y))
                }
            } else null

            selectedImage?.isSelected = false
            selectedImage = null
            selectedText?.isSelected = false
            selectedText = null
            activeSelectionGroup = null

            when {
                hitText != null -> {
                    hitText.isSelected = true
                    selectedText = hitText
                }
                hitImg != null -> {
                    hitImg.isSelected = true
                    selectedImage = hitImg
                }
                hitShape != null -> {
                    val grp = WhiteboardSelectionGroup(strokes = mutableListOf(hitShape))
                    grp.calculateBounds()
                    activeSelectionGroup = grp
                }
            }
        } else {
            activeSelectionGroup = null
        }
        selectionLassoPoints.clear()
        invalidate()
    }

    private fun finalizeSelectionLasso() {
        isSelectingLasso = false
        if (selectionLassoPoints.size >= 3) {
            val polygon = selectionLassoPoints.toList()
            val (removedStrokes, enclosedImages) = StylusGestureDetector.findEnclosedContent(polygon, strokes, images)
            val removedTexts = StylusGestureDetector.findEnclosedTexts(polygon, texts)
            if (removedStrokes.isNotEmpty()) {
                strokes.removeAll(removedStrokes.toSet())
            }
            if (removedTexts.isNotEmpty()) {
                texts.removeAll(removedTexts.toSet())
                removedTexts.forEach { if (selectedText == it) selectedText = null }
            }

            val removedImages = mutableListOf<WhiteboardImage>()
            if (toolState.eraserEraseImages) {
                for (img in enclosedImages) {
                    if (StylusGestureDetector.isPointInPolygon(PointF(img.x, img.y), polygon)) {
                        removedImages.add(img)
                        images.remove(img)
                        if (selectedImage == img) selectedImage = null
                    }
                }
            }

            if (removedStrokes.isNotEmpty() || removedImages.isNotEmpty() || removedTexts.isNotEmpty()) {
                if (removedStrokes.isNotEmpty()) {
                    undoStack.add(CanvasAction.RemoveStrokes(removedStrokes))
                }
                for (img in removedImages) {
                    undoStack.add(CanvasAction.RemoveImage(img))
                }
                for (txt in removedTexts) {
                    undoStack.add(CanvasAction.RemoveText(txt))
                }
                redoStack.clear()
                val count = removedStrokes.size + removedImages.size + removedTexts.size
            }
        }
        selectionLassoPoints.clear()
        invalidate()
    }

    private fun distanceToRect(p: PointF, r: RectF): Float {
        val dx = max(0f, max(r.left - p.x, p.x - r.right))
        val dy = max(0f, max(r.top - p.y, p.y - r.bottom))
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }

    private fun distToSegment(p: PointF, v: DrawingPoint, w: DrawingPoint): Float {
        val l2 = (w.x - v.x) * (w.x - v.x) + (w.y - v.y) * (w.y - v.y)
        if (l2 == 0f) return kotlin.math.sqrt((p.x - v.x) * (p.x - v.x) + (p.y - v.y) * (p.y - v.y))
        val t = max(0f, min(1f, ((p.x - v.x) * (w.x - v.x) + (p.y - v.y) * (w.y - v.y)) / l2))
        val projX = v.x + t * (w.x - v.x)
        val projY = v.y + t * (w.y - v.y)
        val dx = p.x - projX
        val dy = p.y - projY
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }

    private fun selectImageAndBringToFront(img: WhiteboardImage?) {
        if (drawingTargetImage != img) {
            drawingTargetImage = null
        }
        selectedText?.isSelected = false
        selectedText = null
        activeSelectionGroup = null
        if (selectedImage != img) {
            selectedImage?.isSelected = false
        }
        if (img != null) {
            img.isSelected = true
            selectedImage = img
            if (images.remove(img)) {
                images.add(img)
            }
        } else {
            selectedImage = null
        }
    }

    private fun selectTextAndBringToFront(txt: WhiteboardText?) {
        selectedImage?.isSelected = false
        selectedImage = null
        activeSelectionGroup = null
        if (selectedText != txt) {
            selectedText?.isSelected = false
        }
        if (txt != null) {
            txt.isSelected = true
            selectedText = txt
            if (texts.remove(txt)) {
                texts.add(txt)
            }
        } else {
            selectedText = null
        }
    }

    private fun drawSingleImage(canvas: Canvas, img: WhiteboardImage) {
        val halfW = img.width / 2f
        val halfH = img.height / 2f
        val dstRect = RectF(img.x - halfW, img.y - halfH, img.x + halfW, img.y + halfH)

        canvas.save()
        if (img.rotation != 0f) {
            canvas.rotate(img.rotation, img.x, img.y)
        }
        canvas.drawBitmap(img.bitmap, img.getSrcPixelRect(), dstRect, imagePaint)
        canvas.restore()
    }

    private fun drawSingleText(canvas: Canvas, txt: WhiteboardText) {
        val dstRect = txt.getDstRect()
        canvas.save()
        if (txt.rotation != 0f) {
            canvas.rotate(txt.rotation, txt.x, txt.y)
        }
        val textPaint = WhiteboardText.buildTextPaint(txt.fontSize, txt.color)
        val layout = WhiteboardText.buildStaticLayout(txt.text, textPaint, txt.width)
        val originX = dstRect.left + 8f
        val originY = dstRect.top + 8f
        for (lineIdx in 0 until layout.lineCount) {
            val lineStart = layout.getLineStart(lineIdx)
            val lineEnd = layout.getLineEnd(lineIdx)
            val lineBaseline = originY + layout.getLineBaseline(lineIdx)
            canvas.drawText(txt.text, lineStart, lineEnd, originX, lineBaseline, textPaint)
        }
        canvas.restore()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // 1. Draw Template Background
        drawBackgroundTemplate(canvas)

        // 2. Draw World Content with Matrix Transform
        canvas.withMatrix(worldMatrix) {
            // Draw PDF Page if available
            pdfBitmap?.let { bmp ->
                canvas.drawBitmap(bmp, 0f, 0f, imagePaint)
            }

            val selImg = selectedImage?.takeIf { it.isSelected }
            val selTxt = selectedText?.takeIf { it.isSelected }
            val groupImgs = activeSelectionGroup?.images?.toSet() ?: emptySet()
            val groupStrokes = activeSelectionGroup?.strokes?.toSet() ?: emptySet()
            val groupTexts = activeSelectionGroup?.texts?.toSet() ?: emptySet()

            // Draw Unselected Images
            for (img in images) {
                if (img != selImg && img !in groupImgs) {
                    drawSingleImage(canvas, img)
                }
            }

            // If in Draw-on-Image mode, draw the target image before strokes so live & finished strokes render on top of it
            if (drawingTargetImage != null && selImg != null && selImg == drawingTargetImage) {
                drawSingleImage(canvas, selImg)
            }

            // Draw Unselected Finished Strokes
            for (stroke in strokes) {
                if (stroke !in groupStrokes) {
                    renderStroke(canvas, stroke)
                }
            }

            // Draw Unselected Vector Text Items
            for (txt in texts) {
                if (txt != selTxt && txt !in groupTexts) {
                    drawSingleText(canvas, txt)
                }
            }

            // Draw Selected Object(s) on top of all other canvas objects
            activeSelectionGroup?.let { grp ->
                for (img in grp.images) drawSingleImage(canvas, img)
                for (st in grp.strokes) renderStroke(canvas, st)
                for (txt in grp.texts) drawSingleText(canvas, txt)
            }
            if (drawingTargetImage == null || selImg != drawingTargetImage) {
                selImg?.let { drawSingleImage(canvas, it) }
            }
            selTxt?.let { drawSingleText(canvas, it) }

            // Draw Active Strokes (being drawn right now) on top so live preview is always visible
            for (active in activeStrokes.values) {
                renderStroke(canvas, active)
            }

            // Draw Active Eraser Rings or Selection Lasso
            if (isSelectingLasso && selectionLassoPoints.size >= 2) {
                if (toolState.toolType == ToolType.LASSO_SELECT || isSmartLassoFromHold) {
                    lassoStrokePaint.color = Color.parseColor("#38BDF8")
                    lassoFillPaint.color = Color.parseColor("#2238BDF8")
                } else {
                    lassoStrokePaint.color = Color.parseColor("#EF4444")
                    lassoFillPaint.color = Color.parseColor("#22EF4444")
                }
                lassoStrokePaint.strokeWidth = 2.5f / scaleFactor
                lassoStrokePaint.pathEffect = DashPathEffect(floatArrayOf(10f / scaleFactor, 7f / scaleFactor), 0f)
                lassoRenderPath.reset()
                lassoRenderPath.moveTo(selectionLassoPoints[0].x, selectionLassoPoints[0].y)
                for (k in 1 until selectionLassoPoints.size) {
                    lassoRenderPath.lineTo(selectionLassoPoints[k].x, selectionLassoPoints[k].y)
                }
                lassoRenderPath.close()
                canvas.drawPath(lassoRenderPath, lassoFillPaint)
                canvas.drawPath(lassoRenderPath, lassoStrokePaint)
            } else if (activeEraserPoints.isNotEmpty()) {
                for ((pId, eraserPt) in activeEraserPoints) {
                    val isPalm = activePalmPointers.containsKey(pId)
                    val radius = if (isPalm) (activePalmPointers[pId] ?: (55f * resources.displayMetrics.density / scaleFactor)) else toolState.eraserRadius
                    if (isPalm) {
                        palmIndicatorPaint.strokeWidth = 2.5f / scaleFactor
                        palmIndicatorPaint.pathEffect = DashPathEffect(floatArrayOf(12f / scaleFactor, 8f / scaleFactor), 0f)
                        canvas.drawCircle(eraserPt.x, eraserPt.y, radius, palmFillPaint)
                        canvas.drawCircle(eraserPt.x, eraserPt.y, radius, palmIndicatorPaint)
                        canvas.drawCircle(eraserPt.x, eraserPt.y, 6f / scaleFactor, palmIndicatorPaint)
                    } else {
                        when (toolState.eraserMode) {
                            EraserMode.PIXEL -> {
                                eraserIndicatorPaint.color = Color.parseColor("#38BDF8")
                                eraserIndicatorPaint.pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
                                eraserFillPaint.color = Color.parseColor("#2238BDF8")
                                canvas.drawCircle(eraserPt.x, eraserPt.y, radius, eraserFillPaint)
                                canvas.drawCircle(eraserPt.x, eraserPt.y, radius, eraserIndicatorPaint)
                                canvas.drawCircle(eraserPt.x, eraserPt.y, 3f / scaleFactor, eraserIndicatorPaint)
                            }
                            EraserMode.ELEMENT -> {
                                eraserIndicatorPaint.color = Color.parseColor("#F59E0B")
                                eraserIndicatorPaint.pathEffect = null
                                eraserFillPaint.color = Color.parseColor("#25F59E0B")
                                canvas.drawCircle(eraserPt.x, eraserPt.y, radius, eraserFillPaint)
                                canvas.drawCircle(eraserPt.x, eraserPt.y, radius, eraserIndicatorPaint)
                            }
                            EraserMode.SELECTION -> {
                                eraserIndicatorPaint.color = Color.parseColor("#EF4444")
                                eraserIndicatorPaint.pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
                                canvas.drawCircle(eraserPt.x, eraserPt.y, radius, eraserIndicatorPaint)
                            }
                        }
                    }
                }
            }

            // Draw Active Laser Trail
            drawLaserTrail(canvas)

            // Draw Top-Layer Selection Borders, 8 Dots & Upright Action Cards (always on top & unrotated)
            selectedImage?.let { img ->
                if (img.isSelected) {
                    canvas.save()
                    if (img.rotation != 0f) canvas.rotate(img.rotation, img.x, img.y)
                    if (img.isLocked) {
                        selectionDashedBorderPaint.strokeWidth = 2.5f / scaleFactor
                        selectionDashedBorderPaint.pathEffect = DashPathEffect(floatArrayOf(9f / scaleFactor, 6f / scaleFactor), 0f)
                        canvas.drawRect(img.getDstRect(), selectionDashedBorderPaint)
                    } else {
                        drawSelectionBoxHandles(canvas, img.getDstRect())
                    }
                    canvas.restore()
                    drawActionMenuCard(
                        canvas = canvas,
                        cardRect = img.getActionMenuCardRect(scaleFactor),
                        isDrawImageCard = true,
                        isInDrawMode = (drawingTargetImage == img),
                        hasLockRow = img.isDocumentPage,
                        isLocked = img.isLocked
                    )
                }
            }
            selectedText?.let { txt ->
                if (txt.isSelected) {
                    canvas.save()
                    if (txt.rotation != 0f) canvas.rotate(txt.rotation, txt.x, txt.y)
                    drawSelectionBoxHandles(canvas, txt.getDstRect())
                    canvas.restore()
                    drawActionMenuCard(canvas, txt.getActionMenuCardRect(scaleFactor), thirdActionLabel = "Edit")
                }
            }
            activeSelectionGroup?.let { group ->
                canvas.save()
                if (group.rotation != 0f) canvas.rotate(group.rotation, group.x, group.y)
                drawSelectionBoxHandles(canvas, group.getDstRect())
                canvas.restore()
                val showToText = isHandwritingToTextEnabled && group.strokes.any { it.toolType == ToolType.PEN && it.shapeType == ShapeType.NONE }
                drawActionMenuCard(
                    canvas = canvas,
                    cardRect = group.getActionMenuCardRect(scaleFactor, showToTextAction = showToText),
                    thirdActionLabel = if (showToText) "To Text" else null
                )
            }
        }

        // Screen-space floating Handwriting-to-Text 'Abc' conversion pill
        drawHandwritingPillOverlay(canvas)
    }

    private fun drawSelectionBoxHandles(canvas: Canvas, dstRect: RectF) {
        // 1. Dashed Selection Border
        selectionDashedBorderPaint.strokeWidth = 2.5f / scaleFactor
        selectionDashedBorderPaint.pathEffect = DashPathEffect(floatArrayOf(9f / scaleFactor, 6f / scaleFactor), 0f)
        canvas.drawRect(dstRect, selectionDashedBorderPaint)

        // 2. 8 Circular Handle Dots (4 corners + 4 edge centers)
        val dotRadius = 6.5f / scaleFactor
        selectionHandleBorderPaint.strokeWidth = 2f / scaleFactor
        fun drawDot(cx: Float, cy: Float) {
            canvas.drawCircle(cx, cy, dotRadius, selectionHandleFillPaint)
            canvas.drawCircle(cx, cy, dotRadius, selectionHandleBorderPaint)
        }
        drawDot(dstRect.left, dstRect.top)
        drawDot(dstRect.right, dstRect.top)
        drawDot(dstRect.left, dstRect.bottom)
        drawDot(dstRect.right, dstRect.bottom)
        drawDot(dstRect.centerX(), dstRect.top)
        drawDot(dstRect.right, dstRect.centerY())
        drawDot(dstRect.centerX(), dstRect.bottom)
        drawDot(dstRect.left, dstRect.centerY())

        // 3. Rotation Stem and Handle
        val stemLen = 24f / scaleFactor
        val rotCenter = PointF(dstRect.centerX(), dstRect.top - stemLen)
        selectionStemPaint.strokeWidth = 2f / scaleFactor
        canvas.drawLine(dstRect.centerX(), dstRect.top, rotCenter.x, rotCenter.y, selectionStemPaint)
        val rotRadius = 9.5f / scaleFactor
        canvas.drawCircle(rotCenter.x, rotCenter.y, rotRadius, selectionHandleFillPaint)
        canvas.drawCircle(rotCenter.x, rotCenter.y, rotRadius, selectionHandleBorderPaint)
        rotateIconDrawable?.let { d ->
            val iconR = 6f / scaleFactor
            d.setBounds((rotCenter.x - iconR).toInt(), (rotCenter.y - iconR).toInt(), (rotCenter.x + iconR).toInt(), (rotCenter.y + iconR).toInt())
            d.setTint(Color.parseColor("#818CF8"))
            d.draw(canvas)
        }
    }

    private fun drawActionMenuCard(
        canvas: Canvas,
        cardRect: RectF,
        thirdActionLabel: String? = null,
        isDrawImageCard: Boolean = false,
        isInDrawMode: Boolean = false,
        hasLockRow: Boolean = false,
        isLocked: Boolean = false
    ) {
        // 4. Upright Floating Action Menu Card (2, 3, or 4 rows)
        val rows = when {
            isDrawImageCard && hasLockRow -> 4
            isDrawImageCard || thirdActionLabel != null -> 3
            else -> 2
        }
        val cardRadius = 12f / scaleFactor
        val shadowRect = RectF(cardRect.left, cardRect.top + 2f / scaleFactor, cardRect.right, cardRect.bottom + 3f / scaleFactor)
        canvas.drawRoundRect(shadowRect, cardRadius, cardRadius, actionCardShadowPaint)
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, actionCardBgPaint)
        actionCardBorderPaint.strokeWidth = 1f / scaleFactor
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, actionCardBorderPaint)

        val rowH = cardRect.height() / rows
        actionCardDividerPaint.strokeWidth = 1f / scaleFactor
        for (r in 1 until rows) {
            val divY = cardRect.top + rowH * r
            canvas.drawLine(cardRect.left + 8f / scaleFactor, divY, cardRect.right - 8f / scaleFactor, divY, actionCardDividerPaint)
        }

        val iconRadius = 8f / scaleFactor
        val iconCenterX = cardRect.left + 18f / scaleFactor
        val textStartX = cardRect.left + 34f / scaleFactor

        if (isDrawImageCard) {
            var rowOffset = 0
            if (hasLockRow) {
                // Row 1 (above Draw): Lock / Unlock toggle (only shown on imported documents)
                val rowLockCenterY = cardRect.top + rowH * 0.5f
                val lockTint = if (isLocked) Color.parseColor("#F59E0B") else Color.parseColor("#0284C7")
                val lockDrawable = if (isLocked) lockIconDrawable else unlockIconDrawable
                lockDrawable?.let { d ->
                    d.setBounds((iconCenterX - iconRadius).toInt(), (rowLockCenterY - iconRadius).toInt(), (iconCenterX + iconRadius).toInt(), (rowLockCenterY + iconRadius).toInt())
                    d.setTint(lockTint)
                    d.draw(canvas)
                }
                actionCardAccentTextPaint.color = lockTint
                actionCardAccentTextPaint.textAlign = Paint.Align.LEFT
                actionCardAccentTextPaint.textSize = 12.5f / scaleFactor
                val lockLabel = if (isLocked) "Locked" else "Unlocked"
                canvas.drawText(lockLabel, textStartX, rowLockCenterY - (actionCardAccentTextPaint.descent() + actionCardAccentTextPaint.ascent()) / 2f, actionCardAccentTextPaint)
                actionCardAccentTextPaint.color = Color.parseColor("#0284C7")
                rowOffset = 1
            }

            // Draw (or X Exit when in draw mode)
            val drawRowCenterY = cardRect.top + rowH * (rowOffset + 0.5f)
            if (isInDrawMode) {
                actionCardDeleteTextPaint.textSize = 12.5f / scaleFactor
                actionCardDeleteTextPaint.textAlign = Paint.Align.CENTER
                canvas.drawText("✕", iconCenterX, drawRowCenterY - (actionCardDeleteTextPaint.descent() + actionCardDeleteTextPaint.ascent()) / 2f, actionCardDeleteTextPaint)
                actionCardDeleteTextPaint.textAlign = Paint.Align.LEFT
                canvas.drawText("Exit", textStartX, drawRowCenterY - (actionCardDeleteTextPaint.descent() + actionCardDeleteTextPaint.ascent()) / 2f, actionCardDeleteTextPaint)
            } else {
                actionCardAccentTextPaint.textSize = 12f / scaleFactor
                actionCardAccentTextPaint.textAlign = Paint.Align.CENTER
                canvas.drawText("✎", iconCenterX, drawRowCenterY - (actionCardAccentTextPaint.descent() + actionCardAccentTextPaint.ascent()) / 2f, actionCardAccentTextPaint)
                actionCardAccentTextPaint.textAlign = Paint.Align.LEFT
                actionCardAccentTextPaint.textSize = 12.5f / scaleFactor
                canvas.drawText("Draw", textStartX, drawRowCenterY - (actionCardAccentTextPaint.descent() + actionCardAccentTextPaint.ascent()) / 2f, actionCardAccentTextPaint)
            }

            // Copy
            val copyRowCenterY = cardRect.top + rowH * (rowOffset + 1.5f)
            duplicateIconDrawable?.let { d ->
                d.setBounds((iconCenterX - iconRadius).toInt(), (copyRowCenterY - iconRadius).toInt(), (iconCenterX + iconRadius).toInt(), (copyRowCenterY + iconRadius).toInt())
                d.setTint(Color.parseColor("#475569"))
                d.draw(canvas)
            }
            actionCardCopyTextPaint.textSize = 12.5f / scaleFactor
            canvas.drawText("Copy", textStartX, copyRowCenterY - (actionCardCopyTextPaint.descent() + actionCardCopyTextPaint.ascent()) / 2f, actionCardCopyTextPaint)

            // Delete
            val deleteRowCenterY = cardRect.top + rowH * (rowOffset + 2.5f)
            deleteIconDrawable?.let { d ->
                d.setBounds((iconCenterX - iconRadius).toInt(), (deleteRowCenterY - iconRadius).toInt(), (iconCenterX + iconRadius).toInt(), (deleteRowCenterY + iconRadius).toInt())
                d.setTint(Color.parseColor("#EF4444"))
                d.draw(canvas)
            }
            actionCardDeleteTextPaint.textSize = 12.5f / scaleFactor
            canvas.drawText("Delete", textStartX, deleteRowCenterY - (actionCardDeleteTextPaint.descent() + actionCardDeleteTextPaint.ascent()) / 2f, actionCardDeleteTextPaint)
            return
        }

        // Row 1: Delete
        val row1CenterY = cardRect.top + rowH * 0.5f
        deleteIconDrawable?.let { d ->
            d.setBounds((iconCenterX - iconRadius).toInt(), (row1CenterY - iconRadius).toInt(), (iconCenterX + iconRadius).toInt(), (row1CenterY + iconRadius).toInt())
            d.setTint(Color.parseColor("#EF4444"))
            d.draw(canvas)
        }
        actionCardDeleteTextPaint.textSize = 12.5f / scaleFactor
        canvas.drawText("Delete", textStartX, row1CenterY - (actionCardDeleteTextPaint.descent() + actionCardDeleteTextPaint.ascent()) / 2f, actionCardDeleteTextPaint)

        // Row 2: Copy
        val row2CenterY = cardRect.top + rowH * 1.5f
        duplicateIconDrawable?.let { d ->
            d.setBounds((iconCenterX - iconRadius).toInt(), (row2CenterY - iconRadius).toInt(), (iconCenterX + iconRadius).toInt(), (row2CenterY + iconRadius).toInt())
            d.setTint(Color.parseColor("#475569"))
            d.draw(canvas)
        }
        actionCardCopyTextPaint.textSize = 12.5f / scaleFactor
        canvas.drawText("Copy", textStartX, row2CenterY - (actionCardCopyTextPaint.descent() + actionCardCopyTextPaint.ascent()) / 2f, actionCardCopyTextPaint)

        // Optional Row 3: Edit / To Text
        if (thirdActionLabel != null) {
            val row3CenterY = cardRect.top + rowH * 2.5f
            actionCardAccentTextPaint.textSize = 11.5f / scaleFactor
            val badgeText = "Abc"
            actionCardAccentTextPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(badgeText, iconCenterX, row3CenterY - (actionCardAccentTextPaint.descent() + actionCardAccentTextPaint.ascent()) / 2f, actionCardAccentTextPaint)
            actionCardAccentTextPaint.textAlign = Paint.Align.LEFT
            actionCardAccentTextPaint.textSize = 12.5f / scaleFactor
            canvas.drawText(thirdActionLabel, textStartX, row3CenterY - (actionCardAccentTextPaint.descent() + actionCardAccentTextPaint.ascent()) / 2f, actionCardAccentTextPaint)
        }
    }

    private fun drawHandwritingPillOverlay(canvas: Canvas) {
        val candidate = pendingHandwritingCandidateText
        val worldBounds = pendingHandwritingClusterBounds
        if (!isHandwritingToTextEnabled || candidate.isNullOrBlank() || worldBounds == null || width <= 0 || height <= 0) {
            handwritingPillScreenRect.setEmpty()
            return
        }

        val screenBounds = RectF()
        worldMatrix.mapRect(screenBounds, worldBounds)

        val d = resources.displayMetrics.density.coerceAtLeast(1f)
        val snippet = if (candidate.length > 22) candidate.take(21) + "..." else candidate
        val badgeText = "Abc"
        val previewText = snippet

        handwritingPillBadgeTextPaint.textSize = 12f * d
        handwritingPillPreviewTextPaint.textSize = 12.5f * d
        val badgeW = handwritingPillBadgeTextPaint.measureText(badgeText) + 16f * d
        val previewW = handwritingPillPreviewTextPaint.measureText(previewText)
        val pillW = (badgeW + previewW + 26f * d).coerceAtLeast(96f * d)
        val pillH = 34f * d

        var pillLeft = screenBounds.centerX() - pillW / 2f
        var pillTop = screenBounds.bottom + 12f * d
        if (pillTop + pillH > height - 16f * d) {
            pillTop = (screenBounds.top - pillH - 12f * d).coerceAtLeast(12f * d)
        }
        pillLeft = pillLeft.coerceIn(12f * d, max(12f * d, width - pillW - 12f * d))
        pillTop = pillTop.coerceIn(12f * d, max(12f * d, height - pillH - 12f * d))

        handwritingPillScreenRect.set(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH)
        val r = pillH / 2f
        canvas.drawRoundRect(handwritingPillScreenRect, r, r, handwritingPillBgPaint)
        handwritingPillBorderPaint.strokeWidth = 1.5f * d
        canvas.drawRoundRect(handwritingPillScreenRect, r, r, handwritingPillBorderPaint)

        val badgeRect = RectF(pillLeft + 5f * d, pillTop + 5f * d, pillLeft + 5f * d + badgeW, pillTop + pillH - 5f * d)
        canvas.drawRoundRect(badgeRect, badgeRect.height() / 2f, badgeRect.height() / 2f, handwritingPillBadgePaint)
        val badgeCenterY = badgeRect.centerY() - (handwritingPillBadgeTextPaint.descent() + handwritingPillBadgeTextPaint.ascent()) / 2f
        canvas.drawText(badgeText, badgeRect.left + 8f * d, badgeCenterY, handwritingPillBadgeTextPaint)

        val prevCenterY = handwritingPillScreenRect.centerY() - (handwritingPillPreviewTextPaint.descent() + handwritingPillPreviewTextPaint.ascent()) / 2f
        canvas.drawText(previewText, badgeRect.right + 8f * d, prevCenterY, handwritingPillPreviewTextPaint)
    }

    private fun drawLaserTrail(canvas: Canvas) {
        if (activeLaserPoints.isEmpty()) return
        val now = System.currentTimeMillis()
        val maxAge = 1200L

        activeLaserPoints.removeAll { now - it.timestamp > maxAge }
        if (activeLaserPoints.isEmpty()) return

        val laserColor = toolState.laserColor
        val baseWidth = toolState.laserWidth

        for (i in 1 until activeLaserPoints.size) {
            val p0 = activeLaserPoints[i - 1]
            val p1 = activeLaserPoints[i]
            val age = now - p1.timestamp
            val fraction = (1f - age.toFloat() / maxAge).coerceIn(0f, 1f)
            if (fraction <= 0f) continue

            // 1. Outer glow halo
            laserGlowPaint.color = laserColor
            laserGlowPaint.alpha = (fraction * 120).toInt()
            laserGlowPaint.strokeWidth = baseWidth * 2.4f
            canvas.drawLine(p0.x, p0.y, p1.x, p1.y, laserGlowPaint)

            // 2. Intense colored core
            laserCorePaint.color = laserColor
            laserCorePaint.alpha = (fraction * 255).toInt()
            laserCorePaint.strokeWidth = baseWidth * 1.0f
            canvas.drawLine(p0.x, p0.y, p1.x, p1.y, laserCorePaint)

            // 3. Hot white center
            laserCenterPaint.color = Color.WHITE
            laserCenterPaint.alpha = (fraction * 230).toInt()
            laserCenterPaint.strokeWidth = baseWidth * 0.4f
            canvas.drawLine(p0.x, p0.y, p1.x, p1.y, laserCenterPaint)
        }

        // Draw glowing dot at laser pointer tip
        if (activeLaserPoints.isNotEmpty()) {
            val tip = activeLaserPoints.last()
            val tipAge = now - tip.timestamp
            val tipFraction = (1f - tipAge.toFloat() / maxAge).coerceIn(0f, 1f)

            // Outer halo
            laserDotPaint.color = laserColor
            laserDotPaint.alpha = (tipFraction * 130).toInt()
            canvas.drawCircle(tip.x, tip.y, baseWidth * 1.6f, laserDotPaint)

            // Core dot
            laserDotPaint.alpha = (tipFraction * 255).toInt()
            canvas.drawCircle(tip.x, tip.y, baseWidth * 0.9f, laserDotPaint)

            // White spark center
            laserDotPaint.color = Color.WHITE
            laserDotPaint.alpha = (tipFraction * 240).toInt()
            canvas.drawCircle(tip.x, tip.y, baseWidth * 0.4f, laserDotPaint)
        }

        // Keep animating while laser points are fading
        postInvalidateOnAnimation()
    }

    private fun renderStroke(canvas: Canvas, stroke: DrawingStroke) {
        if (stroke.toolType == ToolType.SHAPE && stroke.isFilled && stroke.fillColor != Color.TRANSPARENT) {
            shapeFillPaint.color = stroke.fillColor
            canvas.drawPath(stroke.getPath(), shapeFillPaint)
        }

        val paint = if (stroke.toolType == ToolType.HIGHLIGHTER) highlighterPaint else strokePaint
        paint.color = stroke.color
        paint.strokeWidth = stroke.strokeWidth

        if (stroke.toolType == ToolType.HIGHLIGHTER) {
            paint.alpha = 110
        } else {
            paint.alpha = 255
        }

        if (stroke.penStyle == PenStyle.DOTTED) {
            val dotInterval = max(stroke.strokeWidth * 2.2f, 16f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.pathEffect = DashPathEffect(floatArrayOf(0.1f, dotInterval), 0f)
        } else if (stroke.shapeType == ShapeType.DASHED_LINE) {
            val dashLen = max(stroke.strokeWidth * 3f, 18f)
            val dashGap = max(stroke.strokeWidth * 2f, 12f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.pathEffect = DashPathEffect(floatArrayOf(dashLen, dashGap), 0f)
        } else {
            paint.strokeCap = Paint.Cap.ROUND
            paint.pathEffect = null
        }

        canvas.drawPath(stroke.getPath(), paint)
        paint.pathEffect = null
    }

    private fun drawBackgroundTemplate(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Draw Solid Canvas Background Color
        canvas.drawColor(canvasBackgroundColor)

        if (patternType == PatternType.NONE) return

        // Compute contrast for dark vs light background
        val r = Color.red(canvasBackgroundColor) / 255.0
        val g = Color.green(canvasBackgroundColor) / 255.0
        val b = Color.blue(canvasBackgroundColor) / 255.0
        val isDark = (0.299 * r + 0.587 * g + 0.114 * b) < 0.5

        val lineRuleColor = if (isDark) Color.argb(85, 226, 232, 240) else Color.parseColor("#BFDBFE")
        val gridMinorColor = if (isDark) Color.argb(60, 255, 255, 255) else Color.parseColor("#E2E8F0")
        val gridMajorColor = if (isDark) Color.argb(120, 255, 255, 255) else Color.parseColor("#CBD5E1")
        val marginRedColor = if (isDark) Color.parseColor("#F43F5E") else Color.parseColor("#EF4444")
        val dotColor = if (isDark) Color.argb(110, 255, 255, 255) else Color.parseColor("#94A3B8")

        when (patternType) {
            PatternType.NONE -> {
                // Solid background only
            }

            PatternType.LINED_NOTEBOOK_MARGIN -> {
                // 1. Horizontal ruled notebook lines
                templateGridPaint.color = lineRuleColor
                templateGridPaint.strokeWidth = 1.3f
                templateGridPaint.style = Paint.Style.STROKE
                val lineSpacing = 44f * scaleFactor
                val startY = (transY % lineSpacing + lineSpacing) % lineSpacing

                var y = startY
                while (y < h) {
                    canvas.drawLine(0f, y, w, y, templateGridPaint)
                    y += lineSpacing
                }

                // 2. Top Header Margin Line
                val headerY = 76f * scaleFactor + transY
                templateMarginPaint.color = marginRedColor
                templateMarginPaint.strokeWidth = 2.0f
                if (headerY in 0f..h) {
                    canvas.drawLine(0f, headerY, w, headerY, templateMarginPaint)
                }

                // 3. Vertical Left Margin Line (Classic Red Margin)
                val marginX = 80f * scaleFactor + transX
                if (marginX in 0f..w) {
                    templateMarginPaint.strokeWidth = 2.5f
                    canvas.drawLine(marginX, 0f, marginX, h, templateMarginPaint)

                    // Secondary thin margin line (classic school notebook)
                    val marginX2 = marginX - (4f * scaleFactor)
                    if (marginX2 in 0f..w) {
                        templateMarginPaint.strokeWidth = 1.0f
                        canvas.drawLine(marginX2, 0f, marginX2, h, templateMarginPaint)
                    }
                }
            }

            PatternType.LINED_RULED -> {
                // Continuous horizontal ruled lines across canvas without vertical margin
                templateGridPaint.color = lineRuleColor
                templateGridPaint.strokeWidth = 1.3f
                templateGridPaint.style = Paint.Style.STROKE
                val lineSpacing = 44f * scaleFactor
                val startY = (transY % lineSpacing + lineSpacing) % lineSpacing

                var y = startY
                while (y < h) {
                    canvas.drawLine(0f, y, w, y, templateGridPaint)
                    y += lineSpacing
                }
            }

            PatternType.GRID -> {
                // Math graph paper with major & minor grid lines
                templateGridPaint.style = Paint.Style.STROKE
                val gridSpacing = 36f * scaleFactor
                val startX = (transX % gridSpacing + gridSpacing) % gridSpacing
                val startY = (transY % gridSpacing + gridSpacing) % gridSpacing

                var x = startX
                while (x < w) {
                    val worldX = (x - transX) / scaleFactor
                    val isMajor = kotlin.math.abs(Math.round(worldX)) % 180 < 3
                    templateGridPaint.color = if (isMajor) gridMajorColor else gridMinorColor
                    templateGridPaint.strokeWidth = if (isMajor) 2.0f else 1.0f
                    canvas.drawLine(x, 0f, x, h, templateGridPaint)
                    x += gridSpacing
                }

                var y = startY
                while (y < h) {
                    val worldY = (y - transY) / scaleFactor
                    val isMajor = kotlin.math.abs(Math.round(worldY)) % 180 < 3
                    templateGridPaint.color = if (isMajor) gridMajorColor else gridMinorColor
                    templateGridPaint.strokeWidth = if (isMajor) 2.0f else 1.0f
                    canvas.drawLine(0f, y, w, y, templateGridPaint)
                    y += gridSpacing
                }
            }

            PatternType.SMALL_GRID -> {
                // Compact small square grid (fine squares with NO giant blocks)
                templateGridPaint.style = Paint.Style.STROKE
                val gridSpacing = 18f * scaleFactor
                val startX = (transX % gridSpacing + gridSpacing) % gridSpacing
                val startY = (transY % gridSpacing + gridSpacing) % gridSpacing

                val fineGridColor = if (isDark) Color.argb(55, 255, 255, 255) else Color.parseColor("#E2E8F0")
                templateGridPaint.color = fineGridColor
                templateGridPaint.strokeWidth = 1.0f

                var x = startX
                while (x < w) {
                    canvas.drawLine(x, 0f, x, h, templateGridPaint)
                    x += gridSpacing
                }

                var y = startY
                while (y < h) {
                    canvas.drawLine(0f, y, w, y, templateGridPaint)
                    y += gridSpacing
                }
            }

            PatternType.DOTTED -> {
                // Dot matrix for diagrams & bullet notes
                templateGridPaint.color = dotColor
                templateGridPaint.style = Paint.Style.FILL
                val dotSpacing = 44f * scaleFactor
                val startX = (transX % dotSpacing + dotSpacing) % dotSpacing
                val startY = (transY % dotSpacing + dotSpacing) % dotSpacing

                var x = startX
                while (x < w) {
                    var y = startY
                    while (y < h) {
                        canvas.drawCircle(x, y, 2.5f, templateGridPaint)
                        y += dotSpacing
                    }
                    x += dotSpacing
                }
                templateGridPaint.style = Paint.Style.STROKE
            }

            PatternType.ISOMETRIC -> {
                // Isometric 3D triangular perspective grid
                templateGridPaint.color = dotColor
                templateGridPaint.style = Paint.Style.FILL
                val isoSpacing = 44f * scaleFactor
                val rowH = (isoSpacing * 0.8660254f) // sqrt(3)/2
                val startRow = (transY % rowH + rowH) % rowH
                var rowIndex = (transY / rowH).toInt()
                var y = startRow
                while (y < h) {
                    val xOffset = if (kotlin.math.abs(rowIndex) % 2 == 1) isoSpacing / 2f else 0f
                    val startX = ((transX + xOffset) % isoSpacing + isoSpacing) % isoSpacing
                    var x = startX
                    while (x < w) {
                        canvas.drawCircle(x, y, 2.5f, templateGridPaint)
                        x += isoSpacing
                    }
                    y += rowH
                    rowIndex++
                }
                templateGridPaint.style = Paint.Style.STROKE
            }

            PatternType.MUSIC_STAFF -> {
                // 5-line musical staves
                templateGridPaint.color = lineRuleColor
                templateGridPaint.strokeWidth = 1.2f
                templateGridPaint.style = Paint.Style.STROKE
                val staffLineGap = 12f * scaleFactor
                val staffTotalH = staffLineGap * 4
                val staffGap = 46f * scaleFactor
                val groupH = staffTotalH + staffGap
                val startGroupY = (transY % groupH + groupH) % groupH
                var gy = startGroupY
                while (gy < h) {
                    for (line in 0..4) {
                        val ly = gy + line * staffLineGap
                        if (ly in 0f..h) {
                            canvas.drawLine(0f, ly, w, ly, templateGridPaint)
                        }
                    }
                    gy += groupH
                }
            }

            PatternType.HEXAGONAL -> {
                // Chemistry honeycomb hexagonal matrix
                templateGridPaint.color = dotColor
                templateGridPaint.style = Paint.Style.FILL
                val hexR = 30f * scaleFactor
                val hexW = hexR * 1.7320508f
                val hexH = hexR * 1.5f
                val startY = (transY % hexH + hexH) % hexH
                var rowIndex = (transY / hexH).toInt()
                var y = startY
                while (y < h) {
                    val xOffset = if (kotlin.math.abs(rowIndex) % 2 == 1) hexW / 2f else 0f
                    val startX = ((transX + xOffset) % hexW + hexW) % hexW
                    var x = startX
                    while (x < w) {
                        canvas.drawCircle(x, y, 2.2f, templateGridPaint)
                        x += hexW
                    }
                    y += hexH
                    rowIndex++
                }
                templateGridPaint.style = Paint.Style.STROKE
            }
        }
    }

    // Public Image Action Menu (Redesigned Custom Styled Dialog)
    fun showImageHamburgerMenu(image: WhiteboardImage) {
        val dialog = android.app.Dialog(context)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_image_actions)
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)

        val ivThumb = dialog.findViewById<android.widget.ImageView>(R.id.ivActionThumb)
        val tvDimensions = dialog.findViewById<android.widget.TextView>(R.id.tvActionDimensions)
        val btnClose = dialog.findViewById<android.widget.ImageButton>(R.id.btnActionClose)

        val btnPreset50 = dialog.findViewById<android.widget.Button>(R.id.btnPreset50)
        val btnPreset75 = dialog.findViewById<android.widget.Button>(R.id.btnPreset75)
        val btnPreset100 = dialog.findViewById<android.widget.Button>(R.id.btnPreset100)
        val btnPreset150 = dialog.findViewById<android.widget.Button>(R.id.btnPreset150)
        val btnPresetFit = dialog.findViewById<android.widget.Button>(R.id.btnPresetFit)

        val rowDuplicate = dialog.findViewById<View>(R.id.rowDuplicate)
        val rowRotate = dialog.findViewById<View>(R.id.rowRotate)
        val rowBringFront = dialog.findViewById<View>(R.id.rowBringFront)
        val rowSendBack = dialog.findViewById<View>(R.id.rowSendBack)
        val rowDelete = dialog.findViewById<View>(R.id.rowDelete)

        ivThumb.setImageBitmap(image.bitmap)
        tvDimensions.text = "${image.width.toInt()} × ${image.height.toInt()} px"

        btnClose.setOnClickListener { dialog.dismiss() }

        fun applyPresetScale(targetW: Float) {
            val aspect = image.bitmap.width.toFloat() / max(1, image.bitmap.height).toFloat()
            val newW = targetW.coerceIn(100f, 3500f)
            val newH = newW / aspect
            image.width = newW
            image.height = newH
            tvDimensions.text = "${newW.toInt()} × ${newH.toInt()} px"
            invalidate()
        }

        val baseW = image.bitmap.width.toFloat().coerceAtMost(600f)
        btnPreset50.setOnClickListener { applyPresetScale(baseW * 0.5f) }
        btnPreset75.setOnClickListener { applyPresetScale(baseW * 0.75f) }
        btnPreset100.setOnClickListener { applyPresetScale(baseW) }
        btnPreset150.setOnClickListener { applyPresetScale(baseW * 1.5f) }
        btnPresetFit.setOnClickListener { applyPresetScale(width * 0.85f) }

        rowDuplicate.setOnClickListener {
            duplicateImage(image)
            dialog.dismiss()
        }

        rowRotate.setOnClickListener {
            rotateImage90(image)
            dialog.dismiss()
        }

        rowBringFront.setOnClickListener {
            bringImageToFront(image)
            dialog.dismiss()
        }

        rowSendBack.setOnClickListener {
            sendImageToBack(image)
            dialog.dismiss()
        }

        rowDelete.setOnClickListener {
            deleteImage(image)
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun rotateImage90(image: WhiteboardImage) {
        val oldW = image.width
        val oldH = image.height
        image.width = oldH
        image.height = oldW
        val matrix = android.graphics.Matrix().apply { postRotate(90f) }
        image.bitmap = Bitmap.createBitmap(image.bitmap, 0, 0, image.bitmap.width, image.bitmap.height, matrix, true)
        invalidate()
    }

    private fun duplicateImage(image: WhiteboardImage) {
        val clone = WhiteboardImage(
            bitmap = image.bitmap,
            x = image.x + 40f,
            y = image.y + 40f,
            width = image.width,
            height = image.height,
            rotation = image.rotation,
            isSelected = true
        )
        image.isSelected = false
        images.add(clone)
        selectedImage = clone
        undoStack.add(CanvasAction.AddImage(clone))
        redoStack.clear()
        invalidate()
    }

    private fun deleteImage(image: WhiteboardImage) {
        images.remove(image)
        if (selectedImage == image) {
            selectedImage = null
        }
        undoStack.add(CanvasAction.RemoveImage(image))
        redoStack.clear()
        invalidate()
    }

    private fun resetImageSize(image: WhiteboardImage) {
        val maxDim = 600f
        val scale = min(maxDim / image.bitmap.width, maxDim / image.bitmap.height).coerceAtMost(1.0f)
        image.width = image.bitmap.width * scale
        image.height = image.bitmap.height * scale
        invalidate()
    }

    private fun bringImageToFront(image: WhiteboardImage) {
        if (images.remove(image)) {
            images.add(image)
            invalidate()
        }
    }

    private fun sendImageToBack(image: WhiteboardImage) {
        if (images.remove(image)) {
            images.add(0, image)
            invalidate()
        }
    }

    // Public Canvas API
    fun undo() {
        if (undoStack.isEmpty()) return
        clearPendingHandwriting()
        val action = undoStack.removeAt(undoStack.size - 1)
        redoStack.add(action)

        when (action) {
            is CanvasAction.AddStroke -> {
                strokes.remove(action.stroke)
            }
            is CanvasAction.RemoveStrokes -> {
                strokes.addAll(action.strokes)
            }
            is CanvasAction.ReplaceStrokes -> {
                strokes.removeAll(action.added.toSet())
                strokes.addAll(action.removed)
            }
            is CanvasAction.AddImage -> {
                images.remove(action.image)
                if (selectedImage == action.image) selectedImage = null
            }
            is CanvasAction.RemoveImage -> {
                images.add(action.image)
                action.image.isSelected = true
                selectedImage = action.image
            }
            is CanvasAction.TransformImage -> {
                action.image.x = action.oldX
                action.image.y = action.oldY
                action.image.width = action.oldW
                action.image.height = action.oldH
                action.image.rotation = action.oldRot
                action.image.srcCropRect.set(action.oldCropRect)
                selectedImage?.isSelected = false
                selectedImage = action.image
                action.image.isSelected = true
            }
            is CanvasAction.AddText -> {
                texts.remove(action.textItem)
                if (selectedText == action.textItem) selectedText = null
            }
            is CanvasAction.RemoveText -> {
                texts.add(action.textItem)
                selectedText?.isSelected = false
                action.textItem.isSelected = true
                selectedText = action.textItem
            }
            is CanvasAction.TransformText -> {
                action.textItem.x = action.oldX
                action.textItem.y = action.oldY
                action.textItem.width = action.oldW
                action.textItem.height = action.oldH
                action.textItem.fontSize = action.oldFontSize
                action.textItem.rotation = action.oldRot
                selectedText?.isSelected = false
                selectedText = action.textItem
                action.textItem.isSelected = true
            }
            is CanvasAction.EditTextContent -> {
                action.textItem.text = action.oldText
                action.textItem.width = action.oldW
                action.textItem.height = action.oldH
            }
            is CanvasAction.ConvertStrokesToText -> {
                texts.remove(action.addedText)
                if (selectedText == action.addedText) selectedText = null
                strokes.addAll(action.removedStrokes)
            }
            is CanvasAction.ClearAll -> {
                strokes.addAll(action.strokes)
                images.addAll(action.images)
                texts.addAll(action.texts)
            }
            is CanvasAction.AddStrokesAndImages -> {
                strokes.removeAll(action.strokes.toSet())
                images.removeAll(action.images.toSet())
                texts.removeAll(action.texts.toSet())
                activeSelectionGroup = null
            }
            is CanvasAction.RemoveStrokesAndImages -> {
                strokes.addAll(action.strokes)
                images.addAll(action.images)
                texts.addAll(action.texts)
                val grp = WhiteboardSelectionGroup(action.strokes.toMutableList(), action.images.toMutableList(), action.texts.toMutableList())
                grp.calculateBounds()
                activeSelectionGroup = grp
            }
            is CanvasAction.TransformGroup -> {
                for ((target, oldCopy) in action.oldStrokes) {
                    target.restoreFrom(oldCopy)
                }
                for (state in action.oldImages) {
                    state.image.x = state.x
                    state.image.y = state.y
                    state.image.width = state.width
                    state.image.height = state.height
                    state.image.rotation = state.rotation
                    state.image.srcCropRect.set(state.srcCropRect)
                }
                for (state in action.oldTexts) {
                    state.textItem.text = state.text
                    state.textItem.x = state.x
                    state.textItem.y = state.y
                    state.textItem.width = state.width
                    state.textItem.height = state.height
                    state.textItem.fontSize = state.fontSize
                    state.textItem.rotation = state.rotation
                }
                activeSelectionGroup?.calculateBounds()
            }
        }
        ConnectorHelper.syncAllConnectors(strokes, texts, images)
        invalidate()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        clearPendingHandwriting()
        val action = redoStack.removeAt(redoStack.size - 1)
        undoStack.add(action)

        when (action) {
            is CanvasAction.AddStroke -> {
                strokes.add(action.stroke)
            }
            is CanvasAction.RemoveStrokes -> {
                strokes.removeAll(action.strokes.toSet())
            }
            is CanvasAction.ReplaceStrokes -> {
                strokes.removeAll(action.removed.toSet())
                strokes.addAll(action.added)
            }
            is CanvasAction.AddImage -> {
                images.add(action.image)
                action.image.isSelected = true
                selectedImage = action.image
            }
            is CanvasAction.RemoveImage -> {
                images.remove(action.image)
                if (selectedImage == action.image) selectedImage = null
            }
            is CanvasAction.TransformImage -> {
                action.image.x = action.newX
                action.image.y = action.newY
                action.image.width = action.newW
                action.image.height = action.newH
                action.image.rotation = action.newRot
                action.image.srcCropRect.set(action.newCropRect)
                selectedImage?.isSelected = false
                selectedImage = action.image
                action.image.isSelected = true
            }
            is CanvasAction.AddText -> {
                texts.add(action.textItem)
                selectedText?.isSelected = false
                action.textItem.isSelected = true
                selectedText = action.textItem
            }
            is CanvasAction.RemoveText -> {
                texts.remove(action.textItem)
                if (selectedText == action.textItem) selectedText = null
            }
            is CanvasAction.TransformText -> {
                action.textItem.x = action.newX
                action.textItem.y = action.newY
                action.textItem.width = action.newW
                action.textItem.height = action.newH
                action.textItem.fontSize = action.newFontSize
                action.textItem.rotation = action.newRot
                selectedText?.isSelected = false
                selectedText = action.textItem
                action.textItem.isSelected = true
            }
            is CanvasAction.EditTextContent -> {
                action.textItem.text = action.newText
                action.textItem.width = action.newW
                action.textItem.height = action.newH
            }
            is CanvasAction.ConvertStrokesToText -> {
                strokes.removeAll(action.removedStrokes.toSet())
                texts.add(action.addedText)
            }
            is CanvasAction.AddStrokesAndImages -> {
                strokes.addAll(action.strokes)
                images.addAll(action.images)
                texts.addAll(action.texts)
                val grp = WhiteboardSelectionGroup(action.strokes.toMutableList(), action.images.toMutableList(), action.texts.toMutableList())
                grp.calculateBounds()
                activeSelectionGroup = grp
            }
            is CanvasAction.RemoveStrokesAndImages -> {
                strokes.removeAll(action.strokes.toSet())
                images.removeAll(action.images.toSet())
                texts.removeAll(action.texts.toSet())
                activeSelectionGroup = null
            }
            is CanvasAction.TransformGroup -> {
                for ((target, newCopy) in action.newStrokes) {
                    target.restoreFrom(newCopy)
                }
                for (state in action.newImages) {
                    state.image.x = state.x
                    state.image.y = state.y
                    state.image.width = state.width
                    state.image.height = state.height
                    state.image.rotation = state.rotation
                    state.image.srcCropRect.set(state.srcCropRect)
                }
                for (state in action.newTexts) {
                    state.textItem.text = state.text
                    state.textItem.x = state.x
                    state.textItem.y = state.y
                    state.textItem.width = state.width
                    state.textItem.height = state.height
                    state.textItem.fontSize = state.fontSize
                    state.textItem.rotation = state.rotation
                }
                activeSelectionGroup?.calculateBounds()
            }
            is CanvasAction.ClearAll -> {
                strokes.clear()
                images.clear()
                texts.clear()
                selectedImage = null
                selectedText = null
                activeSelectionGroup = null
            }
        }
        ConnectorHelper.syncAllConnectors(strokes, texts, images)
        invalidate()
    }

    fun clearCanvas() {
        clearPendingHandwriting()
        if (strokes.isEmpty() && images.isEmpty() && texts.isEmpty()) return
        val savedStrokes = strokes.toList()
        val savedImages = images.toList()
        val savedTexts = texts.toList()
        undoStack.add(CanvasAction.ClearAll(savedStrokes, savedImages, savedTexts))
        redoStack.clear()

        strokes.clear()
        images.clear()
        texts.clear()
        selectedImage?.isSelected = false
        selectedImage = null
        selectedText?.isSelected = false
        selectedText = null
        activeSelectionGroup = null
        invalidate()
    }

    fun clearSelection() {
        activeSelectionGroup = null
        selectedImage?.isSelected = false
        selectedImage = null
        selectedText?.isSelected = false
        selectedText = null
        invalidate()
    }

    fun addImageAtCenter(bitmap: Bitmap) {
        val trimmedBitmap = com.techno.whiteboard.elements.ExcalidrawLibraryParser.trimTransparentBorders(bitmap, 4)
        val centerX = width / 2f
        val centerY = height / 2f
        val worldCenter = screenToWorld(centerX, centerY)

        // Calculate aspect ratio: max initial dimension 220px for icons/stickers, 600px for large photos
        val maxDim = if (trimmedBitmap.width <= 400 && trimmedBitmap.height <= 400) 220f else 600f
        val scale = min(maxDim / trimmedBitmap.width, maxDim / trimmedBitmap.height).coerceAtMost(1.0f)
        val w = trimmedBitmap.width * scale
        val h = trimmedBitmap.height * scale

        selectedImage?.isSelected = false

        val image = WhiteboardImage(
            bitmap = trimmedBitmap,
            x = worldCenter.x,
            y = worldCenter.y,
            width = w,
            height = h,
            isSelected = true
        )
        images.add(image)
        selectedImage = image
        undoStack.add(CanvasAction.AddImage(image))
        redoStack.clear()
        invalidate()
    }

    /**
     * Inserts rendered document pages onto the canvas as independent movable/resizable/croppable
     * [WhiteboardImage] objects arranged in a row, grid, or stack, and fits them into view.
     */
    fun addImportedDocumentPages(
        bitmaps: List<Bitmap>,
        arrangeMode: com.techno.whiteboard.pdf.ImportArrangeMode
    ) {
        if (bitmaps.isEmpty()) return
        val center = screenToWorld(width / 2f, height / 2f)
        val maxPageDim = 680f
        val widths = mutableListOf<Float>()
        val heights = mutableListOf<Float>()
        for (bmp in bitmaps) {
            val scale = min(maxPageDim / max(1, bmp.width), maxPageDim / max(1, bmp.height)).coerceAtMost(1.0f)
            widths.add(bmp.width * scale)
            heights.add(bmp.height * scale)
        }
        val positions = com.techno.whiteboard.pdf.DocumentImportParser.computeArrangeOffsets(
            widths = widths,
            heights = heights,
            mode = arrangeMode,
            centerX = center.x,
            centerY = center.y
        )
        selectedImage?.isSelected = false
        selectedText?.isSelected = false
        selectedText = null
        activeSelectionGroup = null

        val added = mutableListOf<WhiteboardImage>()
        for (i in bitmaps.indices) {
            val img = WhiteboardImage(
                bitmap = bitmaps[i],
                x = positions[i].x,
                y = positions[i].y,
                width = widths[i],
                height = heights[i],
                isSelected = (i == 0),
                isDocumentPage = true,
                isLocked = true
            )
            images.add(img)
            added.add(img)
        }
        selectedImage = added.firstOrNull()
        undoStack.add(CanvasAction.AddStrokesAndImages(emptyList(), added))
        redoStack.clear()
        if (added.size > 1) {
            fitContentToScreen()
        } else {
            invalidate()
        }
    }

    fun getZoomFactor(): Float = scaleFactor

    fun setZoomFactor(newScale: Float, focusX: Float = width / 2f, focusY: Float = height / 2f) {
        val targetScale = newScale.coerceIn(0.2f, 5.0f)
        val cx = if (focusX <= 0f && width > 0) width / 2f else focusX
        val cy = if (focusY <= 0f && height > 0) height / 2f else focusY
        transX = cx - (cx - transX) * (targetScale / scaleFactor)
        transY = cy - (cy - transY) * (targetScale / scaleFactor)
        scaleFactor = targetScale
        updateMatrix()
        invalidate()
        onZoomChangeListener?.invoke(scaleFactor)
    }

    fun zoomIn(step: Float = 1.25f) {
        setZoomFactor(scaleFactor * step)
    }

    fun zoomOut(step: Float = 1.25f) {
        setZoomFactor(scaleFactor / step)
    }

    fun resetView() {
        transX = 0f
        transY = 0f
        scaleFactor = 1.0f
        updateMatrix()
        invalidate()
        onZoomChangeListener?.invoke(scaleFactor)
    }

    fun fitContentToScreen() {
        if (strokes.isEmpty() && images.isEmpty()) {
            resetView()
            return
        }
        val bounds = RectF()
        var hasContent = false
        for (stroke in strokes) {
            val r = RectF()
            stroke.getPath().computeBounds(r, true)
            if (!hasContent) {
                bounds.set(r)
                hasContent = true
            } else {
                bounds.union(r)
            }
        }
        for (img in images) {
            val halfW = img.width / 2f
            val halfH = img.height / 2f
            val r = RectF(img.x - halfW, img.y - halfH, img.x + halfW, img.y + halfH)
            if (!hasContent) {
                bounds.set(r)
                hasContent = true
            } else {
                bounds.union(r)
            }
        }
        for (txt in texts) {
            val r = txt.getDstRect()
            if (!hasContent) {
                bounds.set(r)
                hasContent = true
            } else {
                bounds.union(r)
            }
        }
        pdfBitmap?.let { bmp ->
            val r = RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat())
            if (!hasContent) {
                bounds.set(r)
                hasContent = true
            } else {
                bounds.union(r)
            }
        }
        if (hasContent && width > 0 && height > 0 && bounds.width() > 0 && bounds.height() > 0) {
            val padding = 60f
            val scaleX = (width - padding * 2) / bounds.width()
            val scaleY = (height - padding * 2) / bounds.height()
            val targetScale = minOf(scaleX, scaleY).coerceIn(0.2f, 3.0f)
            scaleFactor = targetScale
            transX = (width - bounds.width() * targetScale) / 2f - bounds.left * targetScale
            transY = (height - bounds.height() * targetScale) / 2f - bounds.top * targetScale
            updateMatrix()
            invalidate()
            onZoomChangeListener?.invoke(scaleFactor)
        } else {
            resetView()
        }
    }

    /**
     * Fits the currently loaded [pdfBitmap] cleanly inside the visible viewport,
     * leaving safe margins for top PDF bar, side toolbar, and bottom toolbars.
     */
    fun fitPdfToScreen(
        topInsetPx: Float = 72f * resources.displayMetrics.density,
        bottomInsetPx: Float = 78f * resources.displayMetrics.density,
        sideInsetPx: Float = 60f * resources.displayMetrics.density
    ) {
        val bmp = pdfBitmap ?: return
        if (width <= 0 || height <= 0 || bmp.width <= 0 || bmp.height <= 0) {
            post {
                if (pdfBitmap === bmp && width > 0 && height > 0) {
                    fitPdfToScreen(topInsetPx, bottomInsetPx, sideInsetPx)
                }
            }
            return
        }
        val availW = (width - sideInsetPx * 2f).coerceAtLeast(100f)
        val availH = (height - topInsetPx - bottomInsetPx).coerceAtLeast(100f)
        val targetScale = minOf(availW / bmp.width.toFloat(), availH / bmp.height.toFloat()).coerceIn(0.15f, 3.0f)
        scaleFactor = targetScale
        transX = (width - bmp.width * targetScale) / 2f
        transY = topInsetPx + (availH - bmp.height * targetScale) / 2f
        updateMatrix()
        invalidate()
        onZoomChangeListener?.invoke(scaleFactor)
    }

    fun replaceAllStrokesForPageSwitch(newStrokes: List<DrawingStroke>): List<DrawingStroke> {
        val previous = strokes.map { it.deepCopy() }
        strokes.clear()
        strokes.addAll(newStrokes.map { it.deepCopy() })
        activeStrokes.clear()
        undoStack.clear()
        redoStack.clear()
        clearPendingHandwriting()
        invalidate()
        return previous
    }

    fun exportToBitmap(scale: Float = 1f): Bitmap {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val maxDim = 4096f
        val clampedScale = scale.coerceIn(0.5f, 3f)
        val effScale = minOf(clampedScale, maxDim / safeW, maxDim / safeH).coerceAtLeast(0.5f)
        val outW = (safeW * effScale).toInt().coerceAtLeast(1)
        val outH = (safeH * effScale).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(effScale, effScale)
        draw(c)
        return bmp
    }
}
