package com.techno.whiteboard

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import kotlin.math.abs
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.techno.whiteboard.canvas.WhiteboardCanvasView
import com.techno.whiteboard.update.AppUpdateManager
import com.techno.whiteboard.update.RemoteVersionInfo
import com.techno.whiteboard.update.UpdateCheckResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import com.techno.whiteboard.model.EraserMode
import com.techno.whiteboard.model.PatternType
import com.techno.whiteboard.model.PenStyle
import com.techno.whiteboard.model.ScoreboardManager
import com.techno.whiteboard.model.ScoreboardMode
import com.techno.whiteboard.model.ShapeType
import com.techno.whiteboard.model.SplitMode
import com.techno.whiteboard.elements.ElementsDialog
import com.techno.whiteboard.elements.ElementsManager
import com.techno.whiteboard.elements.Floating3DModelView
import com.techno.whiteboard.elements.OnlineAssetMode
import com.techno.whiteboard.elements.OnlineAssetsSearchDialog
import com.techno.whiteboard.elements.Sketchfab3DDialog
import com.techno.whiteboard.elements.SketchfabModelItem
import com.techno.whiteboard.elements.SvgRasterizer
import com.techno.whiteboard.model.TemplateType
import com.techno.whiteboard.model.ToolType
import com.techno.whiteboard.pdf.PdfAnnotationHelper
import com.techno.whiteboard.search.FloatingBrowserView
import com.techno.whiteboard.search.ImageSearchDialog
import com.techno.whiteboard.ui.FloatingScoreboardView
import com.techno.whiteboard.ui.FloatingTimerView
import com.techno.whiteboard.ui.SplitBoardContainer
import com.techno.whiteboard.ui.TooltipHelper
import kotlinx.coroutines.launch
import java.io.OutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var splitBoardContainer: SplitBoardContainer
    private lateinit var flFloating3DContainer: FrameLayout
    private val active3DModels = mutableListOf<Floating3DModelView>()
    private var activeSketchfabDialog: Sketchfab3DDialog? = null
    private var activeOnlineAssetsDialog: OnlineAssetsSearchDialog? = null
    private lateinit var flFloatingBrowserContainer: FrameLayout
    private lateinit var flFloatingTimerContainer: FrameLayout
    private var activeTimerView: FloatingTimerView? = null
    private lateinit var flFloatingScoreboardContainer: FrameLayout
    private var activeScoreboardView: FloatingScoreboardView? = null
    private var isAndyAdminUnlocked = false
    private var flSplashScreenOverlay: FrameLayout? = null
    private var ivSplashLogo: ImageView? = null

    // Top / Side Toolbars
    private lateinit var llGlobalToolbar: com.techno.whiteboard.ui.DraggableEdgeToolbarLayout
    private lateinit var ivGlobalToolbarDragHandle: View
    private lateinit var btnGlobalCollapse: ImageButton
    private lateinit var llGlobalToolbarCollapsed: FrameLayout
    private lateinit var ivGlobalExpandChevron: ImageView
    private lateinit var viewCollapsedActiveDot: View
    private var isSideToolbarCollapsed: Boolean = false
    private var activeSidebarPopoverAnchor: View? = null
    private lateinit var llSplitTopToolbar: LinearLayout
    private lateinit var tvSplitModeTitle: TextView
    private lateinit var btnSplitModeSelect: View
    private lateinit var btnSplitBrowserMenu: View
    private lateinit var btnSplitToolbarsToggle: View
    private lateinit var tvSplitToolbarsStatus: TextView
    private lateinit var ivSplitToolbarsIcon: ImageView
    private lateinit var btnSplitActiveZoneToggle: View
    private lateinit var viewSplitZoneDot: View
    private lateinit var tvSplitActiveZoneLabel: TextView
    private lateinit var btnSplitTemplates: ImageButton
    private lateinit var btnSplitClearAll: ImageButton
    private lateinit var btnSplitExitToFull: View

    // Unified Single Bottom Toolbar
    private lateinit var llUnifiedBottomToolbar: LinearLayout
    private lateinit var tvUnifiedActiveZoneBadge: TextView
    private lateinit var btnUnifiedPen: ImageButton
    private lateinit var viewUnifiedColorDot: View
    private lateinit var btnUnifiedHighlighter: ImageButton
    private lateinit var btnUnifiedEraser: ImageButton
    private lateinit var btnUnifiedShapes: ImageButton
    private lateinit var btnUnifiedHand: ImageButton
    private lateinit var btnUnifiedElements: ImageButton
    private lateinit var btnUnifiedUndo: ImageButton
    private lateinit var btnUnifiedRedo: ImageButton
    private lateinit var btnUnifiedClear: ImageButton
    private lateinit var viewUnifiedSplitDivider: View
    private lateinit var btnUnifiedToolbarsToggle: ImageButton

    // Bottom Right Zoom Controls
    private lateinit var llBottomRightZoomControls: com.techno.whiteboard.ui.DraggableZoomLayout
    private lateinit var btnZoomCollapse: ImageButton
    private lateinit var btnZoomOut: ImageButton
    private lateinit var tvZoomPercent: TextView
    private lateinit var btnZoomIn: ImageButton
    private lateinit var btnZoomReset: ImageButton
    private lateinit var llZoomUnhideOption: LinearLayout
    private lateinit var btnZoomExpand: ImageButton
    private var tvZoomPillPercent: TextView? = null
    private var llTodayDateCorner: LinearLayout? = null

    // Top PDF Navigation Bar
    private lateinit var llPdfControls: LinearLayout
    private lateinit var tvPdfPageIndicator: TextView
    private lateinit var btnPdfPrev: Button
    private lateinit var btnPdfNext: Button
    private lateinit var btnPdfLayoutToggle: TextView
    private lateinit var btnPdfClose: ImageButton

    private lateinit var pdfHelper: PdfAnnotationHelper
    private var pdfRenderJob: kotlinx.coroutines.Job? = null
    private val pdfPageAnnotations = mutableMapOf<Int, List<com.techno.whiteboard.model.DrawingStroke>>()
    private var lastDisplayedPdfPageIndex: Int = -1
    private var didAutoSwitchPdfDarkInk: Boolean = false

    // Active floating browser instances
    private val activeBrowsers = mutableListOf<FloatingBrowserView>()

    private var currentHandToolType: ToolType = ToolType.PAN_ZOOM
    private var lastHandClickTime = 0L
    private val handDoubleClickHandler = Handler(Looper.getMainLooper())
    private var pendingHandSingleClickRunnable: Runnable? = null

    // Quick colors for unified toolbar
    private val quickColors = intArrayOf(
        Color.WHITE,
        Color.parseColor("#EF4444"), // Red
        Color.parseColor("#3B82F6"), // Blue
        Color.parseColor("#10B981"), // Green
        Color.parseColor("#FBBF24"), // Yellow
        Color.BLACK
    )
    private var unifiedColorIndex = 0
    private var toolbarScale = 1.0f
    private var splitTopToolbarScale = 1.0f
    private var splitTopToolbarAlign = "center"
    private var topToolbarSide = "left"
    private var topToolbarVerticalAlign = "top"
    val currentToolbarSide: String get() = topToolbarSide
    private var timerScale = 1.0f

    // Multi-format Document picker (PDF, DOCX, XLSX/CSV, PPTX)
    private val openDocumentLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            handleSelectedDocument(uri)
        }
    }

    private var activeElementsDialog: ElementsDialog? = null
    private var pendingInstallApkFile: File? = null

    private val unknownSourcesPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val apkFile = pendingInstallApkFile
            if (AppUpdateManager.canInstallPackages(this) && apkFile != null && apkFile.exists()) {
                pendingInstallApkFile = null
                startActivity(AppUpdateManager.buildInstallApkIntent(this, apkFile))
            }
        }

    // Elements Excalidraw library picker (.excalidrawlib, .json)
    private val importLibraryLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val libName = ElementsManager.importLibraryFromUri(this, uri)
            if (libName != null) {
                activeElementsDialog?.refreshIconsData()
            } else {
            }
        }
    }

    // Elements 3D model picker (.glb, .obj)
    private val import3DLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.openInputStream(uri)?.use { inputStream ->
                    val bytes = inputStream.readBytes()
                    val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    activeElementsDialog?.loadCustomGLBIntoViewer(base64)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        hideSystemUI()

        pdfHelper = PdfAnnotationHelper(this)

        initViews()
        setupListeners()
        loadSavedTheme()
        applySavedToolDefaults()
        updateLayoutForSplitMode(splitBoardContainer.splitMode)
        setupSplashScreen()
        scheduleStartupUpdateCheck()
    }

    private fun scheduleStartupUpdateCheck() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(AppUpdateManager.KEY_AUTO_CHECK_ENABLED, true)) return

        val splashEnabled = prefs.getBoolean(KEY_SPLASH_ENABLED, true)
        val initialDelayMs = if (splashEnabled) {
            prefs.getLong(KEY_SPLASH_DURATION, 1500L) + 800L
        } else {
            1000L
        }

        lifecycleScope.launch {
            delay(initialDelayMs)
            if (isFinishing || isDestroyed) return@launch
            val includeBeta = prefs.getBoolean(AppUpdateManager.KEY_BETA_UPDATES_ENABLED, false)
            when (val result = AppUpdateManager.checkForUpdate(includeBeta = includeBeta)) {
                is UpdateCheckResult.Available -> {
                    if (!isFinishing && !isDestroyed &&
                        AppUpdateManager.shouldShowStartupPrompt(result.info.versionCode, prefs)
                    ) {
                        showAppUpdateDialog(result.info)
                    }
                }
                else -> {}
            }
        }
    }

    private fun setupSplashScreen() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val splashEnabled = prefs.getBoolean(KEY_SPLASH_ENABLED, true)
        val splashDuration = prefs.getLong(KEY_SPLASH_DURATION, 1500L)

        val flSplash = flSplashScreenOverlay ?: return
        val ivSplash = ivSplashLogo

        if (splashEnabled) {
            flSplash.visibility = View.VISIBLE
            flSplash.alpha = 1f

            // Clean Logo Pop + Animated Handwritten Signature + Accent Bar Sweep
            val logoHost = flSplash.findViewById<View>(R.id.flSplashLogoHost) ?: ivSplash
            val vSigReveal = flSplash.findViewById<com.techno.whiteboard.ui.SplashSignatureRevealView>(R.id.vSplashSignatureReveal)
            val vGlow = flSplash.findViewById<View>(R.id.vSplashGlowRing)
            val vAccentBar = flSplash.findViewById<View>(R.id.vSplashAccentBar)
            val tvDevBy = flSplash.findViewById<View>(R.id.tvSplashDevelopedBy)

            logoHost?.alpha = 0f
            logoHost?.scaleX = 0.88f
            logoHost?.scaleY = 0.88f
            logoHost?.animate()
                ?.alpha(1f)
                ?.scaleX(1f)
                ?.scaleY(1f)
                ?.setDuration(420L)
                ?.setInterpolator(android.view.animation.DecelerateInterpolator())
                ?.start()

            // Start signature hidden, then write it smoothly left-to-right inside the board icon
            vSigReveal?.revealProgress = 0f
            val sigDuration = (splashDuration * 0.62f).toLong().coerceIn(550L, 1200L)
            val sigAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                startDelay = 160L
                duration = sigDuration
                interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                addUpdateListener { anim ->
                    vSigReveal?.revealProgress = anim.animatedValue as Float
                }
            }
            sigAnimator.start()

            vGlow?.alpha = 0f
            vGlow?.scaleX = 0.72f
            vGlow?.scaleY = 0.72f
            vGlow?.animate()
                ?.alpha(0.95f)
                ?.scaleX(1.18f)
                ?.scaleY(1.18f)
                ?.setDuration(550L)
                ?.setInterpolator(android.view.animation.DecelerateInterpolator())
                ?.withEndAction {
                    vGlow.animate()
                        .alpha(0f)
                        .scaleX(1.38f)
                        .scaleY(1.38f)
                        .setDuration(500L)
                        .setInterpolator(android.view.animation.DecelerateInterpolator())
                        .start()
                }
                ?.start()

            tvDevBy?.alpha = 0f
            tvDevBy?.translationY = 10f
            tvDevBy?.animate()
                ?.alpha(1f)
                ?.translationY(0f)
                ?.setStartDelay(220L)
                ?.setDuration(380L)
                ?.setInterpolator(android.view.animation.DecelerateInterpolator())
                ?.start()

            vAccentBar?.post {
                vAccentBar.pivotX = 0f
                vAccentBar.scaleX = 0f
                vAccentBar.animate()
                    .scaleX(1f)
                    .setDuration((splashDuration - 160L).coerceAtLeast(400L))
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .start()
            }

            // Tap anywhere on splash to dismiss immediately
            flSplash.setOnClickListener {
                flSplash.animate()
                    .alpha(0f)
                    .setDuration(250)
                    .withEndAction { flSplash.visibility = View.GONE }
                    .start()
            }

            val dismissRunnable = Runnable {
                if (flSplash.visibility == View.VISIBLE) {
                    flSplash.animate()
                        .alpha(0f)
                        .setDuration(350)
                        .withEndAction { flSplash.visibility = View.GONE }
                        .start()
                }
            }

            // Start timer from the moment window focus is gained so duration is exact on screen
            if (hasWindowFocus()) {
                flSplash.postDelayed(dismissRunnable, splashDuration)
            } else {
                flSplash.viewTreeObserver.addOnWindowFocusChangeListener(object : android.view.ViewTreeObserver.OnWindowFocusChangeListener {
                    override fun onWindowFocusChanged(hasFocus: Boolean) {
                        if (hasFocus) {
                            try {
                                flSplash.viewTreeObserver.removeOnWindowFocusChangeListener(this)
                            } catch (e: Exception) {}
                            flSplash.postDelayed(dismissRunnable, splashDuration)
                        }
                    }
                })
            }
        } else {
            flSplash.visibility = View.GONE
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemUI()
        updateTodayDateCorner()
    }

    private fun updateTodayDateCorner() {
        val pill = findViewById<LinearLayout>(R.id.llTodayDateCorner)
        val tvDate = findViewById<TextView>(R.id.tvTodayDateCorner) ?: return
        llTodayDateCorner = pill
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val showDate = prefs.getBoolean(KEY_SHOW_TODAY_DATE, true)
        if (!showDate) {
            pill?.visibility = View.GONE
            return
        }
        val formatKey = prefs.getString(KEY_TODAY_DATE_FORMAT, "SHORT") ?: "SHORT"
        val now = java.util.Date()
        tvDate.text = when (formatKey) {
            "PREFIXED" -> "Date: " + java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(now)
            "MEDIUM" -> java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(now)
            else -> java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(now)
        }
        pill?.visibility = View.VISIBLE
        pill?.setOnClickListener { v -> showDateOptionsPopover(v) }
        val scale = computeZoomUiScale()
        (pill ?: tvDate).post {
            val target = pill ?: tvDate
            target.pivotX = target.width.toFloat()
            target.pivotY = 0f
            target.scaleX = scale
            target.scaleY = scale
        }
    }

    private fun rightRailAvoidOffsetPx(anchor: View): Int {
        if (topToolbarSide != "right" || llGlobalToolbar.visibility != View.VISIBLE) return 0
        val density = resources.displayMetrics.density
        val railW = (llGlobalToolbar.width.takeIf { it > 0 } ?: (44 * density).toInt()) * llGlobalToolbar.scaleX
        val gap = (10f * density)
        val anchorRect = android.graphics.Rect()
        val railRect = android.graphics.Rect()
        val gotA = anchor.getGlobalVisibleRect(anchorRect)
        val gotR = llGlobalToolbar.getGlobalVisibleRect(railRect)
        if (gotA && gotR && anchorRect.right > railRect.left - gap) {
            return (anchorRect.right - railRect.left + gap).toInt().coerceAtLeast(0)
        }
        return (railW + gap).toInt().coerceAtLeast(0)
    }

    private fun showDateOptionsPopover(anchor: View) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val curFormat = prefs.getString(KEY_TODAY_DATE_FORMAT, "SHORT") ?: "SHORT"
        val now = java.util.Date()
        val shortSample = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(now)
        val medSample = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(now)
        val density = resources.displayMetrics.density

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_side_popover_panel)
            val p = (8 * density).toInt()
            setPadding(p, p, p, p)
        }
        val title = TextView(this).apply {
            text = "DATE BADGE"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 9.5f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            setPadding((4 * density).toInt(), (2 * density).toInt(), 0, (6 * density).toInt())
        }
        panel.addView(title)

        val popup = PopupWindow(
            panel,
            (184 * density).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 24f * density
        }

        val inflater = LayoutInflater.from(this)
        fun addRow(label: String, iconRes: Int, isActive: Boolean, isDanger: Boolean = false, onClick: () -> Unit) {
            val row = inflater.inflate(R.layout.item_side_popover_row, panel, false)
            val iconBox = row.findViewById<View>(R.id.flSidePopoverIconBox)
            val ivIcon = row.findViewById<ImageView>(R.id.ivSidePopoverIcon)
            val tvTitle = row.findViewById<TextView>(R.id.tvSidePopoverTitle)
            val ivCheck = row.findViewById<ImageView>(R.id.ivSidePopoverCheck)
            row.setBackgroundResource(
                when {
                    isDanger -> R.drawable.bg_side_popover_row_danger
                    isActive -> R.drawable.bg_side_popover_row_active
                    else -> R.drawable.bg_side_popover_row
                }
            )
            iconBox.background = GradientDrawable().apply {
                setColor(
                    when {
                        isDanger -> Color.parseColor("#2EEF4444")
                        isActive -> Color.parseColor("#2E38BDF8")
                        else -> Color.parseColor("#1AFFFFFF")
                    }
                )
                cornerRadius = 7f * density
            }
            ivIcon.setImageResource(iconRes)
            ivIcon.setColorFilter(
                when {
                    isDanger -> Color.parseColor("#F87171")
                    isActive -> Color.parseColor("#38BDF8")
                    else -> Color.parseColor("#CBD5E1")
                }
            )
            tvTitle.text = label
            tvTitle.setTextColor(
                when {
                    isDanger -> Color.parseColor("#FCA5A5")
                    isActive -> Color.WHITE
                    else -> Color.parseColor("#E2E8F0")
                }
            )
            ivCheck.visibility = if (isActive) View.VISIBLE else View.GONE
            row.setOnClickListener {
                popup.dismiss()
                onClick()
            }
            panel.addView(row)
        }

        addRow(shortSample, R.drawable.ic_calendar, curFormat == "SHORT") {
            prefs.edit().putString(KEY_TODAY_DATE_FORMAT, "SHORT").apply()
            updateTodayDateCorner()
        }
        addRow("Date: $shortSample", R.drawable.ic_calendar, curFormat == "PREFIXED") {
            prefs.edit().putString(KEY_TODAY_DATE_FORMAT, "PREFIXED").apply()
            updateTodayDateCorner()
        }
        addRow(medSample, R.drawable.ic_calendar, curFormat == "MEDIUM") {
            prefs.edit().putString(KEY_TODAY_DATE_FORMAT, "MEDIUM").apply()
            updateTodayDateCorner()
        }
        addRow("Hide Date", R.drawable.ic_close, false, isDanger = true) {
            prefs.edit().putBoolean(KEY_SHOW_TODAY_DATE, false).apply()
            updateTodayDateCorner()
        }

        val railShift = rightRailAvoidOffsetPx(anchor)
        val xOff = (anchor.width - (184 * density).toInt() - railShift).coerceAtMost(0)
        popup.showAsDropDown(anchor, xOff, (6 * density).toInt())
    }

    override fun onPause() {
        super.onPause()
        val active = splitBoardContainer.getActiveCanvas()
        saveThemePreferences(active.canvasBackgroundColor, active.patternType)
        com.techno.whiteboard.canvas.CanvasAutoSaveManager.save(this, splitBoardContainer)
    }

    override fun onStop() {
        super.onStop()
        com.techno.whiteboard.canvas.CanvasAutoSaveManager.save(this, splitBoardContainer)
    }

    private fun loadSavedTheme() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedTheme = prefs.getString(KEY_THEME_MODE, "dark") ?: "dark"
        val defaultBg = if (savedTheme == "light") Color.WHITE else Color.parseColor("#164E3D")
        val savedBgColor = prefs.getInt(KEY_BG_COLOR, defaultBg)
        val defaultPattern = if (savedTheme == "light") PatternType.NONE.name else PatternType.GRID.name
        val savedPatternStr = prefs.getString(KEY_PATTERN_TYPE, defaultPattern) ?: defaultPattern
        val savedPattern = try {
            PatternType.valueOf(savedPatternStr)
        } catch (e: Exception) {
            if (savedTheme == "light") PatternType.NONE else PatternType.GRID
        }

        splitBoardContainer.setGlobalBackgroundColor(savedBgColor)
        splitBoardContainer.setGlobalPattern(savedPattern)
    }

    private fun applySavedToolDefaults() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedTheme = prefs.getString(KEY_THEME_MODE, "dark") ?: "dark"
        val penStyleStr = prefs.getString(KEY_DEFAULT_PEN_STYLE, PenStyle.NORMAL.name) ?: PenStyle.NORMAL.name
        val penStyle = try { PenStyle.valueOf(penStyleStr) } catch (e: Exception) { PenStyle.NORMAL }
        val penSize = prefs.getFloat(KEY_DEFAULT_PEN_SIZE, 8f)
        val defaultPenColor = if (savedTheme == "light") Color.BLACK else Color.WHITE
        var penColor = prefs.getInt(KEY_DEFAULT_PEN_COLOR, defaultPenColor)
        if (savedTheme == "light" && penColor == Color.WHITE) {
            penColor = Color.BLACK
        } else if (savedTheme == "dark" && penColor == Color.BLACK) {
            penColor = Color.WHITE
        }

        val hlStyleStr = prefs.getString(KEY_DEFAULT_HL_STYLE, PenStyle.NORMAL.name) ?: PenStyle.NORMAL.name
        val hlStyle = try { PenStyle.valueOf(hlStyleStr) } catch (e: Exception) { PenStyle.NORMAL }
        val hlIsLaser = prefs.getBoolean(KEY_DEFAULT_HL_IS_LASER, false)
        val hlSize = prefs.getFloat(KEY_DEFAULT_HL_SIZE, 28f)
        val hlColor = prefs.getInt(KEY_DEFAULT_HL_COLOR, Color.parseColor("#FACC15"))

        val eraserModeStr = prefs.getString(KEY_DEFAULT_ERASER_MODE, EraserMode.PIXEL.name) ?: EraserMode.PIXEL.name
        val eraserMode = try { EraserMode.valueOf(eraserModeStr) } catch (e: Exception) { EraserMode.PIXEL }
        val eraserSize = prefs.getFloat(KEY_DEFAULT_ERASER_SIZE, 32f)

        fun applyToCanvas(canvas: WhiteboardCanvasView) {
            canvas.toolState.toolType = ToolType.PEN
            canvas.toolState.penStyle = penStyle
            canvas.toolState.strokeWidth = penSize
            canvas.toolState.color = penColor
            canvas.toolState.highlighterStyle = hlStyle
            canvas.toolState.highlighterWidth = hlSize
            canvas.toolState.highlighterColor = hlColor
            canvas.toolState.eraserMode = eraserMode
            canvas.toolState.eraserRadius = eraserSize
            if (hlIsLaser) {
                canvas.toolState.laserWidth = hlSize
                canvas.toolState.laserColor = hlColor
            }
            canvas.isDualTipStylusEnabled = prefs.getBoolean(KEY_SMARTBOARD_DUAL_TIP, true)
            canvas.isPalmToEraseEnabled = prefs.getBoolean(KEY_PALM_TO_ERASE, true)
        }

        val dualTipEnabled = prefs.getBoolean(KEY_SMARTBOARD_DUAL_TIP, true)
        splitBoardContainer.setDualTipStylusEnabled(dualTipEnabled)
        val palmToEraseEnabled = prefs.getBoolean(KEY_PALM_TO_ERASE, true)
        splitBoardContainer.setPalmToEraseEnabled(palmToEraseEnabled)
        val handwritingEnabled = prefs.getBoolean(KEY_RECOG_HANDWRITING_TO_TEXT, false)
        splitBoardContainer.setStylusAndRecognitionSettings(
            circleToSelect = prefs.getBoolean(KEY_STYLUS_CIRCLE_TO_SELECT, true),
            scribbleToErase = prefs.getBoolean(KEY_STYLUS_SCRIBBLE_TO_ERASE, true),
            twoFingerUndo = prefs.getBoolean(KEY_STYLUS_TWO_FINGER_UNDO, true),
            smoothInk = prefs.getBoolean(KEY_STYLUS_SMOOTH_INK, true),
            shapeRecognition = prefs.getBoolean(KEY_RECOG_SHAPE_SNAP, false),
            handwritingToText = handwritingEnabled,
            autoConvertText = prefs.getBoolean(KEY_RECOG_AUTO_CONVERT_TEXT, false),
            threeFingerGestures = prefs.getBoolean(KEY_STYLUS_THREE_FINGER_GESTURES, true)
        )
        splitBoardContainer.setOnEditTextRequestedListener { textItem, canvas ->
            showEditTextDialog(textItem, canvas)
        }
        if (handwritingEnabled) {
            com.techno.whiteboard.canvas.HandwritingRecognitionManager.ensureModelDownloaded(autoDownload = true)
        }

        if (!prefs.getBoolean(KEY_SPLIT_TOP_DEFAULT_CENTER_V1, false)) {
            prefs.edit()
                .putBoolean(KEY_SPLIT_TOP_DEFAULT_CENTER_V1, true)
                .putString(KEY_SPLIT_TOP_TOOLBAR_ALIGN, "center")
                .apply()
        }
        toolbarScale = prefs.getFloat(KEY_TOOLBAR_SCALE, 1.0f)
        splitTopToolbarScale = prefs.getFloat(KEY_SPLIT_TOP_TOOLBAR_SCALE, 1.0f)
        splitTopToolbarAlign = prefs.getString(KEY_SPLIT_TOP_TOOLBAR_ALIGN, "center") ?: "center"
        topToolbarSide = prefs.getString(KEY_TOP_TOOLBAR_SIDE, "left") ?: "left"
        topToolbarVerticalAlign = prefs.getString(KEY_TOP_TOOLBAR_VALIGN, "top") ?: "top"
        updateTopToolbarPosition(topToolbarSide, topToolbarVerticalAlign, animate = false)
        updateSplitTopToolbarPosition(splitTopToolbarAlign, animate = false)
        if (com.techno.whiteboard.canvas.CanvasAutoSaveManager.restore(this, splitBoardContainer)) {
            updateLayoutForSplitMode(splitBoardContainer.splitMode)
        }
        applyToolbarScale(toolbarScale)

        timerScale = prefs.getFloat(KEY_TIMER_SCALE, 1.0f)
        activeTimerView?.applyScale(timerScale * com.techno.whiteboard.ui.UiScaleHelper.computeResponsiveScale(this))

        applyToCanvas(splitBoardContainer.getActiveCanvas())
        syncUnifiedToolbarState(splitBoardContainer.getActiveCanvas())
    }

    private fun computeEffectiveToolbarScale(): Float {
        val responsiveScale = com.techno.whiteboard.ui.UiScaleHelper.computeResponsiveScale(this)
        return (toolbarScale * responsiveScale).coerceIn(0.40f, 3.0f)
    }

    private fun updateTopToolbarPosition(
        side: String,
        verticalAlign: String = topToolbarVerticalAlign,
        animate: Boolean = false
    ) {
        topToolbarSide = if (side == "right") "right" else "left"
        topToolbarVerticalAlign = when (verticalAlign) {
            "middle", "bottom" -> verticalAlign
            else -> "top"
        }
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_TOP_TOOLBAR_SIDE, topToolbarSide)
            .putString(KEY_TOP_TOOLBAR_VALIGN, topToolbarVerticalAlign)
            .apply()

        val dm = resources.displayMetrics
        val effectiveScale = computeEffectiveToolbarScale()
        val margin = (12 * dm.density).toInt()
        val edgeVerticalMargin = (8 * dm.density).toInt()

        fun applyGravityDirectly() {
            val params = llGlobalToolbar.layoutParams as FrameLayout.LayoutParams
            val hGrav = if (topToolbarSide == "left") Gravity.START else Gravity.END
            val vGrav = when (topToolbarVerticalAlign) {
                "middle" -> Gravity.CENTER_VERTICAL
                "bottom" -> Gravity.BOTTOM
                else -> Gravity.TOP
            }
            params.gravity = hGrav or vGrav
            params.marginStart = if (topToolbarSide == "left") margin else 0
            params.marginEnd = if (topToolbarSide == "right") margin else 0
            params.topMargin = if (topToolbarVerticalAlign == "top") edgeVerticalMargin else 0
            params.bottomMargin = if (topToolbarVerticalAlign == "bottom") edgeVerticalMargin else 0
            llGlobalToolbar.layoutParams = params
            llGlobalToolbar.translationX = 0f
            llGlobalToolbar.translationY = 0f

            // Mirror collapse/expand chevrons and dock the collapsed edge tab on the same side
            val isDockedLeft = (topToolbarSide == "left")
            btnGlobalCollapse.setImageResource(
                if (isDockedLeft) R.drawable.ic_chevron_left else R.drawable.ic_chevron_right
            )
            ivGlobalExpandChevron.setImageResource(
                if (isDockedLeft) R.drawable.ic_chevron_right else R.drawable.ic_chevron_left
            )
            val cParams = llGlobalToolbarCollapsed.layoutParams as FrameLayout.LayoutParams
            cParams.gravity = hGrav or vGrav
            cParams.marginStart = if (isDockedLeft) (8 * dm.density).toInt() else 0
            cParams.marginEnd = if (!isDockedLeft) (8 * dm.density).toInt() else 0
            cParams.topMargin = if (topToolbarVerticalAlign == "top") (16 * dm.density).toInt() else 0
            cParams.bottomMargin = if (topToolbarVerticalAlign == "bottom") (16 * dm.density).toInt() else 0
            llGlobalToolbarCollapsed.layoutParams = cParams

            llGlobalToolbar.post {
                llGlobalToolbar.pivotX = if (topToolbarSide == "right") llGlobalToolbar.width.toFloat() else 0f
                llGlobalToolbar.pivotY = when (topToolbarVerticalAlign) {
                    "middle" -> llGlobalToolbar.height / 2f
                    "bottom" -> llGlobalToolbar.height.toFloat()
                    else -> 0f
                }
                llGlobalToolbar.scaleX = effectiveScale
                llGlobalToolbar.scaleY = effectiveScale

                // Re-clamp active floating windows so docked toolbar never overlaps them
                activeTimerView?.let { timer ->
                    val bounds = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(timer, timer.width * timer.scaleX, timer.height * timer.scaleY)
                    timer.x = timer.x.coerceIn(bounds.minX, bounds.maxX)
                    timer.y = timer.y.coerceIn(bounds.minY, bounds.maxY)
                }
                for (b in activeBrowsers) {
                    val bounds = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(b, b.width.toFloat(), b.height.toFloat())
                    b.x = b.x.coerceIn(bounds.minX, bounds.maxX)
                    b.y = b.y.coerceIn(bounds.minY, bounds.maxY)
                }
                activeScoreboardView?.let { sb ->
                    val bounds = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(sb, sb.width.toFloat(), sb.height.toFloat())
                    sb.x = sb.x.coerceIn(bounds.minX, bounds.maxX)
                    sb.y = sb.y.coerceIn(bounds.minY, bounds.maxY)
                }
            }
        }

        if (animate && llGlobalToolbar.isAttachedToWindow && llGlobalToolbar.width > 0) {
            val parentView = llGlobalToolbar.parent as? View
            val screenWidth = parentView?.width?.takeIf { it > 0 } ?: dm.widthPixels
            val screenHeight = parentView?.height?.takeIf { it > 0 } ?: dm.heightPixels
            val targetX = if (topToolbarSide == "left") {
                margin.toFloat()
            } else {
                (screenWidth - llGlobalToolbar.width - margin).toFloat()
            }
            val targetY = when (topToolbarVerticalAlign) {
                "middle" -> (screenHeight - llGlobalToolbar.height) / 2f
                "bottom" -> (screenHeight - llGlobalToolbar.height - edgeVerticalMargin).toFloat()
                else -> edgeVerticalMargin.toFloat()
            }

            llGlobalToolbar.animate()
                .x(targetX)
                .y(targetY)
                .setDuration(240)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    applyGravityDirectly()
                }
                .start()
        } else {
            applyGravityDirectly()
        }
    }

    private fun applyToolbarScale(scale: Float) {
        toolbarScale = scale.coerceIn(0.40f, 1.45f)
        val effectiveScale = computeEffectiveToolbarScale()
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putFloat(KEY_TOOLBAR_SCALE, toolbarScale).apply()

        llGlobalToolbar.post {
            llGlobalToolbar.pivotX = if (topToolbarSide == "right") llGlobalToolbar.width.toFloat() else 0f
            llGlobalToolbar.pivotY = when (topToolbarVerticalAlign) {
                "middle" -> llGlobalToolbar.height / 2f
                "bottom" -> llGlobalToolbar.height.toFloat()
                else -> 0f
            }
            llGlobalToolbar.scaleX = effectiveScale
            llGlobalToolbar.scaleY = effectiveScale
        }

        val splitTopEffectiveScale = (com.techno.whiteboard.ui.UiScaleHelper.computeResponsiveScale(this) * splitTopToolbarScale).coerceIn(0.45f, 3.0f)
        llSplitTopToolbar.post {
            llSplitTopToolbar.pivotX = llSplitTopToolbar.width / 2f
            llSplitTopToolbar.pivotY = 0f
            llSplitTopToolbar.scaleX = splitTopEffectiveScale
            llSplitTopToolbar.scaleY = splitTopEffectiveScale
            updateSplitTopToolbarPosition(splitTopToolbarAlign, animate = false)
        }

        llUnifiedBottomToolbar.post {
            llUnifiedBottomToolbar.pivotX = llUnifiedBottomToolbar.width / 2f
            llUnifiedBottomToolbar.pivotY = llUnifiedBottomToolbar.height.toFloat()
            llUnifiedBottomToolbar.scaleX = effectiveScale
            llUnifiedBottomToolbar.scaleY = effectiveScale
        }

        val zoomScale = computeZoomUiScale()
        llBottomRightZoomControls.post {
            llBottomRightZoomControls.pivotX = llBottomRightZoomControls.width.toFloat()
            llBottomRightZoomControls.pivotY = llBottomRightZoomControls.height.toFloat()
            llBottomRightZoomControls.scaleX = zoomScale
            llBottomRightZoomControls.scaleY = zoomScale
        }
        llZoomUnhideOption.post {
            llZoomUnhideOption.pivotX = llZoomUnhideOption.width.toFloat()
            llZoomUnhideOption.pivotY = llZoomUnhideOption.height.toFloat()
            llZoomUnhideOption.scaleX = zoomScale
            llZoomUnhideOption.scaleY = zoomScale
        }
        llPdfControls.post {
            llPdfControls.pivotX = llPdfControls.width / 2f
            llPdfControls.pivotY = 0f
            llPdfControls.scaleX = effectiveScale
            llPdfControls.scaleY = effectiveScale
        }
        updateTodayDateCorner()

        splitBoardContainer.setToolbarsScale(effectiveScale)
    }

    private fun saveThemePreferences(color: Int, pattern: PatternType) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_BG_COLOR, color)
            .putString(KEY_PATTERN_TYPE, pattern.name)
            .apply()
    }

    private fun hideSystemUI() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun computeZoomUiScale(): Float {
        return com.techno.whiteboard.ui.UiScaleHelper.computeResponsiveScale(this)
    }

    private fun setupToolbarDrag() {
        llGlobalToolbar.onDragEndListener = {
            val screenWidth = resources.displayMetrics.widthPixels
            val screenHeight = resources.displayMetrics.heightPixels
            val centerX = llGlobalToolbar.x + llGlobalToolbar.pivotX +
                (llGlobalToolbar.width / 2f - llGlobalToolbar.pivotX) * llGlobalToolbar.scaleX
            val centerY = llGlobalToolbar.y + llGlobalToolbar.pivotY +
                (llGlobalToolbar.height / 2f - llGlobalToolbar.pivotY) * llGlobalToolbar.scaleY
            val (targetSide, targetValign) = com.techno.whiteboard.ui.UiScaleHelper.resolveToolbarDock(
                centerX, centerY, screenWidth, screenHeight
            )
            updateTopToolbarPosition(targetSide, targetValign, animate = true)
        }
    }

    private fun initViews() {
        splitBoardContainer = findViewById(R.id.splitBoardContainer)
        flFloating3DContainer = findViewById(R.id.flFloating3DContainer)
        flFloatingBrowserContainer = findViewById(R.id.flFloatingBrowserContainer)
        flFloatingTimerContainer = findViewById(R.id.flFloatingTimerContainer)
        flFloatingScoreboardContainer = findViewById(R.id.flFloatingScoreboardContainer)
        flSplashScreenOverlay = findViewById(R.id.flSplashScreenOverlay)
        ivSplashLogo = findViewById(R.id.ivSplashLogo)

        // Side Full Toolbar (Sleek Dark Glass Rail)
        llGlobalToolbar = findViewById(R.id.llGlobalToolbar)
        ivGlobalToolbarDragHandle = findViewById(R.id.ivGlobalToolbarDragHandle)
        btnGlobalCollapse = findViewById(R.id.btnGlobalCollapse)
        llGlobalToolbarCollapsed = findViewById(R.id.llGlobalToolbarCollapsed)
        ivGlobalExpandChevron = findViewById(R.id.ivGlobalExpandChevron)
        viewCollapsedActiveDot = findViewById(R.id.viewCollapsedActiveDot)

        // Top Split Toolbar
        llSplitTopToolbar = findViewById(R.id.llSplitTopToolbar)
        btnSplitModeSelect = findViewById(R.id.btnSplitModeSelect)
        tvSplitModeTitle = findViewById(R.id.tvSplitModeTitle)
        btnSplitBrowserMenu = findViewById(R.id.btnSplitBrowserMenu)
        btnSplitToolbarsToggle = findViewById(R.id.btnSplitToolbarsToggle)
        tvSplitToolbarsStatus = findViewById(R.id.tvSplitToolbarsStatus)
        ivSplitToolbarsIcon = findViewById(R.id.ivSplitToolbarsIcon)
        btnSplitActiveZoneToggle = findViewById(R.id.btnSplitActiveZoneToggle)
        viewSplitZoneDot = findViewById(R.id.viewSplitZoneDot)
        tvSplitActiveZoneLabel = findViewById(R.id.tvSplitActiveZoneLabel)
        btnSplitTemplates = findViewById(R.id.btnSplitTemplates)
        btnSplitClearAll = findViewById(R.id.btnSplitClearAll)
        btnSplitExitToFull = findViewById(R.id.btnSplitExitToFull)

        // Unified Bottom Toolbar
        llUnifiedBottomToolbar = findViewById(R.id.llUnifiedBottomToolbar)
        tvUnifiedActiveZoneBadge = findViewById(R.id.tvUnifiedActiveZoneBadge)
        btnUnifiedPen = findViewById(R.id.btnUnifiedPen)
        viewUnifiedColorDot = findViewById(R.id.viewUnifiedColorDot)
        btnUnifiedHighlighter = findViewById(R.id.btnUnifiedHighlighter)
        btnUnifiedEraser = findViewById(R.id.btnUnifiedEraser)
        btnUnifiedShapes = findViewById(R.id.btnUnifiedShapes)
        btnUnifiedHand = findViewById(R.id.btnUnifiedHand)
        btnUnifiedElements = findViewById(R.id.btnUnifiedElements)
        btnUnifiedUndo = findViewById(R.id.btnUnifiedUndo)
        btnUnifiedRedo = findViewById(R.id.btnUnifiedRedo)
        btnUnifiedClear = findViewById(R.id.btnUnifiedClear)
        viewUnifiedSplitDivider = findViewById(R.id.viewUnifiedSplitDivider)
        btnUnifiedToolbarsToggle = findViewById(R.id.btnUnifiedToolbarsToggle)

        // PDF Controls
        llPdfControls = findViewById(R.id.llPdfControls)
        tvPdfPageIndicator = findViewById(R.id.tvPdfPageIndicator)
        btnPdfPrev = findViewById(R.id.btnPdfPrev)
        btnPdfNext = findViewById(R.id.btnPdfNext)
        btnPdfLayoutToggle = findViewById(R.id.btnPdfLayoutToggle)
        btnPdfClose = findViewById(R.id.btnPdfClose)

        // Bottom Right Zoom Controls
        llBottomRightZoomControls = findViewById(R.id.llBottomRightZoomControls)
        btnZoomCollapse = findViewById(R.id.btnZoomCollapse)
        btnZoomOut = findViewById(R.id.btnZoomOut)
        tvZoomPercent = findViewById(R.id.tvZoomPercent)
        btnZoomIn = findViewById(R.id.btnZoomIn)
        btnZoomReset = findViewById(R.id.btnZoomReset)
        llZoomUnhideOption = findViewById(R.id.llZoomUnhideOption)
        btnZoomExpand = findViewById(R.id.btnZoomExpand)
        tvZoomPillPercent = findViewById(R.id.tvZoomPillPercent)
        llTodayDateCorner = findViewById(R.id.llTodayDateCorner)
    }

    private fun setupListeners() {
        setupToolbarDrag()

        // --- Full Screen Side Toolbar Listeners (Sleek Glass Popovers) ---
        findViewById<ImageButton>(R.id.btnGlobalSplit).setOnClickListener { v ->
            showSplitLayoutPopover(v)
        }

        findViewById<ImageButton>(R.id.btnGlobalTemplates).setOnClickListener { v ->
            showBackgroundPopover(v)
        }

        findViewById<ImageButton>(R.id.btnGlobalBrowser).setOnClickListener {
            openFloatingBrowser(null)
            updateSidebarActiveStates()
        }

        findViewById<ImageButton>(R.id.btnGlobalTimer).setOnClickListener {
            toggleFloatingTimer()
            updateSidebarActiveStates()
        }

        val btnScoreboard = findViewById<ImageButton>(R.id.btnGlobalScoreboard)
        btnScoreboard.setOnClickListener { v ->
            if (ScoreboardManager.mode == ScoreboardMode.OFF) {
                showUnifiedScoreboard()
            } else {
                showScoreboardMenu(v)
            }
        }
        btnScoreboard.setOnLongClickListener { v ->
            showScoreboardMenu(v)
            true
        }

        findViewById<ImageButton>(R.id.btnGlobalPdf).setOnClickListener { v ->
            showImportPopover(v)
        }

        findViewById<ImageButton>(R.id.btnGlobalExport).setOnClickListener { v ->
            showExportPopover(v)
        }

        findViewById<ImageButton>(R.id.btnGlobalSettings).setOnClickListener {
            showSettingsDialog()
        }

        btnGlobalCollapse.setOnClickListener {
            setSideToolbarCollapsed(true)
        }

        llGlobalToolbarCollapsed.setOnClickListener {
            setSideToolbarCollapsed(false)
        }

        ivGlobalToolbarDragHandle.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = 2f * resources.displayMetrics.density
            setColor(Color.parseColor("#475569"))
        }
        viewCollapsedActiveDot.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(Color.parseColor("#38BDF8"))
        }

        updateSidebarActiveStates()

        // Rounded minimal grabber pill on split top bar (matches side toolbar aesthetic)
        findViewById<View>(R.id.ivSplitTopDragGrip)?.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = 2f * resources.displayMetrics.density
            setColor(Color.parseColor("#475569"))
        }

        // Inline 1-tap Zone Switcher Pills inside the Top Toolbar
        listOf(
            R.id.btnSplitZone1,
            R.id.btnSplitZone2,
            R.id.btnSplitZone3,
            R.id.btnSplitZone4
        ).forEachIndexed { idx, id ->
            findViewById<View>(id)?.setOnClickListener {
                if (idx < splitBoardContainer.getVisibleZoneCount()) {
                    splitBoardContainer.setActiveZone(idx)
                    updateSplitActiveZoneChip(idx)
                }
            }
        }

        // --- Split Screen Top Toolbar Listeners (Visual Grid & Segmented Popovers) ---
        btnSplitModeSelect.setOnClickListener { v ->
            showSplitLayoutPopover(v, fromTopBar = true)
        }

        btnSplitBrowserMenu.setOnClickListener { v ->
            showSplitBrowserMenu(v)
        }

        btnSplitToolbarsToggle.setOnClickListener { v ->
            showSplitToolbarsModeMenu(v)
        }

        btnSplitActiveZoneToggle.setOnClickListener { v ->
            showActiveZoneSelector(v)
        }

        btnSplitTemplates.setOnClickListener { v ->
            showBackgroundPopover(v, fromTopBar = true)
        }

        findViewById<ImageButton>(R.id.btnSplitTimer).setOnClickListener {
            toggleFloatingTimer()
        }

        val btnSplitScoreboard = findViewById<ImageButton>(R.id.btnSplitScoreboard)
        btnSplitScoreboard.setOnClickListener { v ->
            if (ScoreboardManager.mode == ScoreboardMode.OFF) {
                showSeparateScoreboards()
            } else {
                showScoreboardMenu(v)
            }
        }
        btnSplitScoreboard.setOnLongClickListener { v ->
            showScoreboardMenu(v)
            true
        }

        splitBoardContainer.onScoreboardModeChangeRequested = { mode ->
            when (mode) {
                ScoreboardMode.UNIFIED -> showUnifiedScoreboard()
                ScoreboardMode.SEPARATE -> showSeparateScoreboards()
                ScoreboardMode.OFF -> closeAllScoreboards()
            }
        }

        btnSplitClearAll.setOnClickListener { v ->
            val activeZoneNum = splitBoardContainer.activeZoneIndex + 1
            val d = resources.displayMetrics.density
            var popupRef: PopupWindow? = null
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val inf = layoutInflater
            fun addClearRow(title: String, iconRes: Int, danger: Boolean, badge: String?, onClick: () -> Unit) {
                val r = inf.inflate(R.layout.item_side_popover_row, col, false)
                r.setBackgroundResource(if (danger) R.drawable.bg_side_popover_row_danger else R.drawable.bg_side_popover_row)
                val box = r.findViewById<View>(R.id.flSidePopoverIconBox)
                box.background = GradientDrawable().apply {
                    setColor(if (danger) Color.parseColor("#2EEF4444") else Color.parseColor("#1AFFFFFF"))
                    cornerRadius = 7f * d
                }
                val iv = r.findViewById<ImageView>(R.id.ivSidePopoverIcon)
                iv.setImageResource(iconRes)
                iv.setColorFilter(if (danger) Color.parseColor("#F87171") else Color.parseColor("#CBD5E1"))
                val tv = r.findViewById<TextView>(R.id.tvSidePopoverTitle)
                tv.text = title
                tv.setTextColor(if (danger) Color.parseColor("#FCA5A5") else Color.parseColor("#E2E8F0"))
                if (badge != null) {
                    val tvB = r.findViewById<TextView>(R.id.tvSidePopoverBadge)
                    tvB.text = badge
                    tvB.background = GradientDrawable().apply {
                        setColor(Color.parseColor("#2438BDF8"))
                        cornerRadius = 5f * d
                    }
                    tvB.visibility = View.VISIBLE
                }
                r.setOnClickListener { popupRef?.dismiss(); onClick() }
                col.addView(r)
            }
            addClearRow("Clear Active Zone", R.drawable.ic_clear, false, "Z$activeZoneNum") {
                splitBoardContainer.getActiveCanvas().clearCanvas()
            }
            addClearRow("Clear All Zones", R.drawable.ic_delete, true, null) {
                for (i in 0 until splitBoardContainer.getVisibleZoneCount()) {
                    splitBoardContainer.getCanvasForZone(i).clearCanvas()
                }
            }
            popupRef = com.techno.whiteboard.ui.SideToolbarPopoverHelper.showBelowTopBar(
                context = this,
                anchor = v,
                headerTitle = "Clear Board",
                contentView = col,
                cardWidthDp = 210
            )
        }

        // Allow dragging Split Top Toolbar horizontally to Left / Center / Right
        val ivSplitTopDragGrip = findViewById<View>(R.id.ivSplitTopDragGrip)
        var splitTopDragStartRawX = 0f
        var splitTopInitX = 0f
        ivSplitTopDragGrip?.setOnTouchListener { _, event ->
            val parentW = (llSplitTopToolbar.parent as? View)?.width?.toFloat()
                ?: resources.displayMetrics.widthPixels.toFloat()
            val scale = llSplitTopToolbar.scaleX.takeIf { it > 0f } ?: 1f
            val w = llSplitTopToolbar.width.toFloat().coerceAtLeast(1f)
            val marginPx = 12f * resources.displayMetrics.density
            val minX = marginPx - w * (1f - scale) / 2f
            val maxX = (parentW - marginPx - w * (1f + scale) / 2f).coerceAtLeast(minX)
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    splitTopDragStartRawX = event.rawX
                    splitTopInitX = llSplitTopToolbar.x
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - splitTopDragStartRawX
                    llSplitTopToolbar.x = (splitTopInitX + dx).coerceIn(minX, maxX)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val centerFrac = (llSplitTopToolbar.x + w / 2f) / parentW.coerceAtLeast(1f)
                    val targetAlign = when {
                        centerFrac < 0.36f -> "left"
                        centerFrac > 0.64f -> "right"
                        else -> "center"
                    }
                    updateSplitTopToolbarPosition(targetAlign, animate = true)
                    true
                }
                else -> false
            }
        }

        btnSplitExitToFull.setOnClickListener {
            splitBoardContainer.setSplitMode(SplitMode.FULL_SCREEN)
            updateLayoutForSplitMode(SplitMode.FULL_SCREEN)
        }

        findViewById<ImageButton>(R.id.btnSplitSettings).setOnClickListener {
            showSettingsDialog()
        }

        // --- SplitBoardContainer Callbacks ---
        splitBoardContainer.onActiveZoneChanged = { zoneIdx, canvas ->
            val zoneLabel = "Zone ${zoneIdx + 1}"
            tvUnifiedActiveZoneBadge.text = "Z${zoneIdx + 1}"
            updateSplitActiveZoneChip(zoneIdx)
            syncUnifiedToolbarState(canvas)
            updateZoomPercentDisplay(canvas.getZoomFactor())
            canvas.onZoomChangeListener = { factor ->
                updateZoomPercentDisplay(factor)
            }
        }

        splitBoardContainer.onSearchRequested = { targetCanvas ->
            showElementsOptionPicker()
        }

        splitBoardContainer.onColorPickerRequested = { targetCanvas ->
            showColorPickerDialog(targetCanvas)
        }
        splitBoardContainer.onPenCustomizeRequested = { targetCanvas ->
            showPenCustomizerDialog(targetCanvas)
        }
        splitBoardContainer.onHighlighterCustomizeRequested = { targetCanvas ->
            showHighlighterCustomizerDialog(targetCanvas)
        }
        splitBoardContainer.onEraserCustomizeRequested = { targetCanvas ->
            showEraserCustomizerDialog(targetCanvas)
        }
        splitBoardContainer.onShapeCustomizeRequested = { targetCanvas ->
            showShapeCustomizerDialog(targetCanvas)
        }
        splitBoardContainer.scoreboardOverlayHost = flFloatingScoreboardContainer
        splitBoardContainer.onCustomColorWheelRequested = { initialColor, title, anchorX, onColorSelected ->
            showCustomColorWheelDialog(initialColor, title, anchorX, onColorSelected)
        }

        // --- Unified Bottom Toolbar Listeners ---
        btnUnifiedPen.setOnClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            if (canvas.toolState.toolType == ToolType.PEN) {
                showPenCustomizerDialog(canvas)
            } else {
                canvas.toolState.toolType = ToolType.PEN
                syncUnifiedToolbarState(canvas)
            }
        }

        btnUnifiedPen.setOnLongClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            canvas.toolState.toolType = ToolType.PEN
            syncUnifiedToolbarState(canvas)
            showPenCustomizerDialog(canvas)
            true
        }

        btnUnifiedHighlighter.setOnClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            if (canvas.toolState.toolType == ToolType.HIGHLIGHTER || canvas.toolState.toolType == ToolType.LASER_PEN) {
                showHighlighterCustomizerDialog(canvas)
            } else {
                canvas.toolState.toolType = ToolType.HIGHLIGHTER
                syncUnifiedToolbarState(canvas)
            }
        }

        btnUnifiedHighlighter.setOnLongClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            if (canvas.toolState.toolType != ToolType.HIGHLIGHTER && canvas.toolState.toolType != ToolType.LASER_PEN) {
                canvas.toolState.toolType = ToolType.HIGHLIGHTER
            }
            syncUnifiedToolbarState(canvas)
            showHighlighterCustomizerDialog(canvas)
            true
        }

        btnUnifiedEraser.setOnClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            if (canvas.toolState.toolType == ToolType.ERASER_STROKE || canvas.toolState.toolType == ToolType.ERASER_AREA) {
                showEraserCustomizerDialog(canvas)
            } else {
                canvas.toolState.toolType = ToolType.ERASER_STROKE
                syncUnifiedToolbarState(canvas)
            }
        }

        btnUnifiedEraser.setOnLongClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            canvas.toolState.toolType = ToolType.ERASER_STROKE
            syncUnifiedToolbarState(canvas)
            showEraserCustomizerDialog(canvas)
            true
        }

        viewUnifiedColorDot.setOnClickListener {
            showColorPickerDialog(splitBoardContainer.getActiveCanvas())
        }

        viewUnifiedColorDot.setOnLongClickListener {
            showColorPickerDialog(splitBoardContainer.getActiveCanvas())
            true
        }

        btnUnifiedShapes.setOnClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            if (canvas.toolState.toolType == ToolType.SHAPE) {
                showShapeCustomizerDialog(canvas)
            } else {
                canvas.toolState.toolType = ToolType.SHAPE
                if (canvas.toolState.shapeType == ShapeType.NONE) {
                    canvas.toolState.shapeType = ShapeType.RECTANGLE
                }
                syncUnifiedToolbarState(canvas)
                showShapeCustomizerDialog(canvas)
            }
        }
        btnUnifiedShapes.setOnLongClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            canvas.toolState.toolType = ToolType.SHAPE
            if (canvas.toolState.shapeType == ShapeType.NONE) {
                canvas.toolState.shapeType = ShapeType.RECTANGLE
            }
            syncUnifiedToolbarState(canvas)
            showShapeCustomizerDialog(canvas)
            true
        }

        btnUnifiedHand.setOnClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            val now = System.currentTimeMillis()
            val isCurrentlyHandOrLasso = (canvas.toolState.toolType == ToolType.PAN_ZOOM || canvas.toolState.toolType == ToolType.LASSO_SELECT)

            if (now - lastHandClickTime < 320L) {
                // Double click: switch between Hand / Pan and Lasso Select
                pendingHandSingleClickRunnable?.let { handDoubleClickHandler.removeCallbacks(it) }
                pendingHandSingleClickRunnable = null
                lastHandClickTime = 0L

                if (currentHandToolType == ToolType.LASSO_SELECT) {
                    currentHandToolType = ToolType.PAN_ZOOM
                    canvas.toolState.toolType = ToolType.PAN_ZOOM
                    canvas.clearSelection()
                    btnUnifiedHand.setImageResource(R.drawable.ic_hand)
                } else {
                    currentHandToolType = ToolType.LASSO_SELECT
                    canvas.toolState.toolType = ToolType.LASSO_SELECT
                    btnUnifiedHand.setImageResource(R.drawable.ic_lasso)
                }
                syncUnifiedToolbarState(canvas)
            } else {
                lastHandClickTime = now
                if (isCurrentlyHandOrLasso) {
                    // Wait briefly to differentiate single-click from double-click
                    pendingHandSingleClickRunnable?.let { handDoubleClickHandler.removeCallbacks(it) }
                    val runnable = Runnable {
                        if (canvas.toolState.toolType == ToolType.PAN_ZOOM || canvas.toolState.toolType == ToolType.LASSO_SELECT) {
                            canvas.toolState.toolType = ToolType.PEN
                            canvas.clearSelection()
                            syncUnifiedToolbarState(canvas)
                        }
                    }
                    pendingHandSingleClickRunnable = runnable
                    handDoubleClickHandler.postDelayed(runnable, 220L)
                } else {
                    // Immediately activate current hand tool
                    canvas.toolState.toolType = currentHandToolType
                    btnUnifiedHand.setImageResource(
                        if (currentHandToolType == ToolType.LASSO_SELECT) R.drawable.ic_lasso else R.drawable.ic_hand
                    )
                    syncUnifiedToolbarState(canvas)
                }
            }
        }

        btnUnifiedHand.setOnLongClickListener {
            showHandToolsPopup(btnUnifiedHand)
            true
        }

        btnUnifiedElements.setOnClickListener {
            showElementsOptionPicker()
        }

        btnUnifiedUndo.setOnClickListener {
            splitBoardContainer.getActiveCanvas().undo()
        }

        btnUnifiedRedo.setOnClickListener {
            splitBoardContainer.getActiveCanvas().redo()
        }

        btnUnifiedClear.setOnClickListener {
            splitBoardContainer.getActiveCanvas().clearCanvas()
        }

        btnUnifiedToolbarsToggle.setOnClickListener {
            toggleSeparateToolbars()
        }

        // --- PDF Controls ---
        btnPdfPrev.setOnClickListener {
            if (pdfHelper.previousPage()) updatePdfDisplay(fitToScreen = false)
        }

        btnPdfNext.setOnClickListener {
            if (pdfHelper.nextPage()) updatePdfDisplay(fitToScreen = false)
        }

        tvPdfPageIndicator.setOnClickListener {
            if (pdfHelper.pageCount > 0) {
                showPdfGoToPageDialog()
            }
        }

        btnPdfLayoutToggle.setOnClickListener {
            if (pdfHelper.pageCount > 0) {
                val twoPage = pdfHelper.toggleTwoPageMode()
                btnPdfLayoutToggle.text = if (twoPage) "2P" else "1P"
                btnPdfLayoutToggle.setTextColor(
                    Color.parseColor(if (twoPage) "#38BDF8" else "#E2E8F0")
                )
                updatePdfDisplay(fitToScreen = true)
            }
        }

        btnPdfClose.setOnClickListener {
            pdfRenderJob?.cancel()
            pdfHelper.close()
            pdfPageAnnotations.clear()
            lastDisplayedPdfPageIndex = -1
            llPdfControls.visibility = View.GONE
            val canvas = splitBoardContainer.getActiveCanvas()
            canvas.pdfBitmap = null
            canvas.replaceAllStrokesForPageSwitch(emptyList())
            if (didAutoSwitchPdfDarkInk &&
                canvas.toolState.color == Color.parseColor("#0F172A") &&
                SvgRasterizer.isColorDark(canvas.canvasBackgroundColor)
            ) {
                canvas.toolState.color = Color.WHITE
                syncUnifiedToolbarState(canvas)
            }
            didAutoSwitchPdfDarkInk = false
            canvas.resetView()
        }

        setupTooltips()
        setupZoomControls()
    }

    private fun showSplitModeSelector(anchor: View) {
        val currentMode = splitBoardContainer.splitMode
        fun selectMode(mode: SplitMode) {
            splitBoardContainer.setSplitMode(mode)
            updateLayoutForSplitMode(mode)
        }
        val isFromFullSidebar = (currentMode == SplitMode.FULL_SCREEN)
        com.techno.whiteboard.ui.TopToolbarDropdownHelper.show(
            context = this,
            anchor = anchor,
            headerTitle = "Split Layout",
            widthDp = 224,
            sidewaysFromLeft = if (isFromFullSidebar) (topToolbarSide == "left") else null,
            options = listOf(
                com.techno.whiteboard.ui.TopDropdownOption(
                    title = "Full Canvas",
                    subtitle = "Single full-screen board",
                    iconRes = R.drawable.ic_board_app_icon,
                    iconTint = Color.parseColor("#A78BFA"),
                    isSelected = (currentMode == SplitMode.FULL_SCREEN)
                ) { selectMode(SplitMode.FULL_SCREEN) },
                com.techno.whiteboard.ui.TopDropdownOption(
                    title = "2-Way Split",
                    subtitle = "Two independent side boards",
                    iconRes = R.drawable.ic_split,
                    iconTint = Color.parseColor("#38BDF8"),
                    isSelected = (currentMode == SplitMode.SPLIT_2)
                ) { selectMode(SplitMode.SPLIT_2) },
                com.techno.whiteboard.ui.TopDropdownOption(
                    title = "3-Way Split",
                    subtitle = "Three side-by-side boards",
                    iconRes = R.drawable.ic_split,
                    iconTint = Color.parseColor("#34D399"),
                    isSelected = (currentMode == SplitMode.SPLIT_3)
                ) { selectMode(SplitMode.SPLIT_3) },
                com.techno.whiteboard.ui.TopDropdownOption(
                    title = "4-Way Split",
                    subtitle = "Four column grid boards",
                    iconRes = R.drawable.ic_split,
                    iconTint = Color.parseColor("#FBBF24"),
                    isSelected = (currentMode == SplitMode.SPLIT_4)
                ) { selectMode(SplitMode.SPLIT_4) }
            )
        )
    }

    private fun showActiveZoneSelector(anchor: View) {
        val visibleZones = splitBoardContainer.getVisibleZoneCount()
        val currentZone = splitBoardContainer.activeZoneIndex
        val options = (0 until visibleZones).map { idx ->
            val posHint = when (visibleZones) {
                2 -> if (idx == 0) "Left board" else "Right board"
                3 -> when (idx) {
                    0 -> "Left board"
                    1 -> "Center board"
                    else -> "Right board"
                }
                else -> "Column ${idx + 1}"
            }
            val zColor = splitBoardContainer.getZoneAccentColor(idx)
            com.techno.whiteboard.ui.TopDropdownOption(
                title = "Zone ${idx + 1}",
                subtitle = posHint,
                dotColor = zColor,
                badgeText = "Z${idx + 1}",
                badgeColor = zColor,
                isSelected = (idx == currentZone)
            ) {
                splitBoardContainer.setActiveZone(idx)
            }
        }
        com.techno.whiteboard.ui.TopToolbarDropdownHelper.show(
            context = this,
            anchor = anchor,
            headerTitle = "Active Zone",
            widthDp = 212,
            options = options
        )
    }

    private fun showSplitToolbarsModeMenu(anchor: View) {
        val separate = splitBoardContainer.showSeparateToolbars
        val d = resources.displayMetrics.density
        var popupRef: PopupWindow? = null

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        fun makeOption(label: String, isActive: Boolean, onClick: () -> Unit): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                setBackgroundResource(if (isActive) R.drawable.bg_zone_chip_active else R.drawable.bg_zone_chip_idle)
                setPadding((10 * d).toInt(), (9 * d).toInt(), (10 * d).toInt(), (9 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(ImageView(this@MainActivity).apply {
                    setImageResource(R.drawable.ic_toolbar_toggle)
                    setColorFilter(if (isActive) Color.parseColor("#38BDF8") else Color.parseColor("#CBD5E1"))
                    layoutParams = LinearLayout.LayoutParams((17 * d).toInt(), (17 * d).toInt())
                })
                addView(TextView(this@MainActivity).apply {
                    text = label
                    setTextColor(if (isActive) Color.WHITE else Color.parseColor("#CBD5E1"))
                    textSize = 10f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(0, (5 * d).toInt(), 0, 0)
                })
                setOnClickListener {
                    popupRef?.dismiss()
                    onClick()
                }
            }
        }
        val optUnified = makeOption("Unified Bar", !separate) {
            if (splitBoardContainer.showSeparateToolbars) toggleSeparateToolbars()
        }
        val optSeparate = makeOption("Per-Zone Bars", separate) {
            if (!splitBoardContainer.showSeparateToolbars) toggleSeparateToolbars()
        }.apply {
            layoutParams = (layoutParams as LinearLayout.LayoutParams).apply { marginStart = (6 * d).toInt() }
        }
        row.addView(optUnified)
        row.addView(optSeparate)

        popupRef = com.techno.whiteboard.ui.SideToolbarPopoverHelper.showBelowTopBar(
            context = this,
            anchor = anchor,
            headerTitle = "Bottom Toolbars",
            contentView = row,
            cardWidthDp = 228
        )
    }

    private fun updateSplitActiveZoneChip(zoneIdx: Int = splitBoardContainer.activeZoneIndex) {
        tvSplitActiveZoneLabel.text = "Zone ${zoneIdx + 1}"
        val visibleZones = splitBoardContainer.getVisibleZoneCount()
        val zoneColor = splitBoardContainer.getZoneAccentColor(zoneIdx)
        val density = resources.displayMetrics.density
        viewSplitZoneDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(zoneColor)
            setStroke((1.5f * density).toInt().coerceAtLeast(1), Color.WHITE)
        }

        // Sync inline 1-tap zone pills [● 1] [● 2] [● 3] [● 4]
        val pillIds = listOf(R.id.btnSplitZone1, R.id.btnSplitZone2, R.id.btnSplitZone3, R.id.btnSplitZone4)
        val dotIds = listOf(R.id.dotSplitZone1, R.id.dotSplitZone2, R.id.dotSplitZone3, R.id.dotSplitZone4)
        for (i in pillIds.indices) {
            val pill = findViewById<LinearLayout>(pillIds[i]) ?: continue
            if (i >= visibleZones) {
                pill.visibility = View.GONE
                continue
            }
            pill.visibility = View.VISIBLE
            val isSel = (i == zoneIdx)
            pill.setBackgroundResource(if (isSel) R.drawable.bg_zone_chip_active else R.drawable.bg_zone_chip_idle)
            val labelTv = pill.getChildAt(1) as? TextView
            labelTv?.setTextColor(if (isSel) Color.WHITE else Color.parseColor("#CBD5E1"))
            findViewById<View>(dotIds[i])?.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(splitBoardContainer.getZoneAccentColor(i))
            }
        }
    }

    private fun setupZoomControls() {
        val currentCanvas = splitBoardContainer.getActiveCanvas()
        updateZoomPercentDisplay(currentCanvas.getZoomFactor())
        currentCanvas.onZoomChangeListener = { factor ->
            updateZoomPercentDisplay(factor)
        }

        btnZoomOut.setOnClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            canvas.zoomOut(1.2f)
            updateZoomPercentDisplay(canvas.getZoomFactor())
        }

        btnZoomIn.setOnClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            canvas.zoomIn(1.2f)
            updateZoomPercentDisplay(canvas.getZoomFactor())
        }

        btnZoomReset.setOnClickListener {
            val canvas = splitBoardContainer.getActiveCanvas()
            canvas.resetView()
            updateZoomPercentDisplay(canvas.getZoomFactor())
        }

        tvZoomPercent.setOnClickListener { v ->
            showZoomPresetsMenu(v)
        }

        // Direct tap on collapse chevron button
        btnZoomCollapse.setOnClickListener {
            hideZoomControls()
        }

        // Swipe left or moved to corner triggers hide
        llBottomRightZoomControls.onHideRequested = {
            hideZoomControls()
        }

        // Magnifying glass zoom pill: tap to expand zoom controls, or drag anywhere
        var unhideDownX = 0f
        var unhideDownY = 0f
        var unhideInitX = 0f
        var unhideInitY = 0f
        var isUnhideDragging = false
        val zoomTouchSlop = ViewConfiguration.get(this).scaledTouchSlop

        val zoomPillTouchListener = View.OnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    unhideDownX = event.rawX
                    unhideDownY = event.rawY
                    unhideInitX = llZoomUnhideOption.x
                    unhideInitY = llZoomUnhideOption.y
                    isUnhideDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - unhideDownX
                    val dy = event.rawY - unhideDownY
                    if (!isUnhideDragging && (abs(dx) > zoomTouchSlop || abs(dy) > zoomTouchSlop)) {
                        isUnhideDragging = true
                    }
                    if (isUnhideDragging) {
                        val parentView = llZoomUnhideOption.parent as? View
                        if (parentView != null && parentView.width > 0 && parentView.height > 0) {
                            val maxX = (parentView.width - llZoomUnhideOption.width).toFloat().coerceAtLeast(0f)
                            val maxY = (parentView.height - llZoomUnhideOption.height).toFloat().coerceAtLeast(0f)
                            llZoomUnhideOption.x = (unhideInitX + dx).coerceIn(0f, maxX)
                            llZoomUnhideOption.y = (unhideInitY + dy).coerceIn(0f, maxY)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isUnhideDragging) {
                        showZoomPresetsMenu(llZoomUnhideOption)
                    }
                    isUnhideDragging = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    isUnhideDragging = false
                    true
                }
                else -> false
            }
        }
        llZoomUnhideOption.setOnTouchListener(zoomPillTouchListener)
        btnZoomExpand.setOnTouchListener(zoomPillTouchListener)

        // By default zoom option stays in minimized form docked at bottom-right
        llBottomRightZoomControls.visibility = View.GONE
        llZoomUnhideOption.visibility = View.VISIBLE

        val dm = resources.displayMetrics
        val initPillW = 38f * dm.density
        val initPillH = 38f * dm.density
        llZoomUnhideOption.x = (dm.widthPixels - initPillW - 24f * dm.density).coerceAtLeast(0f)
        llZoomUnhideOption.y = (dm.heightPixels - initPillH - 14f * dm.density).coerceAtLeast(0f)

        var hasUserMovedZoomPill = false
        val placeZoomBottomRight = {
            val parentView = llZoomUnhideOption.parent as? View
            val rawW = parentView?.width ?: 0
            val rawH = parentView?.height ?: 0
            val parentW = if (rawW > 0) rawW.toFloat() else dm.widthPixels.toFloat()
            val parentH = if (rawH > 0) rawH.toFloat() else dm.heightPixels.toFloat()
            if (llZoomUnhideOption.width == 0) {
                llZoomUnhideOption.measure(
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                )
            }
            val pillW = if (llZoomUnhideOption.width > 0) llZoomUnhideOption.width.toFloat()
                        else (llZoomUnhideOption.measuredWidth.toFloat().takeIf { it > 0 } ?: (38f * dm.density))
            val pillH = if (llZoomUnhideOption.height > 0) llZoomUnhideOption.height.toFloat()
                        else (llZoomUnhideOption.measuredHeight.toFloat().takeIf { it > 0 } ?: (38f * dm.density))
            val marginEnd = 24f * dm.density
            val marginBottom = 14f * dm.density
            llZoomUnhideOption.x = (parentW - pillW - marginEnd).coerceAtLeast(0f)
            llZoomUnhideOption.y = (parentH - pillH - marginBottom).coerceAtLeast(0f)
        }
        llZoomUnhideOption.post { placeZoomBottomRight() }
        (llZoomUnhideOption.parent as? View)?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (!hasUserMovedZoomPill && llZoomUnhideOption.visibility == View.VISIBLE &&
                !llZoomUnhideOption.isPressed
            ) {
                placeZoomBottomRight()
            }
        }
        llZoomUnhideOption.setOnTouchListener { v, ev ->
            if (ev.action == MotionEvent.ACTION_MOVE) hasUserMovedZoomPill = true
            zoomPillTouchListener.onTouch(v, ev)
        }
    }

    private fun hideZoomControls() {
        if (llBottomRightZoomControls.visibility != View.VISIBLE) return

        val parentView = llBottomRightZoomControls.parent as? View
        val currentX = llBottomRightZoomControls.x
        val currentY = llBottomRightZoomControls.y

        if (parentView != null && parentView.width > 0 && parentView.height > 0) {
            val dm = resources.displayMetrics
            val pillW = 38f * dm.density
            val pillH = 38f * dm.density
            val dockX = if (currentX < parentView.width / 2) {
                16f * dm.density
            } else {
                (parentView.width - pillW - (16f * dm.density)).coerceAtLeast(0f)
            }
            val dockY = currentY.coerceIn(
                16f * dm.density,
                (parentView.height - pillH - (16f * dm.density)).coerceAtLeast(0f)
            )
            llZoomUnhideOption.x = dockX
            llZoomUnhideOption.y = dockY
        }

        val zoomScale = computeZoomUiScale()
        llBottomRightZoomControls.animate()
            .alpha(0f)
            .scaleX(zoomScale * 0.7f)
            .scaleY(zoomScale * 0.7f)
            .setDuration(180)
            .withEndAction {
                llBottomRightZoomControls.visibility = View.GONE
                llBottomRightZoomControls.alpha = 1f
                llBottomRightZoomControls.scaleX = zoomScale
                llBottomRightZoomControls.scaleY = zoomScale

                llZoomUnhideOption.alpha = 0f
                llZoomUnhideOption.scaleX = zoomScale * 0.7f
                llZoomUnhideOption.scaleY = zoomScale * 0.7f
                llZoomUnhideOption.visibility = View.VISIBLE
                llZoomUnhideOption.animate()
                    .alpha(1f)
                    .scaleX(zoomScale)
                    .scaleY(zoomScale)
                    .setDuration(150)
                    .start()
            }
            .start()
    }

    private fun unhideZoomControls() {
        if (llZoomUnhideOption.visibility != View.VISIBLE) return

        val parentView = llBottomRightZoomControls.parent as? View
        val unhideX = llZoomUnhideOption.x
        val unhideY = llZoomUnhideOption.y
        val zoomScale = computeZoomUiScale()

        if (parentView != null && parentView.width > 0 && parentView.height > 0) {
            val dm = resources.displayMetrics
            if (llBottomRightZoomControls.width == 0) {
                llBottomRightZoomControls.measure(
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                )
            }
            val effW = (if (llBottomRightZoomControls.width > 0) llBottomRightZoomControls.width.toFloat()
                       else (llBottomRightZoomControls.measuredWidth.toFloat().takeIf { it > 0 } ?: (180f * dm.density))) * zoomScale
            val effH = (if (llBottomRightZoomControls.height > 0) llBottomRightZoomControls.height.toFloat()
                       else (llBottomRightZoomControls.measuredHeight.toFloat().takeIf { it > 0 } ?: (40f * dm.density))) * zoomScale
            val pillW = (if (llZoomUnhideOption.width > 0) llZoomUnhideOption.width.toFloat() else (38f * dm.density)) * zoomScale
            val pillH = (if (llZoomUnhideOption.height > 0) llZoomUnhideOption.height.toFloat() else (38f * dm.density)) * zoomScale

            val targetX = if (unhideX > parentView.width / 2) {
                (unhideX + pillW - effW).coerceIn(0f, (parentView.width - effW).coerceAtLeast(0f))
            } else {
                unhideX.coerceIn(0f, (parentView.width - effW).coerceAtLeast(0f))
            }
            val targetY = (unhideY + (pillH - effH) / 2f).coerceIn(0f, (parentView.height.toFloat() - effH).coerceAtLeast(0f))
            llBottomRightZoomControls.x = targetX
            llBottomRightZoomControls.y = targetY
        }

        llZoomUnhideOption.animate()
            .alpha(0f)
            .scaleX(zoomScale * 0.7f)
            .scaleY(zoomScale * 0.7f)
            .setDuration(150)
            .withEndAction {
                llZoomUnhideOption.visibility = View.GONE
                llZoomUnhideOption.alpha = 1f
                llZoomUnhideOption.scaleX = zoomScale
                llZoomUnhideOption.scaleY = zoomScale

                llBottomRightZoomControls.alpha = 0f
                llBottomRightZoomControls.scaleX = zoomScale * 0.7f
                llBottomRightZoomControls.scaleY = zoomScale * 0.7f
                llBottomRightZoomControls.visibility = View.VISIBLE
                llBottomRightZoomControls.animate()
                    .alpha(1f)
                    .scaleX(zoomScale)
                    .scaleY(zoomScale)
                    .setDuration(180)
                    .start()
            }
            .start()
    }

    private fun updateZoomPercentDisplay(factor: Float) {
        val percent = (factor * 100).toInt()
        tvZoomPercent.text = "$percent%"
        tvZoomPillPercent?.text = "$percent%"
    }

    private fun showZoomPresetsMenu(anchor: View) {
        val popupView = LayoutInflater.from(this).inflate(R.layout.popup_menu_zoom_presets, null)
        val density = resources.displayMetrics.density
        val menuWidth = (216 * density).toInt()
        val popupWindow = PopupWindow(
            popupView,
            menuWidth,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 24f * density
        }

        val canvas = splitBoardContainer.getActiveCanvas()
        val tvPopoverVal = popupView.findViewById<TextView>(R.id.tvPopoverZoomValue)

        fun refreshPopoverState() {
            val pct = (canvas.getZoomFactor() * 100).toInt()
            tvPopoverVal?.text = "$pct%"
            val chips = listOf(
                R.id.btnZoom50 to (R.id.ivCheckZoom50 to 50),
                R.id.btnZoom75 to (R.id.ivCheckZoom75 to 75),
                R.id.btnZoom100 to (R.id.ivCheckZoom100 to 100),
                R.id.btnZoom150 to (R.id.ivCheckZoom150 to 150),
                R.id.btnZoom200 to (R.id.ivCheckZoom200 to 200)
            )
            for ((btnId, pair) in chips) {
                val isMatch = pct == pair.second
                popupView.findViewById<View>(btnId)?.setBackgroundResource(
                    if (isMatch) R.drawable.bg_bottom_tool_active else R.drawable.bg_browser_chip
                )
                popupView.findViewById<ImageView>(pair.first)?.visibility =
                    if (isMatch) View.VISIBLE else View.GONE
            }
        }
        refreshPopoverState()

        popupView.findViewById<View>(R.id.btnPopoverZoomOut)?.setOnClickListener {
            canvas.zoomOut(1.2f)
            updateZoomPercentDisplay(canvas.getZoomFactor())
            refreshPopoverState()
        }
        popupView.findViewById<View>(R.id.btnPopoverZoomIn)?.setOnClickListener {
            canvas.zoomIn(1.2f)
            updateZoomPercentDisplay(canvas.getZoomFactor())
            refreshPopoverState()
        }
        popupView.findViewById<View>(R.id.btnPopoverZoomReset)?.setOnClickListener {
            canvas.resetView()
            updateZoomPercentDisplay(canvas.getZoomFactor())
            refreshPopoverState()
        }

        fun applyZoom(targetFactor: Float) {
            canvas.setZoomFactor(targetFactor)
            updateZoomPercentDisplay(targetFactor)
            popupWindow.dismiss()
        }

        popupView.findViewById<View>(R.id.btnZoom50).setOnClickListener { applyZoom(0.5f) }
        popupView.findViewById<View>(R.id.btnZoom75).setOnClickListener { applyZoom(0.75f) }
        popupView.findViewById<View>(R.id.btnZoom100).setOnClickListener {
            canvas.resetView()
            updateZoomPercentDisplay(canvas.getZoomFactor())
            popupWindow.dismiss()
        }
        popupView.findViewById<View>(R.id.btnZoom150).setOnClickListener { applyZoom(1.5f) }
        popupView.findViewById<View>(R.id.btnZoom200).setOnClickListener { applyZoom(2.0f) }
        popupView.findViewById<View>(R.id.btnZoomFit).setOnClickListener {
            canvas.fitContentToScreen()
            updateZoomPercentDisplay(canvas.getZoomFactor())
            popupWindow.dismiss()
        }

        popupView.measure(
            View.MeasureSpec.makeMeasureSpec(menuWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val railShift = rightRailAvoidOffsetPx(anchor)
        val xOffset = (anchor.width - menuWidth - railShift).coerceAtMost(0)
        val yOffset = -(anchor.height + popupView.measuredHeight + (8 * density).toInt())
        popupWindow.showAsDropDown(anchor, xOffset, yOffset)
    }

    private fun showSplitBrowserMenu(anchor: View) {
        val visibleZones = splitBoardContainer.getVisibleZoneCount()
        val activeIdx = splitBoardContainer.activeZoneIndex
        val d = resources.displayMetrics.density
        var popupRef: PopupWindow? = null

        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        for (i in 0 until visibleZones) {
            val zColor = splitBoardContainer.getZoneAccentColor(i)
            val isAct = (i == activeIdx)
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                setBackgroundResource(if (isAct) R.drawable.bg_zone_chip_active else R.drawable.bg_zone_chip_idle)
                setPadding((6 * d).toInt(), (9 * d).toInt(), (6 * d).toInt(), (9 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i > 0) marginStart = (5 * d).toInt()
                }
                addView(View(this@MainActivity).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(zColor)
                    }
                    layoutParams = LinearLayout.LayoutParams((8 * d).toInt(), (8 * d).toInt())
                })
                addView(TextView(this@MainActivity).apply {
                    text = "Z${i + 1}"
                    setTextColor(if (isAct) Color.WHITE else Color.parseColor("#E2E8F0"))
                    textSize = 11f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(0, (4 * d).toInt(), 0, 0)
                })
                setOnClickListener {
                    popupRef?.dismiss()
                    openFloatingBrowser(i)
                }
            }
            grid.addView(tile)
        }

        popupRef = com.techno.whiteboard.ui.SideToolbarPopoverHelper.showBelowTopBar(
            context = this,
            anchor = anchor,
            headerTitle = "Open Browser in Zone",
            contentView = grid,
            cardWidthDp = (visibleZones * 56 + 24).coerceIn(190, 260)
        )
    }

    private fun updateSplitTopToolbarPosition(align: String, animate: Boolean = true) {
        splitTopToolbarAlign = align
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_SPLIT_TOP_TOOLBAR_ALIGN, align)
            .apply()
        llSplitTopToolbar.post {
            val parentW = (llSplitTopToolbar.parent as? View)?.width?.toFloat()?.takeIf { it > 0f }
                ?: resources.displayMetrics.widthPixels.toFloat()
            if (llSplitTopToolbar.width == 0) {
                llSplitTopToolbar.measure(
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                )
            }
            val w = llSplitTopToolbar.width.toFloat().takeIf { it > 0f }
                ?: llSplitTopToolbar.measuredWidth.toFloat()
            val scale = llSplitTopToolbar.scaleX.takeIf { it > 0f } ?: 1f
            llSplitTopToolbar.pivotX = w / 2f
            llSplitTopToolbar.pivotY = 0f
            val marginPx = 14f * resources.displayMetrics.density
            val targetX = when (align) {
                "left" -> marginPx - w * (1f - scale) / 2f
                "right" -> (parentW - marginPx - w * (1f + scale) / 2f)
                else -> (parentW - w) / 2f
            }
            val minX = marginPx - w * (1f - scale) / 2f
            val maxX = (parentW - marginPx - w * (1f + scale) / 2f).coerceAtLeast(minX)
            val clampedX = targetX.coerceIn(minX, maxX)
            if (animate) {
                llSplitTopToolbar.animate().x(clampedX).setDuration(200).start()
            } else {
                llSplitTopToolbar.x = clampedX
            }
        }
    }

    /**
     * Spawns a dedicated draggable, resizable FloatingBrowserView instance
     * bound to a specific split-screen zone. Multiple browsers can run at once!
     */
    fun openFloatingBrowser(targetZoneIndex: Int?) {
        // In Single Canvas mode, allow only ONE floating browser; tapping again hides/shows it
        // while keeping the loaded webpage alive in memory.
        if (splitBoardContainer.splitMode == SplitMode.FULL_SCREEN) {
            val existing = activeBrowsers.firstOrNull()
            if (existing != null) {
                if (existing.visibility == View.VISIBLE) {
                    existing.visibility = View.GONE
                } else {
                    existing.visibility = View.VISIBLE
                    existing.bringToFront()
                }
                updateSidebarActiveStates()
                return
            }
        }

        val zoneIdx = targetZoneIndex ?: splitBoardContainer.activeZoneIndex
        val targetCanvas = splitBoardContainer.getCanvasForZone(zoneIdx)
        val zoneName = "Zone ${zoneIdx + 1}"

        val browser = FloatingBrowserView(this)
        browser.setTargetZone(zoneName, zoneIdx)

        val dm = resources.displayMetrics
        val screenW = dm.widthPixels
        val screenH = dm.heightPixels

        // Dynamic positioning so multiple browsers for each split screen stay strictly inside their zone!
        if (splitBoardContainer.splitMode == SplitMode.FULL_SCREEN) {
            val offset = (activeBrowsers.size * 20 * dm.density).toInt()

            // Calculate height so it stops cleanly above bottom toolbar with zero overlap
            val bottomToolbar = findViewById<View>(R.id.llUnifiedBottomToolbar)
            val tbBottomTop = if (bottomToolbar != null && bottomToolbar.y > 0) bottomToolbar.y else (screenH - 72f * dm.density)
            val startY = 12f * dm.density
            val maxAllowedHeight = (tbBottomTop - startY - (12f * dm.density)).toInt()

            val browserW = (screenW * 0.36f).toInt().coerceIn((290 * dm.density).toInt(), (480 * dm.density).toInt())
            val browserH = (maxAllowedHeight * 0.96f).toInt().coerceIn((200 * dm.density).toInt(), maxAllowedHeight)
            browser.setCustomDimensions(browserW, browserH)

            // Add view to container first so its parent and root view hierarchy are established
            flFloatingBrowserContainer.addView(browser)

            val bounds = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(browser, browserW.toFloat(), browserH.toFloat())

            // Clean dock to the right of left toolbar with a tight, neat gap (6dp) so there is not too much gap
            val globalToolbar = findViewById<View>(R.id.llGlobalToolbar)
            val tbRightRel = if (globalToolbar != null && globalToolbar.visibility == View.VISIBLE) {
                val tbScaleX = if (globalToolbar.scaleX > 0) globalToolbar.scaleX else 1.0f
                val w = if (globalToolbar.width > 0) globalToolbar.width.toFloat() else (44f * dm.density)
                globalToolbar.x + (w * tbScaleX)
            } else {
                72f * dm.density
            }
            val startX = maxOf(bounds.minX, tbRightRel + (6f * dm.density))

            browser.x = (startX + offset).coerceAtMost(bounds.maxX)
            browser.y = (startY + offset).coerceIn(bounds.minY, bounds.maxY)
        } else {
            val zoneBounds = splitBoardContainer.getZoneBounds(zoneIdx)
            val visibleCount = splitBoardContainer.getVisibleZoneCount().coerceAtLeast(1)
            val zoneAvailW = if (zoneBounds.width() > 0f && zoneBounds.width() < screenW) {
                zoneBounds.width()
            } else {
                screenW.toFloat() / visibleCount
            }
            val rawW = when (splitBoardContainer.splitMode) {
                SplitMode.SPLIT_4 -> (screenW * 0.23f).toInt()
                SplitMode.SPLIT_3 -> (screenW * 0.29f).toInt()
                else -> (screenW * 0.34f).toInt()
            }
            val minZoneW = (140 * dm.density).toInt()
            val maxZoneW = (zoneAvailW - 10f * dm.density).toInt().coerceAtLeast(minZoneW)
            val browserW = rawW.coerceIn(minZoneW, maxZoneW)
            val rawH = (screenH * 0.80f).toInt()
            val maxZoneH = (zoneBounds.height() - 16f * dm.density).toInt().coerceAtLeast((180 * dm.density).toInt())
            val browserH = rawH.coerceIn((180 * dm.density).toInt(), maxZoneH)
            browser.setCustomDimensions(browserW, browserH)

            flFloatingBrowserContainer.addView(browser)

            val bounds = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(
                browser,
                browserW.toFloat(),
                browserH.toFloat(),
                restrictToZoneIndex = zoneIdx
            )
            val sameZoneCount = activeBrowsers.count { it.getResolvedZoneIndex(-1) == zoneIdx }
            val offset = sameZoneCount * 14f * dm.density
            val centeredX = zoneBounds.left + (zoneAvailW - browserW) / 2f + offset
            browser.x = centeredX.coerceIn(bounds.minX, bounds.maxX)
            browser.y = (bounds.minY + offset).coerceIn(bounds.minY, bounds.maxY)
        }

        // Configure Maximize Bounds: Covers full canvas avoiding toolbars in single-screen,
        // or covers exact zone full screen in split-screen mode
        browser.onMaximizeBoundsProvider = {
            val dMetrics = resources.displayMetrics
            val sW = dMetrics.widthPixels.toFloat()
            val sH = dMetrics.heightPixels.toFloat()
            if (splitBoardContainer.splitMode == SplitMode.FULL_SCREEN) {
                val globalToolbar = findViewById<View>(R.id.llGlobalToolbar)
                val bottomToolbar = findViewById<View>(R.id.llUnifiedBottomToolbar)

                val isDockedLeft = if (globalToolbar != null && globalToolbar.visibility == View.VISIBLE && globalToolbar.width > 0) {
                    val tbScaleX = if (globalToolbar.scaleX > 0) globalToolbar.scaleX else 1.0f
                    val tbWidth = globalToolbar.width * tbScaleX
                    (globalToolbar.x + tbWidth / 2f) < (sW / 2f)
                } else {
                    currentToolbarSide == "left"
                }

                val left = if (globalToolbar != null && globalToolbar.visibility == View.VISIBLE && isDockedLeft) {
                    val tbScaleX = if (globalToolbar.scaleX > 0) globalToolbar.scaleX else 1.0f
                    val w = if (globalToolbar.width > 0) globalToolbar.width.toFloat() else (44f * dMetrics.density)
                    globalToolbar.x + (w * tbScaleX) + (4f * dMetrics.density)
                } else {
                    4f * dMetrics.density
                }

                val right = if (globalToolbar != null && globalToolbar.visibility == View.VISIBLE && !isDockedLeft) {
                    globalToolbar.x - (4f * dMetrics.density)
                } else {
                    sW - (4f * dMetrics.density)
                }

                val top = 4f * dMetrics.density

                val bottom = if (bottomToolbar != null && bottomToolbar.visibility == View.VISIBLE && bottomToolbar.y > 0) {
                    bottomToolbar.y - (4f * dMetrics.density)
                } else {
                    sH - (64f * dMetrics.density)
                }

                android.graphics.RectF(left, top, right, bottom)
            } else {
                val resolvedZone = browser.getResolvedZoneIndex(zoneIdx).coerceIn(0, (splitBoardContainer.getVisibleZoneCount() - 1).coerceAtLeast(0))
                val zoneBounds = splitBoardContainer.getZoneBounds(resolvedZone)
                val splitToolbar = findViewById<View>(R.id.llSplitTopToolbar)
                val bottomToolbar = findViewById<View>(R.id.llUnifiedBottomToolbar)

                var top = zoneBounds.top + (4f * dMetrics.density)
                if (splitToolbar != null && splitToolbar.visibility == View.VISIBLE && splitToolbar.height > 0) {
                    val tbScaleY = if (splitToolbar.scaleY > 0) splitToolbar.scaleY else 1.0f
                    val tbBottom = splitToolbar.y + (splitToolbar.height * tbScaleY)
                    top = maxOf(top, tbBottom + (4f * dMetrics.density))
                }

                var bottom = zoneBounds.bottom - (4f * dMetrics.density)
                if (bottomToolbar != null && bottomToolbar.visibility == View.VISIBLE && bottomToolbar.y > 0) {
                    bottom = minOf(bottom, bottomToolbar.y - (4f * dMetrics.density))
                }

                android.graphics.RectF(
                    zoneBounds.left + (4f * dMetrics.density),
                    top,
                    zoneBounds.right - (4f * dMetrics.density),
                    bottom
                )
            }
        }

        browser.onCaptureImage = { bitmap ->
            targetCanvas.addImageAtCenter(bitmap)
        }

        browser.onCloseListener = {
            flFloatingBrowserContainer.removeView(browser)
            activeBrowsers.remove(browser)
            updateSidebarActiveStates()
        }

        activeBrowsers.add(browser)
        updateSidebarActiveStates()
    }

    /**
     * Toggles or opens the single floating, draggable, and resizable Timer/Stopwatch view.
     * Only ONE instance exists across the app, persisting seamlessly across split screen modes.
     */
    fun toggleFloatingTimer() {
        flFloatingTimerContainer.bringToFront()
        if (activeTimerView != null) {
            val timer = activeTimerView!!
            if (timer.visibility == View.VISIBLE) {
                timer.bringToFront()
            } else {
                timer.visibility = View.VISIBLE
                timer.bringToFront()
            }
            return
        }

        val timer = FloatingTimerView(this)
        activeTimerView = timer

        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        flFloatingTimerContainer.addView(timer, lp)

        // Apply saved scale multiplied by responsive screen scale
        val effectiveTimerScale = timerScale * com.techno.whiteboard.ui.UiScaleHelper.computeResponsiveScale(this)
        timer.applyScale(effectiveTimerScale)

        val dm = resources.displayMetrics
        val baseSizePx = 142 * dm.density
        val effectiveW = baseSizePx * effectiveTimerScale
        val effectiveH = baseSizePx * effectiveTimerScale
        val bounds = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(timer, effectiveW, effectiveH)

        timer.x = bounds.maxX
        timer.y = bounds.minY

        timer.post {
            val effW = (if (timer.width > 0) timer.width else (baseSizePx).toInt()) * timer.scaleX
            val effH = (if (timer.height > 0) timer.height else (baseSizePx).toInt()) * timer.scaleY
            val b = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(timer, effW, effH)
            timer.x = b.maxX
            timer.y = b.minY
        }

        timer.onCloseListener = {
            flFloatingTimerContainer.removeView(timer)
            activeTimerView = null
            updateSidebarActiveStates()
        }

        timer.onScaleChangeListener = { newScale ->
            timerScale = newScale
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            val timer = activeTimerView
            if (timer != null && timer.isResizeModeActive) {
                val loc = IntArray(2)
                timer.getLocationOnScreen(loc)
                val s = timer.scaleX
                val left = loc[0].toFloat()
                val top = loc[1].toFloat()
                val right = left + timer.width * s
                val bottom = top + timer.height * s
                if (ev.rawX < left || ev.rawX > right || ev.rawY < top || ev.rawY > bottom) {
                    timer.hideResizeMode()
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    fun showScoreboardMenu(anchor: View) {
        val currentMode = ScoreboardManager.mode
        val isFromFullSidebar = (splitBoardContainer.splitMode == SplitMode.FULL_SCREEN)
        if (isFromFullSidebar) {
            val opts = mutableListOf(
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "Unified Board",
                    iconRes = R.drawable.ic_trophy,
                    iconTint = Color.parseColor("#CBD5E1"),
                    isSelected = (currentMode == ScoreboardMode.UNIFIED)
                ) { showUnifiedScoreboard() },
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "Per-Zone Boards",
                    iconRes = R.drawable.ic_split_layout_2,
                    iconTint = Color.parseColor("#CBD5E1"),
                    isSelected = (currentMode == ScoreboardMode.SEPARATE)
                ) { showSeparateScoreboards() },
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "Winner & Rankings",
                    iconRes = R.drawable.ic_trophy,
                    iconTint = Color.parseColor("#FBBF24")
                ) { showScoreboardResultsDialog() },
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "Reset Scores",
                    iconRes = R.drawable.ic_reset,
                    iconTint = Color.parseColor("#CBD5E1")
                ) { ScoreboardManager.resetAllScores() }
            )
            if (currentMode != ScoreboardMode.OFF) {
                opts.add(
                    com.techno.whiteboard.ui.SidePopoverOption(
                        title = "Hide Scoreboard",
                        iconRes = R.drawable.ic_close,
                        isDanger = true
                    ) { closeAllScoreboards() }
                )
            }
            activeSidebarPopoverAnchor = anchor
            updateSidebarActiveStates()
            com.techno.whiteboard.ui.SideToolbarPopoverHelper.showList(
                context = this,
                anchor = anchor,
                headerTitle = "Scoreboard",
                options = opts,
                dockedLeft = (topToolbarSide == "left"),
                widthDp = 196,
                onDismiss = {
                    if (activeSidebarPopoverAnchor === anchor) activeSidebarPopoverAnchor = null
                    updateSidebarActiveStates()
                }
            )
            return
        }
        val d = resources.displayMetrics.density
        var popupRef: PopupWindow? = null
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Segmented 3-Pill Mode Strip: Off | Per-Zone | Unified
        val segRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, (7 * d).toInt())
        }
        listOf(
            Triple("Off", ScoreboardMode.OFF) { closeAllScoreboards() },
            Triple("Per-Zone", ScoreboardMode.SEPARATE) { showSeparateScoreboards() },
            Triple("Unified", ScoreboardMode.UNIFIED) { showUnifiedScoreboard() }
        ).forEachIndexed { idx, (label, mode, action) ->
            val sel = (mode == currentMode)
            val pill = TextView(this).apply {
                text = label
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                setTextColor(if (sel) Color.WHITE else Color.parseColor("#CBD5E1"))
                setBackgroundResource(if (sel) R.drawable.bg_zone_chip_active else R.drawable.bg_zone_chip_idle)
                layoutParams = LinearLayout.LayoutParams(0, (30 * d).toInt(), 1f).apply {
                    if (idx > 0) marginStart = (5 * d).toInt()
                }
                setOnClickListener { popupRef?.dismiss(); action() }
            }
            segRow.addView(pill)
        }
        root.addView(segRow)

        val inf = layoutInflater
        fun addRow(title: String, iconRes: Int, tint: String, onClick: () -> Unit) {
            val r = inf.inflate(R.layout.item_side_popover_row, root, false)
            r.setBackgroundResource(R.drawable.bg_side_popover_row)
            r.findViewById<View>(R.id.flSidePopoverIconBox).background = GradientDrawable().apply {
                setColor(Color.parseColor("#1AFFFFFF"))
                cornerRadius = 7f * d
            }
            r.findViewById<ImageView>(R.id.ivSidePopoverIcon).apply {
                setImageResource(iconRes)
                setColorFilter(Color.parseColor(tint))
            }
            r.findViewById<TextView>(R.id.tvSidePopoverTitle).apply {
                text = title
                setTextColor(Color.parseColor("#E2E8F0"))
            }
            r.setOnClickListener { popupRef?.dismiss(); onClick() }
            root.addView(r)
        }
        addRow("Winner & Rankings", R.drawable.ic_trophy, "#FBBF24") { showScoreboardResultsDialog() }
        addRow("Reset All Scores", R.drawable.ic_reset, "#CBD5E1") { ScoreboardManager.resetAllScores() }

        popupRef = com.techno.whiteboard.ui.SideToolbarPopoverHelper.showBelowTopBar(
            context = this,
            anchor = anchor,
            headerTitle = "Scoreboard",
            contentView = root,
            cardWidthDp = 228
        )
    }

    private fun updateScoreboardTrophyIcons(active: Boolean) {
        val splitTint = if (active) Color.parseColor("#FBBF24") else Color.parseColor("#F59E0B")
        findViewById<ImageButton>(R.id.btnSplitScoreboard)?.setColorFilter(splitTint)
        updateSidebarActiveStates()
    }

    private fun setSideToolbarCollapsed(collapsed: Boolean, animate: Boolean = true) {
        isSideToolbarCollapsed = collapsed
        if (splitBoardContainer.splitMode != SplitMode.FULL_SCREEN) {
            llGlobalToolbar.visibility = View.GONE
            llGlobalToolbarCollapsed.visibility = View.GONE
            return
        }
        val slideOffset = if (topToolbarSide == "left") -18f * resources.displayMetrics.density else 18f * resources.displayMetrics.density
        if (collapsed) {
            if (animate) {
                llGlobalToolbar.animate()
                    .alpha(0f)
                    .translationX(slideOffset)
                    .setDuration(140L)
                    .withEndAction {
                        llGlobalToolbar.visibility = View.GONE
                        llGlobalToolbar.alpha = 1f
                        llGlobalToolbar.translationX = 0f
                        llGlobalToolbarCollapsed.visibility = View.VISIBLE
                        updateSidebarActiveStates()
                    }
                    .start()
            } else {
                llGlobalToolbar.visibility = View.GONE
                llGlobalToolbarCollapsed.visibility = View.VISIBLE
            }
        } else {
            llGlobalToolbarCollapsed.visibility = View.GONE
            llGlobalToolbar.visibility = View.VISIBLE
            if (animate) {
                llGlobalToolbar.alpha = 0f
                llGlobalToolbar.translationX = slideOffset
                llGlobalToolbar.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .setDuration(160L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            } else {
                llGlobalToolbar.alpha = 1f
                llGlobalToolbar.translationX = 0f
            }
        }
        updateSidebarActiveStates()
    }

    private fun updateSidebarActiveStates() {
        val activeIcon = Color.parseColor("#38BDF8")
        val goldIcon = Color.parseColor("#FBBF24")
        val neutralIcon = Color.parseColor("#CBD5E1")

        fun styleBtn(id: Int, isActive: Boolean, accentColor: Int = activeIcon) {
            val btn = findViewById<ImageButton>(id) ?: return
            if (isActive) {
                btn.setBackgroundResource(R.drawable.bg_sidebar_icon_active)
                btn.setColorFilter(accentColor)
            } else {
                btn.setBackgroundResource(R.drawable.bg_sidebar_icon_btn)
                btn.setColorFilter(neutralIcon)
            }
        }

        val btnSplit = findViewById<ImageButton>(R.id.btnGlobalSplit)
        val btnTemplates = findViewById<ImageButton>(R.id.btnGlobalTemplates)
        val btnBrowser = findViewById<ImageButton>(R.id.btnGlobalBrowser)
        val btnTimer = findViewById<ImageButton>(R.id.btnGlobalTimer)
        val btnScore = findViewById<ImageButton>(R.id.btnGlobalScoreboard)
        val btnPdf = findViewById<ImageButton>(R.id.btnGlobalPdf)
        val btnExport = findViewById<ImageButton>(R.id.btnGlobalExport)

        val splitActive = splitBoardContainer.splitMode != SplitMode.FULL_SCREEN || activeSidebarPopoverAnchor === btnSplit
        val bgActive = activeSidebarPopoverAnchor === btnTemplates
        val browserActive = activeBrowsers.any { it.visibility == View.VISIBLE }
        val timerActive = activeTimerView != null && activeTimerView?.visibility == View.VISIBLE
        val scoreActive = ScoreboardManager.mode != ScoreboardMode.OFF || activeSidebarPopoverAnchor === btnScore
        val pdfActive = activeSidebarPopoverAnchor === btnPdf
        val exportActive = activeSidebarPopoverAnchor === btnExport

        styleBtn(R.id.btnGlobalSplit, splitActive)
        styleBtn(R.id.btnGlobalTemplates, bgActive)
        styleBtn(R.id.btnGlobalBrowser, browserActive)
        styleBtn(R.id.btnGlobalTimer, timerActive)
        styleBtn(R.id.btnGlobalScoreboard, scoreActive, goldIcon)
        styleBtn(R.id.btnGlobalPdf, pdfActive)
        styleBtn(R.id.btnGlobalExport, exportActive)
        styleBtn(R.id.btnGlobalSettings, false)

        val anyAppActive = browserActive || timerActive || (ScoreboardManager.mode != ScoreboardMode.OFF)
        viewCollapsedActiveDot.visibility = if (anyAppActive) View.VISIBLE else View.GONE
    }

    private fun showSplitLayoutPopover(anchor: View, fromTopBar: Boolean = false) {
        val currentMode = splitBoardContainer.splitMode
        val content = layoutInflater.inflate(R.layout.popover_split_layout, null)
        var popupRef: android.widget.PopupWindow? = null

        val tiles = listOf(
            Triple(R.id.tileSplit1, R.id.ivSplitTile1 to R.id.tvSplitTile1, SplitMode.FULL_SCREEN),
            Triple(R.id.tileSplit2, R.id.ivSplitTile2 to R.id.tvSplitTile2, SplitMode.SPLIT_2),
            Triple(R.id.tileSplit3, R.id.ivSplitTile3 to R.id.tvSplitTile3, SplitMode.SPLIT_3),
            Triple(R.id.tileSplit4, R.id.ivSplitTile4 to R.id.tvSplitTile4, SplitMode.SPLIT_4)
        )
        for ((tileId, pair, mode) in tiles) {
            val tile = content.findViewById<View>(tileId)
            val iv = content.findViewById<ImageView>(pair.first)
            val tv = content.findViewById<TextView>(pair.second)
            val isSelected = (mode == currentMode)
            tile.setBackgroundResource(if (isSelected) R.drawable.bg_side_popover_row_active else R.drawable.bg_side_popover_row)
            val tint = if (isSelected) Color.parseColor("#38BDF8") else Color.parseColor("#CBD5E1")
            iv.setColorFilter(tint)
            tv.setTextColor(if (isSelected) Color.WHITE else Color.parseColor("#CBD5E1"))
            tile.setOnClickListener {
                popupRef?.dismiss()
                splitBoardContainer.setSplitMode(mode)
                updateLayoutForSplitMode(mode)
            }
        }

        if (fromTopBar) {
            popupRef = com.techno.whiteboard.ui.SideToolbarPopoverHelper.showBelowTopBar(
                context = this,
                anchor = anchor,
                headerTitle = "Split Layout",
                contentView = content,
                cardWidthDp = 214
            )
            return
        }

        activeSidebarPopoverAnchor = anchor
        updateSidebarActiveStates()
        popupRef = com.techno.whiteboard.ui.SideToolbarPopoverHelper.showCustom(
            context = this,
            anchor = anchor,
            headerTitle = "Split Layout",
            contentView = content,
            dockedLeft = (topToolbarSide == "left"),
            cardWidthDp = 210,
            onDismiss = {
                if (activeSidebarPopoverAnchor === anchor) activeSidebarPopoverAnchor = null
                updateSidebarActiveStates()
            }
        )
    }

    private fun showBackgroundPopover(anchor: View, fromTopBar: Boolean = false) {
        val dm = resources.displayMetrics
        val density = dm.density
        val content = layoutInflater.inflate(R.layout.popover_background_picker, null)
        val isSplit = splitBoardContainer.splitMode != SplitMode.FULL_SCREEN
        var applyAllZones = true

        val llScope = content.findViewById<View>(R.id.llPopBgScope)
        val tvScopeAll = content.findViewById<TextView>(R.id.tvPopBgScopeAll)
        val tvScopeActive = content.findViewById<TextView>(R.id.tvPopBgScopeActive)
        llScope.visibility = if (isSplit) View.VISIBLE else View.GONE

        fun refreshScopeUi() {
            val activeBg = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#2E38BDF8"))
                cornerRadius = 6f * density
            }
            tvScopeAll.background = if (applyAllZones) activeBg else null
            tvScopeAll.setTextColor(if (applyAllZones) Color.WHITE else Color.parseColor("#94A3B8"))
            tvScopeActive.background = if (!applyAllZones) activeBg else null
            tvScopeActive.setTextColor(if (!applyAllZones) Color.WHITE else Color.parseColor("#94A3B8"))
        }
        refreshScopeUi()
        tvScopeAll.setOnClickListener { applyAllZones = true; refreshScopeUi() }
        tvScopeActive.setOnClickListener { applyAllZones = false; refreshScopeUi() }

        val activeCanvas = splitBoardContainer.getActiveCanvas()
        var currentColor = activeCanvas.canvasBackgroundColor
        var currentPattern = activeCanvas.patternType

        fun applyColor(color: Int) {
            currentColor = color
            if (!isSplit || applyAllZones) {
                splitBoardContainer.setGlobalBackgroundColor(color)
            } else {
                splitBoardContainer.setActiveZoneBackgroundColor(color)
            }
            val active = splitBoardContainer.getActiveCanvas()
            if (color == Color.WHITE && active.toolState.color == Color.WHITE) {
                for (i in 0 until splitBoardContainer.getVisibleZoneCount()) {
                    splitBoardContainer.getCanvasForZone(i).toolState.color = Color.BLACK
                }
                syncUnifiedToolbarState(active)
            } else if (color == Color.parseColor("#164E3D") && active.toolState.color == Color.BLACK) {
                for (i in 0 until splitBoardContainer.getVisibleZoneCount()) {
                    splitBoardContainer.getCanvasForZone(i).toolState.color = Color.WHITE
                }
                syncUnifiedToolbarState(active)
            }
            saveThemePreferences(active.canvasBackgroundColor, active.patternType)
        }

        fun applyPattern(pattern: PatternType) {
            currentPattern = pattern
            if (!isSplit || applyAllZones) {
                splitBoardContainer.setGlobalPattern(pattern)
            } else {
                splitBoardContainer.setActiveZonePattern(pattern)
            }
            val active = splitBoardContainer.getActiveCanvas()
            saveThemePreferences(active.canvasBackgroundColor, active.patternType)
        }

        // Color swatches (2 rows x 4)
        val palette = listOf(
            Color.parseColor("#164E3D"),
            Color.parseColor("#1E293B"),
            Color.parseColor("#090D16"),
            Color.parseColor("#0F2B5C"),
            Color.WHITE,
            Color.parseColor("#FAF7EE"),
            Color.parseColor("#F1F5F9"),
            Color.parseColor("#ECFDF5")
        )
        val row1 = content.findViewById<LinearLayout>(R.id.llPopBgColorsRow1)
        val row2 = content.findViewById<LinearLayout>(R.id.llPopBgColorsRow2)
        val swatchViews = mutableListOf<Pair<View, Int>>()

        fun refreshSwatches() {
            for ((v, c) in swatchViews) {
                val sel = (c == currentColor)
                val border = when {
                    sel -> Color.parseColor("#38BDF8")
                    c == Color.WHITE || c == Color.parseColor("#FAF7EE") || c == Color.parseColor("#F1F5F9") || c == Color.parseColor("#ECFDF5") -> Color.parseColor("#64748B")
                    else -> Color.parseColor("#475569")
                }
                v.background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(c)
                    setStroke(((if (sel) 2.5f else 1f) * density).toInt().coerceAtLeast(1), border)
                }
            }
        }

        palette.forEachIndexed { idx, col ->
            val holder = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, (30 * density).toInt(), 1f)
            }
            val dot = View(this).apply {
                val sz = (24 * density).toInt()
                layoutParams = FrameLayout.LayoutParams(sz, sz, Gravity.CENTER)
                isClickable = true
                isFocusable = true
            }
            holder.addView(dot)
            swatchViews.add(dot to col)
            dot.setOnClickListener {
                applyColor(col)
                refreshSwatches()
            }
            (if (idx < 4) row1 else row2).addView(holder)
        }
        refreshSwatches()

        // Pattern preview grid (3 rows x 3)
        val patterns = listOf(
            Triple(PatternType.NONE, "Blank", R.drawable.ic_pat_none),
            Triple(PatternType.SMALL_GRID, "Fine Grid", R.drawable.ic_pat_small_grid),
            Triple(PatternType.GRID, "Grid", R.drawable.ic_pat_grid),
            Triple(PatternType.LINED_RULED, "Ruled", R.drawable.ic_pat_ruled),
            Triple(PatternType.LINED_NOTEBOOK_MARGIN, "Margin", R.drawable.ic_pat_margin),
            Triple(PatternType.DOTTED, "Dots", R.drawable.ic_pat_dots),
            Triple(PatternType.ISOMETRIC, "Iso", R.drawable.ic_pat_iso),
            Triple(PatternType.MUSIC_STAFF, "Music", R.drawable.ic_pat_music),
            Triple(PatternType.HEXAGONAL, "Hex", R.drawable.ic_pat_hex)
        )
        val grid = content.findViewById<LinearLayout>(R.id.llPopBgPatternGrid)
        val patternTiles = mutableListOf<Triple<View, TextView, PatternType>>()

        fun refreshPatterns() {
            for ((tile, label, pat) in patternTiles) {
                val sel = (pat == currentPattern)
                tile.setBackgroundResource(if (sel) R.drawable.bg_side_popover_row_active else R.drawable.bg_side_popover_row)
                label.setTextColor(if (sel) Color.WHITE else Color.parseColor("#CBD5E1"))
            }
        }

        patterns.chunked(3).forEachIndexed { rIdx, rowItems ->
            val rLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (rIdx > 0) topMargin = (5 * density).toInt()
                }
            }
            rowItems.forEachIndexed { cIdx, (pat, title, iconRes) ->
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    isClickable = true
                    isFocusable = true
                    val p = (5 * density).toInt()
                    setPadding(p, p, p, p)
                    layoutParams = LinearLayout.LayoutParams(0, (46 * density).toInt(), 1f).apply {
                        if (cIdx > 0) marginStart = (4 * density).toInt()
                    }
                }
                val iv = ImageView(this).apply {
                    setImageResource(iconRes)
                    layoutParams = LinearLayout.LayoutParams((28 * density).toInt(), (19 * density).toInt())
                }
                val tv = TextView(this).apply {
                    text = title
                    textSize = 8.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(0, (3 * density).toInt(), 0, 0)
                    maxLines = 1
                }
                tile.addView(iv)
                tile.addView(tv)
                tile.setOnClickListener {
                    applyPattern(pat)
                    refreshPatterns()
                }
                patternTiles.add(Triple(tile, tv, pat))
                rLayout.addView(tile)
            }
            grid.addView(rLayout)
        }
        refreshPatterns()

        if (fromTopBar) {
            com.techno.whiteboard.ui.SideToolbarPopoverHelper.showBelowTopBar(
                context = this,
                anchor = anchor,
                headerTitle = "Background & Grid",
                contentView = content,
                cardWidthDp = 238
            )
            return
        }

        activeSidebarPopoverAnchor = anchor
        updateSidebarActiveStates()
        com.techno.whiteboard.ui.SideToolbarPopoverHelper.showCustom(
            context = this,
            anchor = anchor,
            headerTitle = "Background & Grid",
            contentView = content,
            dockedLeft = (topToolbarSide == "left"),
            cardWidthDp = 236,
            onDismiss = {
                if (activeSidebarPopoverAnchor === anchor) activeSidebarPopoverAnchor = null
                updateSidebarActiveStates()
            }
        )
    }

    private fun showImportPopover(anchor: View) {
        activeSidebarPopoverAnchor = anchor
        updateSidebarActiveStates()
        com.techno.whiteboard.ui.SideToolbarPopoverHelper.showList(
            context = this,
            anchor = anchor,
            headerTitle = "Import File",
            dockedLeft = (topToolbarSide == "left"),
            widthDp = 192,
            options = listOf(
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "PDF Document",
                    iconRes = R.drawable.ic_pdf,
                    badgeText = ".pdf"
                ) { openDocumentLauncher.launch(arrayOf("application/pdf")) },
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "Word Document",
                    iconRes = R.drawable.ic_pdf,
                    badgeText = ".docx"
                ) { openDocumentLauncher.launch(arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "*/*")) },
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "Excel / CSV",
                    iconRes = R.drawable.ic_template,
                    badgeText = ".xlsx"
                ) { openDocumentLauncher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv", "text/comma-separated-values", "*/*")) },
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "PowerPoint",
                    iconRes = R.drawable.ic_split_layout_1,
                    badgeText = ".pptx"
                ) { openDocumentLauncher.launch(arrayOf("application/vnd.openxmlformats-officedocument.presentationml.presentation", "*/*")) },
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "All Documents",
                    iconRes = R.drawable.ic_elements
                ) {
                    openDocumentLauncher.launch(
                        arrayOf(
                            "application/pdf",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                            "text/csv",
                            "text/comma-separated-values",
                            "*/*"
                        )
                    )
                }
            ),
            onDismiss = {
                if (activeSidebarPopoverAnchor === anchor) activeSidebarPopoverAnchor = null
                updateSidebarActiveStates()
            }
        )
    }

    private fun showExportPopover(anchor: View) {
        activeSidebarPopoverAnchor = anchor
        updateSidebarActiveStates()
        com.techno.whiteboard.ui.SideToolbarPopoverHelper.showList(
            context = this,
            anchor = anchor,
            headerTitle = "Export & Board",
            dockedLeft = (topToolbarSide == "left"),
            widthDp = 196,
            options = listOf(
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "Save as PNG",
                    iconRes = R.drawable.ic_export,
                    badgeText = "1×"
                ) { saveWhiteboardImage(scale = 1f) },
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "Save High-Res PNG",
                    iconRes = R.drawable.ic_export,
                    iconTint = Color.parseColor("#38BDF8"),
                    badgeText = "2×"
                ) { saveWhiteboardImage(scale = 2f) },
                com.techno.whiteboard.ui.SidePopoverOption(
                    title = "Clear Canvas",
                    iconRes = R.drawable.ic_clear,
                    isDanger = true
                ) {
                    android.app.AlertDialog.Builder(this)
                        .setTitle("Clear Canvas?")
                        .setMessage("Remove all drawings, text, and images from this board?")
                        .setPositiveButton("Clear") { _, _ ->
                            splitBoardContainer.getActiveCanvas().clearCanvas()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
            ),
            onDismiss = {
                if (activeSidebarPopoverAnchor === anchor) activeSidebarPopoverAnchor = null
                updateSidebarActiveStates()
            }
        )
    }

    fun showScoreboardResultsDialog() {
        val zoneCount = splitBoardContainer.getVisibleZoneCount().coerceAtLeast(2)
        val ranked = ScoreboardManager.getRankedZones(zoneCount)
        val topScore = ranked.firstOrNull()?.let { ScoreboardManager.getScore(it) } ?: 0
        val winners = ranked.filter { ScoreboardManager.getScore(it) == topScore }

        val headline = when {
            topScore <= 0 -> "No points scored yet"
            winners.size == 1 -> "${ScoreboardManager.getGroupName(winners[0])} Wins!"
            else -> "Tie: " + winners.joinToString(" & ") { ScoreboardManager.getGroupName(it) }
        }

        val density = resources.displayMetrics.density
        val pad = (18 * density).toInt()
        val container = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(pad, (16 * density).toInt(), pad, (12 * density).toInt())
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F172A"))
                cornerRadius = 16f * density
                setStroke((1.5f * density).toInt(), Color.parseColor("#334155"))
            }
        }

        val titleView = android.widget.TextView(this).apply {
            text = headline
            textSize = 18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#FBBF24"))
            gravity = android.view.Gravity.CENTER
            setPadding(0, 0, 0, (12 * density).toInt())
        }
        container.addView(titleView)

        ranked.forEachIndexed { rankIdx, zoneIdx ->
            val row = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding((10 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (8 * density).toInt())
                val lp = android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (6 * density).toInt() }
                layoutParams = lp
                background = GradientDrawable().apply {
                    setColor(if (rankIdx == 0 && topScore > 0) Color.parseColor("#1E293B") else Color.parseColor("#111827"))
                    cornerRadius = 10f * density
                    setStroke(1, ScoreboardManager.zoneColors.getOrElse(zoneIdx) { Color.GRAY })
                }
            }
            val rankTv = android.widget.TextView(this).apply {
                text = "#${rankIdx + 1}"
                textSize = 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(if (rankIdx == 0 && topScore > 0) Color.parseColor("#FBBF24") else Color.parseColor("#94A3B8"))
                minWidth = (30 * density).toInt()
            }
            val nameTv = android.widget.TextView(this).apply {
                text = ScoreboardManager.getGroupName(zoneIdx)
                textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(Color.WHITE)
                layoutParams = android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val scoreTv = android.widget.TextView(this).apply {
                text = "${ScoreboardManager.getScore(zoneIdx)} pts"
                textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ScoreboardManager.zoneColors.getOrElse(zoneIdx) { Color.WHITE })
            }
            row.addView(rankTv)
            row.addView(nameTv)
            row.addView(scoreTv)
            container.addView(row)
        }

        val dialog = android.app.AlertDialog.Builder(this)
            .setView(container)
            .setPositiveButton("New Round (Reset)") { _, _ ->
                ScoreboardManager.resetAllScores()
            }
            .setNegativeButton("Close", null)
            .create()
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dialog.show()
    }

    fun showUnifiedScoreboard() {
        flFloatingScoreboardContainer.bringToFront()
        llGlobalToolbar.bringToFront()
        llSplitTopToolbar.bringToFront()
        llUnifiedBottomToolbar.bringToFront()
        llZoomUnhideOption.bringToFront()

        // Turn off per-zone scoreboards
        splitBoardContainer.setPerZoneScoreboardsVisible(false)
        ScoreboardManager.setScoreboardMode(ScoreboardMode.UNIFIED)
        updateScoreboardTrophyIcons(true)

        val visibleZones = splitBoardContainer.getVisibleZoneCount().coerceAtLeast(2)

        if (activeScoreboardView != null) {
            val sb = activeScoreboardView!!
            sb.visibility = View.VISIBLE
            sb.visibleZoneCount = visibleZones
            sb.elevation = 42f * resources.displayMetrics.density
            sb.bringToFront()
            sb.updateScoresDisplay()
            sb.post {
                val safe = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(
                    sb,
                    sb.width.toFloat(),
                    sb.height.toFloat()
                )
                sb.x = sb.x.coerceIn(safe.minX, safe.maxX)
                sb.y = sb.y.coerceIn(safe.minY, safe.maxY)
            }
            return
        }

        val scoreboard = FloatingScoreboardView(this)
        scoreboard.visibleZoneCount = visibleZones
        scoreboard.elevation = 42f * resources.displayMetrics.density

        scoreboard.onSwitchToSeparateRequested = {
            showSeparateScoreboards()
        }

        scoreboard.onShowResultsRequested = {
            showScoreboardResultsDialog()
        }

        scoreboard.onCloseRequested = {
            closeAllScoreboards()
        }

        activeScoreboardView = scoreboard
        flFloatingScoreboardContainer.addView(
            scoreboard,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        scoreboard.bringToFront()
        scoreboard.post {
            val dm = resources.displayMetrics
            val safe = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(
                scoreboard,
                scoreboard.width.toFloat(),
                scoreboard.height.toFloat()
            )
            scoreboard.x = ((dm.widthPixels - scoreboard.width) / 2f).coerceIn(safe.minX, safe.maxX)
            scoreboard.y = safe.minY
        }
    }

    fun showSeparateScoreboards() {
        flFloatingScoreboardContainer.bringToFront()
        llGlobalToolbar.bringToFront()
        llSplitTopToolbar.bringToFront()
        llUnifiedBottomToolbar.bringToFront()
        llZoomUnhideOption.bringToFront()

        // Hide unified scoreboard if open
        if (activeScoreboardView != null) {
            activeScoreboardView!!.visibility = View.GONE
        }

        // Mode 2 requires split screen mode. If user is in FULL_SCREEN, switch to 2-Way split automatically!
        if (splitBoardContainer.splitMode == SplitMode.FULL_SCREEN) {
            splitBoardContainer.setSplitMode(SplitMode.SPLIT_2)
            updateLayoutForSplitMode(SplitMode.SPLIT_2)
        }

        ScoreboardManager.setScoreboardMode(ScoreboardMode.SEPARATE)
        splitBoardContainer.setPerZoneScoreboardsVisible(true)
        updateScoreboardTrophyIcons(true)
    }

    fun closeAllScoreboards() {
        ScoreboardManager.setScoreboardMode(ScoreboardMode.OFF)
        if (activeScoreboardView != null) {
            flFloatingScoreboardContainer.removeView(activeScoreboardView)
            activeScoreboardView = null
        }
        splitBoardContainer.setPerZoneScoreboardsVisible(false)
        updateScoreboardTrophyIcons(false)
    }

    private fun toggleSeparateToolbars() {
        val newMode = !splitBoardContainer.showSeparateToolbars
        splitBoardContainer.setSeparateToolbarsEnabled(newMode)

        if (newMode) {
            llUnifiedBottomToolbar.visibility = View.GONE
            tvSplitToolbarsStatus.text = "Per-Zone"
            ivSplitToolbarsIcon.setColorFilter(Color.parseColor("#38BDF8"))
        } else {
            llUnifiedBottomToolbar.visibility = View.VISIBLE
            tvSplitToolbarsStatus.text = "1 Bar"
            ivSplitToolbarsIcon.setColorFilter(Color.parseColor("#A78BFA"))
        }
        llSplitTopToolbar.post {
            updateSplitTopToolbarPosition(splitTopToolbarAlign, animate = false)
        }
    }

    private fun updateLayoutForSplitMode(mode: SplitMode) {
        if (mode == SplitMode.FULL_SCREEN) {
            llGlobalToolbar.visibility = if (isSideToolbarCollapsed) View.GONE else View.VISIBLE
            llGlobalToolbarCollapsed.visibility = if (isSideToolbarCollapsed) View.VISIBLE else View.GONE
            llSplitTopToolbar.visibility = View.GONE

            tvUnifiedActiveZoneBadge.visibility = View.GONE
            viewUnifiedSplitDivider.visibility = View.GONE
            btnUnifiedToolbarsToggle.visibility = View.GONE
            llUnifiedBottomToolbar.visibility = View.VISIBLE
        } else {
            llGlobalToolbar.visibility = View.GONE
            llGlobalToolbarCollapsed.visibility = View.GONE
            llSplitTopToolbar.visibility = View.VISIBLE

            tvSplitModeTitle.text = when (mode) {
                SplitMode.SPLIT_2 -> "2-Way"
                SplitMode.SPLIT_3 -> "3-Way"
                SplitMode.SPLIT_4 -> "4-Way"
                else -> "Split"
            }
            findViewById<ImageView>(R.id.ivSplitModeIcon)?.setImageResource(
                when (mode) {
                    SplitMode.SPLIT_3 -> R.drawable.ic_split_layout_3
                    SplitMode.SPLIT_4 -> R.drawable.ic_split_layout_4
                    else -> R.drawable.ic_split_layout_2
                }
            )

            tvUnifiedActiveZoneBadge.visibility = View.VISIBLE
            tvUnifiedActiveZoneBadge.text = "Z${splitBoardContainer.activeZoneIndex + 1}"
            updateSplitActiveZoneChip(splitBoardContainer.activeZoneIndex)

            viewUnifiedSplitDivider.visibility = View.VISIBLE
            btnUnifiedToolbarsToggle.visibility = View.VISIBLE

            if (splitBoardContainer.showSeparateToolbars) {
                llUnifiedBottomToolbar.visibility = View.GONE
                tvSplitToolbarsStatus.text = "Per-Zone"
                ivSplitToolbarsIcon.setColorFilter(Color.parseColor("#38BDF8"))
            } else {
                llUnifiedBottomToolbar.visibility = View.VISIBLE
                tvSplitToolbarsStatus.text = "1 Bar"
                ivSplitToolbarsIcon.setColorFilter(Color.parseColor("#A78BFA"))
            }

            // Re-apply scale and dock neatly to top-center (or saved align) now that toolbar is VISIBLE
            llSplitTopToolbar.post {
                applyToolbarScale(toolbarScale)
                updateSplitTopToolbarPosition(splitTopToolbarAlign, animate = false)
            }
        }

        if (activeScoreboardView != null) {
            val visibleCount = splitBoardContainer.getVisibleZoneCount().coerceAtLeast(2)
            activeScoreboardView!!.visibleZoneCount = visibleCount
            activeScoreboardView!!.updateScoresDisplay()
        }

        // Re-clamp floating browsers strictly within their assigned zone bounds after layout updates
        splitBoardContainer.post {
            val dm = resources.displayMetrics
            for (b in activeBrowsers) {
                if (mode == SplitMode.FULL_SCREEN) {
                    val curW = (if (b.width > 0) b.width else (280 * dm.density).toInt()).toFloat()
                    val curH = (if (b.height > 0) b.height else (360 * dm.density).toInt()).toFloat()
                    val bounds = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(b, curW, curH)
                    b.x = b.x.coerceIn(bounds.minX, bounds.maxX)
                    b.y = b.y.coerceIn(bounds.minY, bounds.maxY)
                } else {
                    val zIdx = b.getResolvedZoneIndex(0).coerceIn(0, (splitBoardContainer.getVisibleZoneCount() - 1).coerceAtLeast(0))
                    val zb = splitBoardContainer.getZoneBounds(zIdx)
                    val maxW = (zb.width() - 8f * dm.density).toInt().coerceAtLeast((140 * dm.density).toInt())
                    val maxH = (zb.height() - 12f * dm.density).toInt().coerceAtLeast((180 * dm.density).toInt())
                    var curW = if (b.width > 0) b.width else (240 * dm.density).toInt()
                    var curH = if (b.height > 0) b.height else (300 * dm.density).toInt()
                    if (curW > maxW || curH > maxH) {
                        curW = curW.coerceAtMost(maxW)
                        curH = curH.coerceAtMost(maxH)
                        b.setCustomDimensions(curW, curH)
                    }
                    val bounds = com.techno.whiteboard.ui.FloatingWindowBoundsHelper.computeSafeBounds(
                        b, curW.toFloat(), curH.toFloat(), restrictToZoneIndex = zIdx
                    )
                    b.x = b.x.coerceIn(bounds.minX, bounds.maxX)
                    b.y = b.y.coerceIn(bounds.minY, bounds.maxY)
                }
            }
        }

        syncUnifiedToolbarState(splitBoardContainer.getActiveCanvas())
    }

    private fun syncUnifiedToolbarState(canvas: WhiteboardCanvasView) {
        val activeColor = Color.parseColor("#38BDF8")
        val inactiveColor = Color.parseColor("#94A3B8")
        val activeBg = R.drawable.bg_bottom_tool_active
        val inactiveBg = R.drawable.bg_bottom_tool_btn

        val isPen = canvas.toolState.toolType == ToolType.PEN
        val isHighlighter = canvas.toolState.toolType == ToolType.HIGHLIGHTER || canvas.toolState.toolType == ToolType.LASER_PEN
        val isEraser = canvas.toolState.toolType == ToolType.ERASER_STROKE || canvas.toolState.toolType == ToolType.ERASER_AREA
        val isShape = canvas.toolState.toolType == ToolType.SHAPE
        val isHand = canvas.toolState.toolType == ToolType.PAN_ZOOM || canvas.toolState.toolType == ToolType.LASSO_SELECT

        btnUnifiedPen.setColorFilter(if (isPen) activeColor else inactiveColor)
        btnUnifiedPen.setBackgroundResource(if (isPen) activeBg else inactiveBg)

        btnUnifiedHighlighter.setColorFilter(if (isHighlighter) activeColor else inactiveColor)
        btnUnifiedHighlighter.setBackgroundResource(if (isHighlighter) activeBg else inactiveBg)

        btnUnifiedEraser.setColorFilter(if (isEraser) activeColor else inactiveColor)
        btnUnifiedEraser.setBackgroundResource(if (isEraser) activeBg else inactiveBg)

        btnUnifiedShapes.setColorFilter(if (isShape) activeColor else Color.parseColor("#CBD5E1"))
        btnUnifiedShapes.setBackgroundResource(if (isShape) activeBg else inactiveBg)

        btnUnifiedHand.setColorFilter(if (isHand) activeColor else inactiveColor)
        btnUnifiedHand.setBackgroundResource(if (isHand) activeBg else inactiveBg)
        if (canvas.toolState.toolType == ToolType.LASSO_SELECT) {
            btnUnifiedHand.setImageResource(R.drawable.ic_lasso)
            currentHandToolType = ToolType.LASSO_SELECT
        } else if (canvas.toolState.toolType == ToolType.PAN_ZOOM) {
            btnUnifiedHand.setImageResource(R.drawable.ic_hand)
            currentHandToolType = ToolType.PAN_ZOOM
        }

        val dotStroke = if (canvas.toolState.color == Color.WHITE) Color.parseColor("#94A3B8") else Color.WHITE
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(canvas.toolState.color)
            setStroke(2, dotStroke)
        }
        viewUnifiedColorDot.background = bg
        splitBoardContainer.syncToolStateToAllSplitZones(canvas)
        splitBoardContainer.updateAllZoneToolbarStates()
    }

    private var settingsDialog: android.app.Dialog? = null

    private fun getDarkBackgroundConfig(style: String): Pair<Int, PatternType> {
        return when (style) {
            "SMALL_GRID" -> Pair(Color.parseColor("#164E3D"), PatternType.SMALL_GRID)
            "SLATE" -> Pair(Color.parseColor("#0F172A"), PatternType.NONE)
            "DOTS" -> Pair(Color.parseColor("#0F172A"), PatternType.DOTTED)
            "RULED" -> Pair(Color.parseColor("#164E3D"), PatternType.LINED_RULED)
            else -> Pair(Color.parseColor("#164E3D"), PatternType.GRID)
        }
    }

    private fun getLightBackgroundConfig(style: String): Pair<Int, PatternType> {
        return when (style) {
            "SMALL_GRID" -> Pair(Color.WHITE, PatternType.SMALL_GRID)
            "GRID" -> Pair(Color.WHITE, PatternType.GRID)
            "DOTS" -> Pair(Color.WHITE, PatternType.DOTTED)
            "RULED" -> Pair(Color.WHITE, PatternType.LINED_NOTEBOOK_MARGIN)
            else -> Pair(Color.WHITE, PatternType.NONE)
        }
    }

    private fun showSettingsDialog() {
        settingsDialog?.dismiss()
        val dialog = android.app.Dialog(this)
        settingsDialog = dialog
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_settings)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)

        val dm = resources.displayMetrics
        val density = dm.density
        val (dialogW, dialogH) = com.techno.whiteboard.ui.UiScaleHelper.computeScaledDialogSizePx(
            this, 436, 396, maxWidthFraction = 0.94f, maxHeightFraction = 0.92f
        )
        dialog.window?.setLayout(dialogW, dialogH)
        dialog.window?.attributes = dialog.window?.attributes?.apply {
            gravity = Gravity.CENTER
            dimAmount = 0.35f
        }

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // State loaded from preferences
        var curTheme = prefs.getString(KEY_THEME_MODE, "dark") ?: "dark"
        var curDarkBgStyle = prefs.getString(KEY_DEFAULT_DARK_BG_STYLE, "GRID") ?: "GRID"
        var curLightBgStyle = prefs.getString(KEY_DEFAULT_LIGHT_BG_STYLE, "WHITE") ?: "WHITE"

        val penStyleStr = prefs.getString(KEY_DEFAULT_PEN_STYLE, PenStyle.NORMAL.name) ?: PenStyle.NORMAL.name
        var curPenStyle = try { PenStyle.valueOf(penStyleStr) } catch (_: Exception) { PenStyle.NORMAL }
        var curPenSize = prefs.getFloat(KEY_DEFAULT_PEN_SIZE, 8f)
        val defaultPenColor = if (curTheme == "light") Color.BLACK else Color.WHITE
        var curPenColor = prefs.getInt(KEY_DEFAULT_PEN_COLOR, defaultPenColor)
        if (curTheme == "light" && curPenColor == Color.WHITE) curPenColor = Color.BLACK

        val hlStyleStr = prefs.getString(KEY_DEFAULT_HL_STYLE, PenStyle.NORMAL.name) ?: PenStyle.NORMAL.name
        var curHlStyle = try { PenStyle.valueOf(hlStyleStr) } catch (_: Exception) { PenStyle.NORMAL }
        var curHlIsLaser = prefs.getBoolean(KEY_DEFAULT_HL_IS_LASER, false)
        var curHlSize = prefs.getFloat(KEY_DEFAULT_HL_SIZE, 28f)
        var curHlColor = prefs.getInt(KEY_DEFAULT_HL_COLOR, Color.parseColor("#FACC15"))

        val eraserModeStr = prefs.getString(KEY_DEFAULT_ERASER_MODE, EraserMode.PIXEL.name) ?: EraserMode.PIXEL.name
        var curEraserMode = try { EraserMode.valueOf(eraserModeStr) } catch (_: Exception) { EraserMode.PIXEL }
        var curEraserSize = prefs.getFloat(KEY_DEFAULT_ERASER_SIZE, 32f)

        var curDualTipStylus = prefs.getBoolean(KEY_SMARTBOARD_DUAL_TIP, true)
        var curPalmToErase = prefs.getBoolean(KEY_PALM_TO_ERASE, true)
        var curCircleToSelect = prefs.getBoolean(KEY_STYLUS_CIRCLE_TO_SELECT, true)
        var curScribbleToErase = prefs.getBoolean(KEY_STYLUS_SCRIBBLE_TO_ERASE, true)
        var curTwoFingerUndo = prefs.getBoolean(KEY_STYLUS_TWO_FINGER_UNDO, true)
        var curThreeFingerGestures = prefs.getBoolean(KEY_STYLUS_THREE_FINGER_GESTURES, true)
        var curSmoothInk = prefs.getBoolean(KEY_STYLUS_SMOOTH_INK, true)
        var curShapeRecognition = prefs.getBoolean(KEY_RECOG_SHAPE_SNAP, false)
        var curHandwritingToText = prefs.getBoolean(KEY_RECOG_HANDWRITING_TO_TEXT, false)
        var curAutoConvertText = prefs.getBoolean(KEY_RECOG_AUTO_CONVERT_TEXT, false)
        var curAutoCheckUpdates = prefs.getBoolean(AppUpdateManager.KEY_AUTO_CHECK_ENABLED, true)
        var curBetaUpdates = prefs.getBoolean(AppUpdateManager.KEY_BETA_UPDATES_ENABLED, false)

        var curToolbarSide = topToolbarSide
        var curToolbarScale = toolbarScale
        var curSplitTopScale = splitTopToolbarScale
        var curSplitTopAlign = splitTopToolbarAlign

        var curBrowserScale = prefs.getInt(KEY_BROWSER_DEFAULT_SCALE, 67)
        var curBrowserDoubleTap = prefs.getBoolean(KEY_BROWSER_DOUBLE_TAP_ZOOM, false)
        var curBrowserDesktopMode = prefs.getBoolean(KEY_BROWSER_DEFAULT_DESKTOP_MODE, false)

        var curClockAlertDuration = prefs.getInt(KEY_TIMER_ALERT_DURATION, 5)
        var curClockCountdownMs = prefs.getLong(KEY_TIMER_DEFAULT_COUNTDOWN, 180_000L)
        var curClockMode = prefs.getString(KEY_TIMER_DEFAULT_MODE, "STOPWATCH") ?: "STOPWATCH"
        var curShowTodayDate = prefs.getBoolean(KEY_SHOW_TODAY_DATE, true)
        var curClockScale = timerScale

        var curSplashEnabled = prefs.getBoolean(KEY_SPLASH_ENABLED, true)
        var curSplashDuration = prefs.getLong(KEY_SPLASH_DURATION, 1500L)

        var isBindingUi = false
        var activeTabIndex = 0

        fun persistAndApply(applyBg: Boolean = false, applyBrowsers: Boolean = false) {
            if (isBindingUi) return
            if (curTheme == "light" && curPenColor == Color.WHITE) curPenColor = Color.BLACK

            toolbarScale = curToolbarScale
            splitTopToolbarScale = curSplitTopScale
            splitTopToolbarAlign = curSplitTopAlign
            timerScale = curClockScale

            prefs.edit()
                .putString(KEY_THEME_MODE, curTheme)
                .putString(KEY_DEFAULT_DARK_BG_STYLE, curDarkBgStyle)
                .putString(KEY_DEFAULT_LIGHT_BG_STYLE, curLightBgStyle)
                .putString(KEY_DEFAULT_PEN_STYLE, curPenStyle.name)
                .putFloat(KEY_DEFAULT_PEN_SIZE, curPenSize)
                .putInt(KEY_DEFAULT_PEN_COLOR, curPenColor)
                .putString(KEY_DEFAULT_HL_STYLE, curHlStyle.name)
                .putBoolean(KEY_DEFAULT_HL_IS_LASER, curHlIsLaser)
                .putFloat(KEY_DEFAULT_HL_SIZE, curHlSize)
                .putInt(KEY_DEFAULT_HL_COLOR, curHlColor)
                .putString(KEY_DEFAULT_ERASER_MODE, curEraserMode.name)
                .putFloat(KEY_DEFAULT_ERASER_SIZE, curEraserSize)
                .putBoolean(KEY_SMARTBOARD_DUAL_TIP, curDualTipStylus)
                .putBoolean(KEY_PALM_TO_ERASE, curPalmToErase)
                .putBoolean(KEY_STYLUS_CIRCLE_TO_SELECT, curCircleToSelect)
                .putBoolean(KEY_STYLUS_SCRIBBLE_TO_ERASE, curScribbleToErase)
                .putBoolean(KEY_STYLUS_TWO_FINGER_UNDO, curTwoFingerUndo)
                .putBoolean(KEY_STYLUS_THREE_FINGER_GESTURES, curThreeFingerGestures)
                .putBoolean(KEY_STYLUS_SMOOTH_INK, curSmoothInk)
                .putBoolean(KEY_RECOG_SHAPE_SNAP, curShapeRecognition)
                .putBoolean(KEY_RECOG_HANDWRITING_TO_TEXT, curHandwritingToText)
                .putBoolean(KEY_RECOG_AUTO_CONVERT_TEXT, curAutoConvertText)
                .putBoolean(AppUpdateManager.KEY_AUTO_CHECK_ENABLED, curAutoCheckUpdates)
                .putBoolean(AppUpdateManager.KEY_BETA_UPDATES_ENABLED, curBetaUpdates)
                .putInt(KEY_BROWSER_DEFAULT_SCALE, curBrowserScale)
                .putBoolean(KEY_BROWSER_DOUBLE_TAP_ZOOM, curBrowserDoubleTap)
                .putBoolean(KEY_BROWSER_DEFAULT_DESKTOP_MODE, curBrowserDesktopMode)
                .putInt(KEY_TIMER_ALERT_DURATION, curClockAlertDuration)
                .putLong(KEY_TIMER_DEFAULT_COUNTDOWN, curClockCountdownMs)
                .putString(KEY_TIMER_DEFAULT_MODE, curClockMode)
                .putBoolean(KEY_SHOW_TODAY_DATE, curShowTodayDate)
                .putFloat(KEY_TIMER_SCALE, timerScale)
                .putFloat(KEY_TOOLBAR_SCALE, toolbarScale)
                .putFloat(KEY_SPLIT_TOP_TOOLBAR_SCALE, splitTopToolbarScale)
                .putString(KEY_SPLIT_TOP_TOOLBAR_ALIGN, splitTopToolbarAlign)
                .putString(KEY_TOP_TOOLBAR_SIDE, curToolbarSide)
                .putBoolean(KEY_SPLASH_ENABLED, curSplashEnabled)
                .putLong(KEY_SPLASH_DURATION, curSplashDuration)
                .apply()

            if (applyBg) {
                val (bgCol, pat) = if (curTheme == "dark") {
                    getDarkBackgroundConfig(curDarkBgStyle)
                } else {
                    getLightBackgroundConfig(curLightBgStyle)
                }
                splitBoardContainer.setGlobalBackgroundColor(bgCol)
                splitBoardContainer.setGlobalPattern(pat)
                saveThemePreferences(bgCol, pat)
            }

            if (applyBrowsers) {
                for (browser in activeBrowsers) {
                    browser.setDefaultScale(curBrowserScale)
                    browser.setDesktopMode(curBrowserDesktopMode, reload = true)
                }
            }

            activeTimerView?.applyPreferences()
            activeTimerView?.applyScale(timerScale * com.techno.whiteboard.ui.UiScaleHelper.computeResponsiveScale(this))
            updateTodayDateCorner()

            splitBoardContainer.setDualTipStylusEnabled(curDualTipStylus)
            splitBoardContainer.setPalmToEraseEnabled(curPalmToErase)
            splitBoardContainer.setStylusAndRecognitionSettings(
                circleToSelect = curCircleToSelect,
                scribbleToErase = curScribbleToErase,
                twoFingerUndo = curTwoFingerUndo,
                smoothInk = curSmoothInk,
                shapeRecognition = curShapeRecognition,
                handwritingToText = curHandwritingToText,
                autoConvertText = curAutoConvertText,
                threeFingerGestures = curThreeFingerGestures
            )

            for (i in 0 until splitBoardContainer.getVisibleZoneCount()) {
                val c = splitBoardContainer.getCanvasForZone(i)
                c.isDualTipStylusEnabled = curDualTipStylus
                c.isPalmToEraseEnabled = curPalmToErase
                c.toolState.penStyle = curPenStyle
                c.toolState.strokeWidth = curPenSize
                c.toolState.color = curPenColor
                c.toolState.highlighterStyle = curHlStyle
                c.toolState.highlighterWidth = curHlSize
                c.toolState.highlighterColor = curHlColor
                c.toolState.eraserMode = curEraserMode
                c.toolState.eraserRadius = curEraserSize
                if (curHlIsLaser) {
                    c.toolState.laserWidth = curHlSize
                    c.toolState.laserColor = curHlColor
                }
            }
            syncUnifiedToolbarState(splitBoardContainer.getActiveCanvas())
        }

        fun styleSegments(views: List<TextView>, selectedIdx: Int) {
            views.forEachIndexed { idx, tv ->
                val sel = (idx == selectedIdx)
                if (sel) {
                    tv.setBackgroundResource(R.drawable.bg_settings_seg_active)
                    tv.setTextColor(Color.WHITE)
                } else {
                    tv.background = null
                    tv.setTextColor(Color.parseColor("#94A3B8"))
                }
            }
        }

        val tvSectionBadge = dialog.findViewById<TextView>(R.id.tvSettingsSectionBadge)
        val btnClose = dialog.findViewById<ImageButton>(R.id.btnSettingsClose)
        val btnReset = dialog.findViewById<Button>(R.id.btnResetDefaults)
        val btnDone = dialog.findViewById<Button>(R.id.btnSaveSettings)
        val svContent = dialog.findViewById<android.widget.ScrollView>(R.id.svSettingsContent)

        data class TabRef(val name: String, val row: View, val icon: ImageView, val label: TextView, val panel: View)
        val tabs = listOf(
            TabRef("Appearance", dialog.findViewById(R.id.llCatAppearance), dialog.findViewById(R.id.ivCatAppearance), dialog.findViewById(R.id.tvCatAppearance), dialog.findViewById(R.id.panelAppearance)),
            TabRef("Tools", dialog.findViewById(R.id.llCatTools), dialog.findViewById(R.id.ivCatTools), dialog.findViewById(R.id.tvCatTools), dialog.findViewById(R.id.panelTools)),
            TabRef("Smart", dialog.findViewById(R.id.llCatStylus), dialog.findViewById(R.id.ivCatStylus), dialog.findViewById(R.id.tvCatStylus), dialog.findViewById(R.id.panelSmart)),
            TabRef("Workspace", dialog.findViewById(R.id.llCatWorkspace), dialog.findViewById(R.id.ivCatWorkspace), dialog.findViewById(R.id.tvCatWorkspace), dialog.findViewById(R.id.panelWorkspace)),
            TabRef("Admin", dialog.findViewById(R.id.llCatAndy), dialog.findViewById(R.id.ivCatAndy), dialog.findViewById(R.id.tvCatAndy), dialog.findViewById(R.id.panelAndy)),
            TabRef("Updates", dialog.findViewById(R.id.llCatUpdate), dialog.findViewById(R.id.ivCatUpdate), dialog.findViewById(R.id.tvCatUpdate), dialog.findViewById(R.id.panelUpdate)),
            TabRef("About", dialog.findViewById(R.id.llCatAbout), dialog.findViewById(R.id.ivCatAbout), dialog.findViewById(R.id.tvCatAbout), dialog.findViewById(R.id.panelAbout))
        )

        fun openExternalLink(url: String) {
            try {
                startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Exception) {
                Toast.makeText(this, "Could not open link", Toast.LENGTH_SHORT).show()
            }
        }
        val appVerName = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.1.3"
        } catch (_: Exception) { "1.1.3" }
        dialog.findViewById<TextView>(R.id.tvAboutAppVersion)?.text = "Version $appVerName (Build ${BuildConfig.VERSION_CODE})"
        dialog.findViewById<View>(R.id.btnAboutInstagram)?.setOnClickListener { openExternalLink("https://www.instagram.com/badri9th/") }
        dialog.findViewById<View>(R.id.btnAboutLinkedIn)?.setOnClickListener { openExternalLink("https://www.linkedin.com/in/badri-nath-choudhary-9b15a61b8/") }
        dialog.findViewById<View>(R.id.btnAboutEmail)?.setOnClickListener {
            try {
                startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO, Uri.parse("mailto:badri9th@gmail.com")))
            } catch (_: Exception) {
                Toast.makeText(this, "badri9th@gmail.com", Toast.LENGTH_SHORT).show()
            }
        }
        dialog.findViewById<View>(R.id.btnAboutGitHub)?.setOnClickListener { openExternalLink("https://github.com/badrinath8/TechnoBoard-with-3d-models") }
        dialog.findViewById<View>(R.id.btnAboutReleases)?.setOnClickListener { openExternalLink("https://github.com/badrinath8/TechnoBoard-with-3d-models/releases") }
        dialog.findViewById<View>(R.id.btnAboutBuyMeAChai)?.setOnClickListener { openExternalLink("https://buymeachai.ezee.li/badri9th") }

        fun selectTab(index: Int) {
            activeTabIndex = index
            tabs.forEachIndexed { i, t ->
                val sel = (i == index)
                t.row.setBackgroundResource(if (sel) R.drawable.bg_settings_tab_active else R.drawable.bg_sidebar_icon_btn)
                t.icon.setColorFilter(if (sel) Color.parseColor("#38BDF8") else Color.parseColor("#94A3B8"))
                t.label.setTextColor(if (sel) Color.WHITE else Color.parseColor("#CBD5E1"))
                t.label.typeface = if (sel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                t.panel.visibility = if (sel) View.VISIBLE else View.GONE
            }
            tvSectionBadge.text = tabs[index].name
            btnReset.visibility = if (index >= 5) View.INVISIBLE else View.VISIBLE
            svContent.scrollTo(0, 0)
        }
        tabs.forEachIndexed { i, t -> t.row.setOnClickListener { selectTab(i) } }

        // 1. Appearance
        val segThemeDark = dialog.findViewById<TextView>(R.id.segThemeDark)
        val segThemeLight = dialog.findViewById<TextView>(R.id.segThemeLight)
        val tvThemeTip = dialog.findViewById<TextView>(R.id.tvThemeTip)

        val darkBgItems = listOf(
            com.techno.whiteboard.ui.SettingsDropdownItem("GRID", "Green Math Grid", Color.parseColor("#164E3D"), R.drawable.ic_pat_grid),
            com.techno.whiteboard.ui.SettingsDropdownItem("SMALL_GRID", "Green Small Grid", Color.parseColor("#164E3D"), R.drawable.ic_pat_small_grid),
            com.techno.whiteboard.ui.SettingsDropdownItem("SLATE", "Dark Slate Blank", Color.parseColor("#1E293B"), R.drawable.ic_pat_none),
            com.techno.whiteboard.ui.SettingsDropdownItem("DOTS", "Dark Slate Dots", Color.parseColor("#1E293B"), R.drawable.ic_pat_dots),
            com.techno.whiteboard.ui.SettingsDropdownItem("RULED", "Dark Ruled Lines", Color.parseColor("#1E293B"), R.drawable.ic_pat_ruled)
        )
        val lightBgItems = listOf(
            com.techno.whiteboard.ui.SettingsDropdownItem("WHITE", "Clean White Blank", Color.WHITE, R.drawable.ic_pat_none),
            com.techno.whiteboard.ui.SettingsDropdownItem("GRID", "Light Math Grid", Color.WHITE, R.drawable.ic_pat_grid),
            com.techno.whiteboard.ui.SettingsDropdownItem("SMALL_GRID", "Light Small Grid", Color.WHITE, R.drawable.ic_pat_small_grid),
            com.techno.whiteboard.ui.SettingsDropdownItem("DOTS", "Light Dot Grid", Color.WHITE, R.drawable.ic_pat_dots),
            com.techno.whiteboard.ui.SettingsDropdownItem("RULED", "Ruled Notebook", Color.parseColor("#FAF7EE"), R.drawable.ic_pat_ruled)
        )

        val btnDarkBgDropdown = dialog.findViewById<View>(R.id.btnDarkBgDropdown)
        val flDarkBgSwatch = dialog.findViewById<View>(R.id.flDarkBgSwatch)
        val ivDarkBgPattern = dialog.findViewById<ImageView>(R.id.ivDarkBgPattern)
        val tvDarkBgSelected = dialog.findViewById<TextView>(R.id.tvDarkBgSelected)
        val btnLightBgDropdown = dialog.findViewById<View>(R.id.btnLightBgDropdown)
        val flLightBgSwatch = dialog.findViewById<View>(R.id.flLightBgSwatch)
        val ivLightBgPattern = dialog.findViewById<ImageView>(R.id.ivLightBgPattern)
        val tvLightBgSelected = dialog.findViewById<TextView>(R.id.tvLightBgSelected)

        fun renderBgTrigger(item: com.techno.whiteboard.ui.SettingsDropdownItem, swatch: View, patIv: ImageView, labelTv: TextView, isLight: Boolean) {
            swatch.background = GradientDrawable().apply {
                setColor(item.swatchColor ?: Color.DKGRAY)
                cornerRadius = 6f * density
                setStroke(density.toInt().coerceAtLeast(1), Color.parseColor("#64748B"))
            }
            item.patternIconRes?.let { patIv.setImageResource(it) }
            patIv.setColorFilter(if (isLight) Color.parseColor("#475569") else Color.parseColor("#CBD5E1"))
            labelTv.text = item.label
        }

        // 2. Tools
        val segPenNormal = dialog.findViewById<TextView>(R.id.segPenNormal)
        val segPenDotted = dialog.findViewById<TextView>(R.id.segPenDotted)
        val segPenWavy = dialog.findViewById<TextView>(R.id.segPenWavy)
        val tvPenSizeValue = dialog.findViewById<TextView>(R.id.tvPenSizeValue)
        val btnPenSizeDown = dialog.findViewById<ImageButton>(R.id.btnPenSizeDown)
        val btnPenSizeUp = dialog.findViewById<ImageButton>(R.id.btnPenSizeUp)
        val swDualTipStylus = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swDualTipStylus)
        val penSizes = listOf(2f, 4f, 6f, 8f, 12f, 16f, 20f)
        val penColors = listOf(Color.WHITE, Color.BLACK, Color.parseColor("#0284C7"), Color.parseColor("#EF4444"), Color.parseColor("#22C55E"))

        val segHlNormal = dialog.findViewById<TextView>(R.id.segHlNormal)
        val segHlDotted = dialog.findViewById<TextView>(R.id.segHlDotted)
        val segHlWavy = dialog.findViewById<TextView>(R.id.segHlWavy)
        val tvHlSizeValue = dialog.findViewById<TextView>(R.id.tvHlSizeValue)
        val btnHlSizeDown = dialog.findViewById<ImageButton>(R.id.btnHlSizeDown)
        val btnHlSizeUp = dialog.findViewById<ImageButton>(R.id.btnHlSizeUp)
        val hlSizes = listOf(12f, 18f, 24f, 32f, 40f, 50f)
        val hlColors = listOf(Color.parseColor("#FACC15"), Color.parseColor("#4ADE80"), Color.parseColor("#38BDF8"), Color.parseColor("#F472B6"), Color.parseColor("#C084FC"))

        val segEraserPixel = dialog.findViewById<TextView>(R.id.segEraserPixel)
        val segEraserElement = dialog.findViewById<TextView>(R.id.segEraserElement)
        val segEraserSelection = dialog.findViewById<TextView>(R.id.segEraserSelection)
        val tvEraserSizeValue = dialog.findViewById<TextView>(R.id.tvEraserSizeValue)
        val btnEraserSizeDown = dialog.findViewById<ImageButton>(R.id.btnEraserSizeDown)
        val btnEraserSizeUp = dialog.findViewById<ImageButton>(R.id.btnEraserSizeUp)
        val swPalmToErase = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swPalmToErase)
        val eraserSizes = listOf(16f, 24f, 32f, 44f, 56f, 72f)

        val wheelSizePx = (16 * density).toInt().coerceAtLeast(1)
        val wheelBmp = Bitmap.createBitmap(wheelSizePx, wheelSizePx, Bitmap.Config.ARGB_8888)
        Canvas(wheelBmp).apply {
            val c = wheelSizePx / 2f
            val r = c - density
            drawCircle(c, c, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = SweepGradient(c, c, intArrayOf(Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED), null)
            })
            drawCircle(c, c, r * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B1220") })
        }

        val penRings = listOf(R.id.ringPen1, R.id.ringPen2, R.id.ringPen3, R.id.ringPen4, R.id.ringPen5).map { dialog.findViewById<View>(it) }
        val penInners = listOf(R.id.innerPen1, R.id.innerPen2, R.id.innerPen3, R.id.innerPen4, R.id.innerPen5).map { dialog.findViewById<View>(it) }
        val penSwatches = listOf(R.id.swatchPen1, R.id.swatchPen2, R.id.swatchPen3, R.id.swatchPen4, R.id.swatchPen5).map { dialog.findViewById<View>(it) }
        val ringPenCustom = dialog.findViewById<View>(R.id.ringPenCustom)
        val btnPenColorWheel = dialog.findViewById<View>(R.id.btnPenColorWheel)
        dialog.findViewById<ImageView>(R.id.ivPenColorWheel)?.setImageBitmap(wheelBmp)
        penInners.forEachIndexed { idx, v ->
            val c = penColors[idx]
            v.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(c)
                if (c == Color.WHITE || c == Color.BLACK) setStroke(density.toInt().coerceAtLeast(1), Color.parseColor("#64748B"))
            }
        }

        val hlRings = listOf(R.id.ringHl1, R.id.ringHl2, R.id.ringHl3, R.id.ringHl4, R.id.ringHl5).map { dialog.findViewById<View>(it) }
        val hlInners = listOf(R.id.innerHl1, R.id.innerHl2, R.id.innerHl3, R.id.innerHl4, R.id.innerHl5).map { dialog.findViewById<View>(it) }
        val hlSwatches = listOf(R.id.swatchHl1, R.id.swatchHl2, R.id.swatchHl3, R.id.swatchHl4, R.id.swatchHl5).map { dialog.findViewById<View>(it) }
        val ringHlCustom = dialog.findViewById<View>(R.id.ringHlCustom)
        val btnHlColorWheel = dialog.findViewById<View>(R.id.btnHlColorWheel)
        dialog.findViewById<ImageView>(R.id.ivHlColorWheel)?.setImageBitmap(wheelBmp)
        hlInners.forEachIndexed { idx, v ->
            v.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(hlColors[idx]) }
        }

        fun updateColorRings(colors: List<Int>, rings: List<View>, customRing: View, selected: Int) {
            var matched = false
            rings.forEachIndexed { i, ring ->
                val sel = (colors[i] == selected)
                if (sel) matched = true
                ring.background = if (sel) GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setStroke((2 * density).toInt().coerceAtLeast(2), Color.parseColor("#38BDF8"))
                } else null
            }
            customRing.background = if (!matched) GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setStroke((2 * density).toInt().coerceAtLeast(2), Color.parseColor("#38BDF8"))
            } else null
        }

        // 3. Smart
        val swCircleToSelect = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swCircleToSelect)
        val swScribbleToErase = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swScribbleToErase)
        val swTwoFingerUndo = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swTwoFingerUndo)
        val swThreeFingerGestures = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swThreeFingerGestures)
        val swSmoothInk = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swSmoothInk)
        val swShapeRecognition = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swShapeRecognition)
        val rowRecognizedShapes = dialog.findViewById<View>(R.id.rowRecognizedShapes)
        val tvRecognizedShapesStatus = dialog.findViewById<TextView>(R.id.tvRecognizedShapesStatus)
        val swHandwritingToText = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swHandwritingToText)
        val llAutoConvertRow = dialog.findViewById<View>(R.id.llAutoConvertRow)
        val swAutoConvertText = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swAutoConvertText)
        val tvInkModelStatus = dialog.findViewById<TextView>(R.id.tvInkModelStatus)
        val pbInkModelDownload = dialog.findViewById<android.widget.ProgressBar>(R.id.pbInkModelDownload)

        // 4. Workspace
        val tvBrowserScaleValue = dialog.findViewById<TextView>(R.id.tvBrowserScaleValue)
        val btnBrowserScaleDown = dialog.findViewById<ImageButton>(R.id.btnBrowserScaleDown)
        val btnBrowserScaleUp = dialog.findViewById<ImageButton>(R.id.btnBrowserScaleUp)
        val segBrowserNormal = dialog.findViewById<TextView>(R.id.segBrowserNormal)
        val segBrowserDesktop = dialog.findViewById<TextView>(R.id.segBrowserDesktop)
        val swBrowserDoubleTap = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swBrowserDoubleTap)
        val segClockStopwatch = dialog.findViewById<TextView>(R.id.segClockStopwatch)
        val segClockCountdown = dialog.findViewById<TextView>(R.id.segClockCountdown)
        val tvClockAlertValue = dialog.findViewById<TextView>(R.id.tvClockAlertValue)
        val btnClockAlertDown = dialog.findViewById<ImageButton>(R.id.btnClockAlertDown)
        val btnClockAlertUp = dialog.findViewById<ImageButton>(R.id.btnClockAlertUp)
        val tvCountdownValue = dialog.findViewById<TextView>(R.id.tvCountdownValue)
        val btnCountdownDown = dialog.findViewById<ImageButton>(R.id.btnCountdownDown)
        val btnCountdownUp = dialog.findViewById<ImageButton>(R.id.btnCountdownUp)
        val tvClockScaleValue = dialog.findViewById<TextView>(R.id.tvClockScaleValue)
        val btnClockScaleDown = dialog.findViewById<ImageButton>(R.id.btnClockScaleDown)
        val btnClockScaleUp = dialog.findViewById<ImageButton>(R.id.btnClockScaleUp)
        val swShowTodayDate = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swShowTodayDate)
        val tvToolbarScaleValue = dialog.findViewById<TextView>(R.id.tvToolbarScaleValue)
        val btnToolbarScaleDown = dialog.findViewById<ImageButton>(R.id.btnToolbarScaleDown)
        val btnToolbarScaleUp = dialog.findViewById<ImageButton>(R.id.btnToolbarScaleUp)
        val segToolbarLeft = dialog.findViewById<TextView>(R.id.segToolbarLeft)
        val segToolbarRight = dialog.findViewById<TextView>(R.id.segToolbarRight)
        val tvSplitTopScaleValue = dialog.findViewById<TextView>(R.id.tvSplitTopScaleValue)
        val btnSplitTopScaleDown = dialog.findViewById<ImageButton>(R.id.btnSplitTopScaleDown)
        val btnSplitTopScaleUp = dialog.findViewById<ImageButton>(R.id.btnSplitTopScaleUp)
        val segSplitTopLeft = dialog.findViewById<TextView>(R.id.segSplitTopLeft)
        val segSplitTopCenter = dialog.findViewById<TextView>(R.id.segSplitTopCenter)
        val segSplitTopRight = dialog.findViewById<TextView>(R.id.segSplitTopRight)

        // 5. Admin & 6. Updates
        val layoutAndyLocked = dialog.findViewById<View>(R.id.layoutAndyLocked)
        val etAndyPassword = dialog.findViewById<EditText>(R.id.etAndyPassword)
        val tvAndyLockError = dialog.findViewById<TextView>(R.id.tvAndyLockError)
        val btnAndyUnlock = dialog.findViewById<Button>(R.id.btnAndyUnlock)
        val layoutAndyUnlocked = dialog.findViewById<View>(R.id.layoutAndyUnlocked)
        val btnAndyLockNow = dialog.findViewById<View>(R.id.btnAndyLockNow)
        val swAndySplashEnabled = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swAndySplashEnabled)
        val llAndySplashDuration = dialog.findViewById<View>(R.id.llAndySplashDuration)
        val btnSplashDurationDown = dialog.findViewById<TextView>(R.id.btnSplashDurationDown)
        val tvSplashDurationValue = dialog.findViewById<TextView>(R.id.tvSplashDurationValue)
        val btnSplashDurationUp = dialog.findViewById<TextView>(R.id.btnSplashDurationUp)
        val btnAndyToggleChangePass = dialog.findViewById<View>(R.id.btnAndyToggleChangePass)
        val layoutAndyChangePassForm = dialog.findViewById<View>(R.id.layoutAndyChangePassForm)
        val etAndyCurrentPass = dialog.findViewById<EditText>(R.id.etAndyCurrentPass)
        val etAndyNewPass = dialog.findViewById<EditText>(R.id.etAndyNewPass)
        val etAndyConfirmPass = dialog.findViewById<EditText>(R.id.etAndyConfirmPass)
        val tvAndyChangePassFeedback = dialog.findViewById<TextView>(R.id.tvAndyChangePassFeedback)
        val btnAndySaveNewPass = dialog.findViewById<View>(R.id.btnAndySaveNewPass)
        val tvCurrentAppVersion = dialog.findViewById<TextView>(R.id.tvCurrentAppVersion)
        val tvSettingsUpdateStatus = dialog.findViewById<TextView>(R.id.tvSettingsUpdateStatus)
        val btnCheckForUpdate = dialog.findViewById<Button>(R.id.btnCheckForUpdate)
        val swAutoCheckUpdates = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swAutoCheckUpdates)
        val swBetaUpdates = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swBetaUpdates)

        fun refreshRecognizedShapesStatus() {
            val count = com.techno.whiteboard.shapes.ShapePackManager.getDownloadedShapeCount(this)
            tvRecognizedShapesStatus.text = when {
                count >= 100 -> "$count shapes ready • Tap to preview all"
                count > 0 -> "$count/100 shapes • Tap to update"
                else -> "Not downloaded • Tap to download pack"
            }
        }

        val inkStatusListener: (com.techno.whiteboard.canvas.HandwritingRecognitionManager.ModelStatus, String) -> Unit = { status, msg ->
            runOnUiThread {
                tvInkModelStatus.text = msg
                when (status) {
                    com.techno.whiteboard.canvas.HandwritingRecognitionManager.ModelStatus.READY -> {
                        tvInkModelStatus.setTextColor(Color.parseColor("#34D399"))
                        pbInkModelDownload.visibility = View.GONE
                    }
                    com.techno.whiteboard.canvas.HandwritingRecognitionManager.ModelStatus.DOWNLOADING -> {
                        tvInkModelStatus.setTextColor(Color.parseColor("#38BDF8"))
                        pbInkModelDownload.visibility = View.VISIBLE
                        pbInkModelDownload.isIndeterminate = true
                    }
                    else -> {
                        tvInkModelStatus.setTextColor(Color.parseColor("#94A3B8"))
                        pbInkModelDownload.visibility = View.GONE
                    }
                }
            }
        }
        com.techno.whiteboard.canvas.HandwritingRecognitionManager.addStatusListener(inkStatusListener)

        fun updateAutoConvertRow() {
            llAutoConvertRow.alpha = if (curHandwritingToText) 1f else 0.45f
            swAutoConvertText.isEnabled = curHandwritingToText
        }

        fun updateAllControlsFromState() {
            isBindingUi = true
            styleSegments(listOf(segThemeDark, segThemeLight), if (curTheme == "light") 1 else 0)
            tvThemeTip.text = if (curTheme == "dark") "Dark mode defaults to white ink" else "Light mode defaults to black ink"
            renderBgTrigger(darkBgItems.firstOrNull { it.key == curDarkBgStyle } ?: darkBgItems.first(), flDarkBgSwatch, ivDarkBgPattern, tvDarkBgSelected, false)
            renderBgTrigger(lightBgItems.firstOrNull { it.key == curLightBgStyle } ?: lightBgItems.first(), flLightBgSwatch, ivLightBgPattern, tvLightBgSelected, true)

            styleSegments(listOf(segPenNormal, segPenDotted, segPenWavy), when (curPenStyle) { PenStyle.DOTTED -> 1; PenStyle.WAVY -> 2; else -> 0 })
            tvPenSizeValue.text = "${curPenSize.toInt()} px"
            updateColorRings(penColors, penRings, ringPenCustom, curPenColor)
            swDualTipStylus.isChecked = curDualTipStylus

            styleSegments(listOf(segHlNormal, segHlDotted, segHlWavy), when (curHlStyle) { PenStyle.DOTTED -> 1; PenStyle.WAVY -> 2; else -> 0 })
            tvHlSizeValue.text = "${curHlSize.toInt()} px"
            updateColorRings(hlColors, hlRings, ringHlCustom, curHlColor)

            styleSegments(listOf(segEraserPixel, segEraserElement, segEraserSelection), when (curEraserMode) { EraserMode.ELEMENT -> 1; EraserMode.SELECTION -> 2; else -> 0 })
            tvEraserSizeValue.text = "${curEraserSize.toInt()} px"
            swPalmToErase.isChecked = curPalmToErase

            swCircleToSelect.isChecked = curCircleToSelect
            swScribbleToErase.isChecked = curScribbleToErase
            swTwoFingerUndo.isChecked = curTwoFingerUndo
            swThreeFingerGestures.isChecked = curThreeFingerGestures
            swSmoothInk.isChecked = curSmoothInk
            swShapeRecognition.isChecked = curShapeRecognition
            swHandwritingToText.isChecked = curHandwritingToText
            swAutoConvertText.isChecked = curAutoConvertText
            updateAutoConvertRow()
            refreshRecognizedShapesStatus()

            tvBrowserScaleValue.text = "$curBrowserScale%"
            styleSegments(listOf(segBrowserNormal, segBrowserDesktop), if (curBrowserDesktopMode) 1 else 0)
            swBrowserDoubleTap.isChecked = curBrowserDoubleTap
            styleSegments(listOf(segClockStopwatch, segClockCountdown), if (curClockMode == "COUNTDOWN") 1 else 0)
            tvClockAlertValue.text = "${curClockAlertDuration}s"
            tvCountdownValue.text = "${(curClockCountdownMs / 60_000L).coerceAtLeast(1)}m"
            tvClockScaleValue.text = "${(curClockScale * 100).toInt()}%"
            swShowTodayDate.isChecked = curShowTodayDate
            tvToolbarScaleValue.text = "${(curToolbarScale * 100).toInt()}%"
            styleSegments(listOf(segToolbarLeft, segToolbarRight), if (curToolbarSide == "right") 1 else 0)
            tvSplitTopScaleValue.text = "${(curSplitTopScale * 100).toInt()}%"
            styleSegments(listOf(segSplitTopLeft, segSplitTopCenter, segSplitTopRight), when (curSplitTopAlign) { "left" -> 0; "right" -> 2; else -> 1 })

            layoutAndyLocked.visibility = if (isAndyAdminUnlocked) View.GONE else View.VISIBLE
            layoutAndyUnlocked.visibility = if (isAndyAdminUnlocked) View.VISIBLE else View.GONE
            swAndySplashEnabled.isChecked = curSplashEnabled
            llAndySplashDuration.visibility = if (curSplashEnabled) View.VISIBLE else View.GONE
            tvSplashDurationValue.text = String.format("%.1fs", curSplashDuration / 1000f)

            tvCurrentAppVersion.text = "Installed Version: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
            swAutoCheckUpdates.isChecked = curAutoCheckUpdates
            swBetaUpdates?.isChecked = curBetaUpdates
            isBindingUi = false
        }

        // Appearance listeners
        segThemeDark.setOnClickListener { curTheme = "dark"; if (curPenColor == Color.BLACK) curPenColor = Color.WHITE; updateAllControlsFromState(); persistAndApply(applyBg = true) }
        segThemeLight.setOnClickListener { curTheme = "light"; if (curPenColor == Color.WHITE) curPenColor = Color.BLACK; updateAllControlsFromState(); persistAndApply(applyBg = true) }
        btnDarkBgDropdown.setOnClickListener {
            com.techno.whiteboard.ui.SettingsDropdownHelper.show(this, btnDarkBgDropdown, darkBgItems, curDarkBgStyle) { item ->
                curDarkBgStyle = item.key
                renderBgTrigger(item, flDarkBgSwatch, ivDarkBgPattern, tvDarkBgSelected, false)
                persistAndApply(applyBg = (curTheme == "dark"))
            }
        }
        btnLightBgDropdown.setOnClickListener {
            com.techno.whiteboard.ui.SettingsDropdownHelper.show(this, btnLightBgDropdown, lightBgItems, curLightBgStyle) { item ->
                curLightBgStyle = item.key
                renderBgTrigger(item, flLightBgSwatch, ivLightBgPattern, tvLightBgSelected, true)
                persistAndApply(applyBg = (curTheme == "light"))
            }
        }

        // Tools listeners
        segPenNormal.setOnClickListener { curPenStyle = PenStyle.NORMAL; styleSegments(listOf(segPenNormal, segPenDotted, segPenWavy), 0); persistAndApply() }
        segPenDotted.setOnClickListener { curPenStyle = PenStyle.DOTTED; styleSegments(listOf(segPenNormal, segPenDotted, segPenWavy), 1); persistAndApply() }
        segPenWavy.setOnClickListener { curPenStyle = PenStyle.WAVY; styleSegments(listOf(segPenNormal, segPenDotted, segPenWavy), 2); persistAndApply() }
        btnPenSizeDown.setOnClickListener { val i = penSizes.indexOfFirst { it >= curPenSize }.let { if (it >= 0) it else 3 }; if (i > 0) { curPenSize = penSizes[i - 1]; tvPenSizeValue.text = "${curPenSize.toInt()} px"; persistAndApply() } }
        btnPenSizeUp.setOnClickListener { val i = penSizes.indexOfFirst { it >= curPenSize }.let { if (it >= 0) it else 3 }; if (i < penSizes.lastIndex) { curPenSize = penSizes[i + 1]; tvPenSizeValue.text = "${curPenSize.toInt()} px"; persistAndApply() } }
        penSwatches.forEachIndexed { i, v -> v.setOnClickListener { curPenColor = penColors[i]; updateColorRings(penColors, penRings, ringPenCustom, curPenColor); persistAndApply() } }
        btnPenColorWheel.setOnClickListener { showCustomColorWheelDialog(curPenColor, "Pen Color", null) { c -> curPenColor = c; updateColorRings(penColors, penRings, ringPenCustom, curPenColor); persistAndApply() } }
        swDualTipStylus.setOnCheckedChangeListener { _, checked -> curDualTipStylus = checked; persistAndApply() }

        segHlNormal.setOnClickListener { curHlStyle = PenStyle.NORMAL; styleSegments(listOf(segHlNormal, segHlDotted, segHlWavy), 0); persistAndApply() }
        segHlDotted.setOnClickListener { curHlStyle = PenStyle.DOTTED; styleSegments(listOf(segHlNormal, segHlDotted, segHlWavy), 1); persistAndApply() }
        segHlWavy.setOnClickListener { curHlStyle = PenStyle.WAVY; styleSegments(listOf(segHlNormal, segHlDotted, segHlWavy), 2); persistAndApply() }
        btnHlSizeDown.setOnClickListener { val i = hlSizes.indexOfFirst { it >= curHlSize }.let { if (it >= 0) it else 2 }; if (i > 0) { curHlSize = hlSizes[i - 1]; tvHlSizeValue.text = "${curHlSize.toInt()} px"; persistAndApply() } }
        btnHlSizeUp.setOnClickListener { val i = hlSizes.indexOfFirst { it >= curHlSize }.let { if (it >= 0) it else 2 }; if (i < hlSizes.lastIndex) { curHlSize = hlSizes[i + 1]; tvHlSizeValue.text = "${curHlSize.toInt()} px"; persistAndApply() } }
        hlSwatches.forEachIndexed { i, v -> v.setOnClickListener { curHlColor = hlColors[i]; updateColorRings(hlColors, hlRings, ringHlCustom, curHlColor); persistAndApply() } }
        btnHlColorWheel.setOnClickListener { showCustomColorWheelDialog(curHlColor, "Highlighter Color", null) { c -> curHlColor = c; updateColorRings(hlColors, hlRings, ringHlCustom, curHlColor); persistAndApply() } }

        segEraserPixel.setOnClickListener { curEraserMode = EraserMode.PIXEL; styleSegments(listOf(segEraserPixel, segEraserElement, segEraserSelection), 0); persistAndApply() }
        segEraserElement.setOnClickListener { curEraserMode = EraserMode.ELEMENT; styleSegments(listOf(segEraserPixel, segEraserElement, segEraserSelection), 1); persistAndApply() }
        segEraserSelection.setOnClickListener { curEraserMode = EraserMode.SELECTION; styleSegments(listOf(segEraserPixel, segEraserElement, segEraserSelection), 2); persistAndApply() }
        btnEraserSizeDown.setOnClickListener { val i = eraserSizes.indexOfFirst { it >= curEraserSize }.let { if (it >= 0) it else 2 }; if (i > 0) { curEraserSize = eraserSizes[i - 1]; tvEraserSizeValue.text = "${curEraserSize.toInt()} px"; persistAndApply() } }
        btnEraserSizeUp.setOnClickListener { val i = eraserSizes.indexOfFirst { it >= curEraserSize }.let { if (it >= 0) it else 2 }; if (i < eraserSizes.lastIndex) { curEraserSize = eraserSizes[i + 1]; tvEraserSizeValue.text = "${curEraserSize.toInt()} px"; persistAndApply() } }
        swPalmToErase.setOnCheckedChangeListener { _, checked -> curPalmToErase = checked; persistAndApply() }

        // Smart listeners
        swCircleToSelect.setOnCheckedChangeListener { _, checked -> curCircleToSelect = checked; persistAndApply() }
        swScribbleToErase.setOnCheckedChangeListener { _, checked -> curScribbleToErase = checked; persistAndApply() }
        swTwoFingerUndo.setOnCheckedChangeListener { _, checked -> curTwoFingerUndo = checked; persistAndApply() }
        swThreeFingerGestures.setOnCheckedChangeListener { _, checked -> curThreeFingerGestures = checked; persistAndApply() }
        swSmoothInk.setOnCheckedChangeListener { _, checked -> curSmoothInk = checked; persistAndApply() }
        swShapeRecognition.setOnCheckedChangeListener { _, checked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            if (!checked) { curShapeRecognition = false; persistAndApply(); return@setOnCheckedChangeListener }
            if (com.techno.whiteboard.shapes.ShapePackManager.isPackDownloaded(this)) {
                curShapeRecognition = true; persistAndApply()
            } else {
                showShapePackDownloadDialog(
                    onSuccess = { curShapeRecognition = true; swShapeRecognition.isChecked = true; refreshRecognizedShapesStatus(); persistAndApply() },
                    onCancelOrFail = { curShapeRecognition = false; swShapeRecognition.isChecked = false }
                )
            }
        }
        rowRecognizedShapes.setOnClickListener {
            showRecognizedShapesDialog(onPackDownloaded = { curShapeRecognition = true; swShapeRecognition.isChecked = true; refreshRecognizedShapesStatus(); persistAndApply() })
        }
        swHandwritingToText.setOnCheckedChangeListener { _, checked ->
            curHandwritingToText = checked; updateAutoConvertRow()
            if (checked && !isBindingUi) com.techno.whiteboard.canvas.HandwritingRecognitionManager.ensureModelDownloaded(autoDownload = true)
            persistAndApply()
        }
        swAutoConvertText.setOnCheckedChangeListener { _, checked -> curAutoConvertText = checked; persistAndApply() }

        // Workspace listeners
        btnBrowserScaleDown.setOnClickListener { curBrowserScale = (curBrowserScale - 5).coerceIn(25, 200); tvBrowserScaleValue.text = "$curBrowserScale%"; persistAndApply(applyBrowsers = true) }
        btnBrowserScaleUp.setOnClickListener { curBrowserScale = (curBrowserScale + 5).coerceIn(25, 200); tvBrowserScaleValue.text = "$curBrowserScale%"; persistAndApply(applyBrowsers = true) }
        tvBrowserScaleValue.setOnClickListener {
            showStyledNumberInputDialog("Browser Content Scale", "Enter scale percentage (25%–200%)", curBrowserScale.toString(), "67", "Apply", 25, 200) { parsed ->
                curBrowserScale = parsed
                tvBrowserScaleValue.text = "$curBrowserScale%"
                persistAndApply(applyBrowsers = true)
            }
        }
        segBrowserNormal.setOnClickListener { curBrowserDesktopMode = false; styleSegments(listOf(segBrowserNormal, segBrowserDesktop), 0); persistAndApply(applyBrowsers = true) }
        segBrowserDesktop.setOnClickListener { curBrowserDesktopMode = true; styleSegments(listOf(segBrowserNormal, segBrowserDesktop), 1); persistAndApply(applyBrowsers = true) }
        swBrowserDoubleTap.setOnCheckedChangeListener { _, checked -> curBrowserDoubleTap = checked; persistAndApply() }

        segClockStopwatch.setOnClickListener { curClockMode = "STOPWATCH"; styleSegments(listOf(segClockStopwatch, segClockCountdown), 0); persistAndApply() }
        segClockCountdown.setOnClickListener { curClockMode = "COUNTDOWN"; styleSegments(listOf(segClockStopwatch, segClockCountdown), 1); persistAndApply() }
        btnClockAlertDown.setOnClickListener { curClockAlertDuration = (curClockAlertDuration - 1).coerceIn(1, 30); tvClockAlertValue.text = "${curClockAlertDuration}s"; persistAndApply() }
        btnClockAlertUp.setOnClickListener { curClockAlertDuration = (curClockAlertDuration + 1).coerceIn(1, 30); tvClockAlertValue.text = "${curClockAlertDuration}s"; persistAndApply() }
        btnCountdownDown.setOnClickListener { curClockCountdownMs = (curClockCountdownMs - 60_000L).coerceIn(60_000L, 3_600_000L); tvCountdownValue.text = "${curClockCountdownMs / 60_000L}m"; persistAndApply() }
        btnCountdownUp.setOnClickListener { curClockCountdownMs = (curClockCountdownMs + 60_000L).coerceIn(60_000L, 3_600_000L); tvCountdownValue.text = "${curClockCountdownMs / 60_000L}m"; persistAndApply() }
        btnClockScaleDown.setOnClickListener { curClockScale = (curClockScale - 0.1f).coerceIn(0.5f, 2.0f); tvClockScaleValue.text = "${(curClockScale * 100).toInt()}%"; persistAndApply() }
        btnClockScaleUp.setOnClickListener { curClockScale = (curClockScale + 0.1f).coerceIn(0.5f, 2.0f); tvClockScaleValue.text = "${(curClockScale * 100).toInt()}%"; persistAndApply() }
        swShowTodayDate.setOnCheckedChangeListener { _, checked -> curShowTodayDate = checked; persistAndApply() }

        btnToolbarScaleDown.setOnClickListener { curToolbarScale = (curToolbarScale - 0.05f).coerceIn(0.40f, 1.45f); tvToolbarScaleValue.text = "${(curToolbarScale * 100).toInt()}%"; applyToolbarScale(curToolbarScale); persistAndApply() }
        btnToolbarScaleUp.setOnClickListener { curToolbarScale = (curToolbarScale + 0.05f).coerceIn(0.40f, 1.45f); tvToolbarScaleValue.text = "${(curToolbarScale * 100).toInt()}%"; applyToolbarScale(curToolbarScale); persistAndApply() }
        segToolbarLeft.setOnClickListener { curToolbarSide = "left"; styleSegments(listOf(segToolbarLeft, segToolbarRight), 0); updateTopToolbarPosition("left", animate = true); persistAndApply() }
        segToolbarRight.setOnClickListener { curToolbarSide = "right"; styleSegments(listOf(segToolbarLeft, segToolbarRight), 1); updateTopToolbarPosition("right", animate = true); persistAndApply() }
        btnSplitTopScaleDown.setOnClickListener { curSplitTopScale = (curSplitTopScale - 0.05f).coerceIn(0.50f, 1.45f); tvSplitTopScaleValue.text = "${(curSplitTopScale * 100).toInt()}%"; splitTopToolbarScale = curSplitTopScale; updateSplitTopToolbarPosition(curSplitTopAlign, animate = false); persistAndApply() }
        btnSplitTopScaleUp.setOnClickListener { curSplitTopScale = (curSplitTopScale + 0.05f).coerceIn(0.50f, 1.45f); tvSplitTopScaleValue.text = "${(curSplitTopScale * 100).toInt()}%"; splitTopToolbarScale = curSplitTopScale; updateSplitTopToolbarPosition(curSplitTopAlign, animate = false); persistAndApply() }
        segSplitTopLeft.setOnClickListener { curSplitTopAlign = "left"; styleSegments(listOf(segSplitTopLeft, segSplitTopCenter, segSplitTopRight), 0); updateSplitTopToolbarPosition("left", animate = true); persistAndApply() }
        segSplitTopCenter.setOnClickListener { curSplitTopAlign = "center"; styleSegments(listOf(segSplitTopLeft, segSplitTopCenter, segSplitTopRight), 1); updateSplitTopToolbarPosition("center", animate = true); persistAndApply() }
        segSplitTopRight.setOnClickListener { curSplitTopAlign = "right"; styleSegments(listOf(segSplitTopLeft, segSplitTopCenter, segSplitTopRight), 2); updateSplitTopToolbarPosition("right", animate = true); persistAndApply() }

        // Admin listeners
        btnAndyUnlock.setOnClickListener {
            val entered = etAndyPassword.text?.toString()?.trim() ?: ""
            val savedPass = prefs.getString(KEY_ANDY_ADMIN_PASSWORD, "1234") ?: "1234"
            if (entered == savedPass) {
                isAndyAdminUnlocked = true; tvAndyLockError.visibility = View.GONE
                (getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)?.hideSoftInputFromWindow(etAndyPassword.windowToken, 0)
                updateAllControlsFromState()
            } else {
                tvAndyLockError.text = "Incorrect password. Try again."; tvAndyLockError.visibility = View.VISIBLE
            }
        }
        etAndyPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_NULL) { btnAndyUnlock.performClick(); true } else false
        }
        btnAndyLockNow.setOnClickListener { isAndyAdminUnlocked = false; etAndyPassword.setText(""); updateAllControlsFromState() }
        swAndySplashEnabled.setOnCheckedChangeListener { _, checked -> curSplashEnabled = checked; llAndySplashDuration.visibility = if (checked) View.VISIBLE else View.GONE; persistAndApply() }
        btnSplashDurationDown.setOnClickListener { if (curSplashDuration > 1000L) { curSplashDuration -= 500L; tvSplashDurationValue.text = String.format("%.1fs", curSplashDuration / 1000f); persistAndApply() } }
        btnSplashDurationUp.setOnClickListener { if (curSplashDuration < 4000L) { curSplashDuration += 500L; tvSplashDurationValue.text = String.format("%.1fs", curSplashDuration / 1000f); persistAndApply() } }
        btnAndyToggleChangePass.setOnClickListener {
            layoutAndyChangePassForm.visibility = if (layoutAndyChangePassForm.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            tvAndyChangePassFeedback.visibility = View.GONE; etAndyCurrentPass.setText(""); etAndyNewPass.setText(""); etAndyConfirmPass.setText("")
        }
        btnAndySaveNewPass.setOnClickListener {
            val cur = etAndyCurrentPass.text?.toString()?.trim() ?: ""
            val np = etAndyNewPass.text?.toString()?.trim() ?: ""
            val cp = etAndyConfirmPass.text?.toString()?.trim() ?: ""
            val saved = prefs.getString(KEY_ANDY_ADMIN_PASSWORD, "1234") ?: "1234"
            when {
                cur != saved -> { tvAndyChangePassFeedback.setTextColor(Color.parseColor("#F87171")); tvAndyChangePassFeedback.text = "Current password is incorrect."; tvAndyChangePassFeedback.visibility = View.VISIBLE }
                np.length < 3 -> { tvAndyChangePassFeedback.setTextColor(Color.parseColor("#F87171")); tvAndyChangePassFeedback.text = "New password must be at least 3 characters."; tvAndyChangePassFeedback.visibility = View.VISIBLE }
                np != cp -> { tvAndyChangePassFeedback.setTextColor(Color.parseColor("#F87171")); tvAndyChangePassFeedback.text = "New passwords do not match."; tvAndyChangePassFeedback.visibility = View.VISIBLE }
                else -> {
                    prefs.edit().putString(KEY_ANDY_ADMIN_PASSWORD, np).apply()
                    tvAndyChangePassFeedback.setTextColor(Color.parseColor("#34D399")); tvAndyChangePassFeedback.text = "Password updated!"; tvAndyChangePassFeedback.visibility = View.VISIBLE
                    layoutAndyChangePassForm.postDelayed({ layoutAndyChangePassForm.visibility = View.GONE }, 1000)
                }
            }
        }

        // Updates listeners
        swAutoCheckUpdates.setOnCheckedChangeListener { _, checked -> curAutoCheckUpdates = checked; persistAndApply() }
        swBetaUpdates?.setOnCheckedChangeListener { _, checked ->
            curBetaUpdates = checked
            persistAndApply()
            tvSettingsUpdateStatus.setTextColor(Color.parseColor("#38BDF8"))
            tvSettingsUpdateStatus.text = if (checked) {
                "Beta channel enabled • Checks beta + stable releases"
            } else {
                "Stable channel • Checks official releases only"
            }
        }
        btnCheckForUpdate.setOnClickListener {
            btnCheckForUpdate.isEnabled = false
            tvSettingsUpdateStatus.setTextColor(Color.parseColor("#38BDF8"))
            tvSettingsUpdateStatus.text = if (curBetaUpdates) "Checking GitHub (Stable + Beta)..." else "Checking GitHub for updates..."
            lifecycleScope.launch {
                val res = AppUpdateManager.checkForUpdate(includeBeta = curBetaUpdates)
                btnCheckForUpdate.isEnabled = true
                when (res) {
                    is UpdateCheckResult.Available -> {
                        val tag = if (res.info.isBeta) " (BETA)" else ""
                        tvSettingsUpdateStatus.setTextColor(Color.parseColor("#4ADE80"))
                        tvSettingsUpdateStatus.text = "Update available: v${res.info.versionName}$tag"
                        AppUpdateManager.clearSkippedVersion(prefs)
                        showAppUpdateDialog(res.info)
                    }
                    is UpdateCheckResult.UpToDate -> {
                        tvSettingsUpdateStatus.setTextColor(Color.parseColor("#4ADE80"))
                        tvSettingsUpdateStatus.text = "You're on the latest version (v${BuildConfig.VERSION_NAME})"
                    }
                    is UpdateCheckResult.Error -> {
                        tvSettingsUpdateStatus.setTextColor(Color.parseColor("#F87171"))
                        tvSettingsUpdateStatus.text = "Update check failed: ${res.message}"
                    }
                }
            }
        }

        // Reset active section
        btnReset.setOnClickListener {
            when (activeTabIndex) {
                0 -> { curTheme = "dark"; curDarkBgStyle = "GRID"; curLightBgStyle = "WHITE"; updateAllControlsFromState(); persistAndApply(applyBg = true) }
                1 -> { curPenStyle = PenStyle.NORMAL; curPenSize = 8f; curPenColor = if (curTheme == "light") Color.BLACK else Color.WHITE; curHlStyle = PenStyle.NORMAL; curHlSize = 28f; curHlColor = Color.parseColor("#FACC15"); curEraserMode = EraserMode.PIXEL; curEraserSize = 32f; curDualTipStylus = true; curPalmToErase = true; updateAllControlsFromState(); persistAndApply() }
                2 -> { curCircleToSelect = true; curScribbleToErase = true; curTwoFingerUndo = true; curThreeFingerGestures = true; curSmoothInk = true; curShapeRecognition = false; curHandwritingToText = true; curAutoConvertText = false; updateAllControlsFromState(); persistAndApply() }
                3 -> { curBrowserScale = 67; curBrowserDesktopMode = false; curBrowserDoubleTap = false; curClockMode = "STOPWATCH"; curClockAlertDuration = 5; curClockCountdownMs = 180_000L; curClockScale = 1.0f; curShowTodayDate = true; curToolbarSide = "left"; curToolbarScale = 1.0f; curSplitTopScale = 1.0f; curSplitTopAlign = "center"; updateTopToolbarPosition("left", "top", animate = true); applyToolbarScale(1.0f); updateSplitTopToolbarPosition("center", animate = true); updateAllControlsFromState(); persistAndApply(applyBrowsers = true) }
                4 -> { curSplashEnabled = true; curSplashDuration = 1500L; updateAllControlsFromState(); persistAndApply() }
            }
        }

        btnDone.setOnClickListener { dialog.dismiss() }
        btnClose.setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener {
            com.techno.whiteboard.canvas.HandwritingRecognitionManager.removeStatusListener(inkStatusListener)
            activeTimerView?.applyScale(timerScale * com.techno.whiteboard.ui.UiScaleHelper.computeResponsiveScale(this))
        }

        selectTab(0)
        updateAllControlsFromState()
        dialog.show()
    }

    private fun showStyledNumberInputDialog(
        title: String,
        subtitle: String,
        initialValue: String,
        hintText: String,
        confirmLabel: String,
        minVal: Int,
        maxVal: Int,
        onConfirmed: (Int) -> Unit
    ) {
        val dialog = android.app.Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_number_input)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.tvNumberDialogTitle)
        val tvSubtitle = dialog.findViewById<TextView>(R.id.tvNumberDialogSubtitle)
        val etInput = dialog.findViewById<EditText>(R.id.etNumberDialogInput)
        val btnCancel = dialog.findViewById<TextView>(R.id.btnNumberDialogCancel)
        val btnConfirm = dialog.findViewById<TextView>(R.id.btnNumberDialogConfirm)

        tvTitle.text = title
        tvSubtitle.text = subtitle
        etInput.hint = hintText
        etInput.setText(initialValue)
        etInput.setSelection(etInput.text.length)
        btnConfirm.text = confirmLabel

        fun submit() {
            val parsed = com.techno.whiteboard.ui.UiScaleHelper.parseScalePercentageInput(
                etInput.text.toString(), minVal, maxVal
            )
            if (parsed != null) {
                dialog.dismiss()
                onConfirmed(parsed)
            } else {
                etInput.error = "$minVal-$maxVal"
            }
        }

        btnCancel.setOnClickListener { dialog.dismiss() }
        btnConfirm.setOnClickListener { submit() }
        etInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else false
        }

        dialog.show()
        com.techno.whiteboard.ui.UiScaleHelper.applyDialogRootZoom(dialog)
        etInput.requestFocus()
    }

    private fun showBrowserScaleInputDialog(currentPercent: Int, onApplied: (Int) -> Unit) {
        showStyledNumberInputDialog(
            title = "Browser Scale",
            subtitle = "Enter scale percentage (25% - 200%)",
            initialValue = currentPercent.toString(),
            hintText = "25 - 200",
            confirmLabel = "Apply",
            minVal = 25,
            maxVal = 200,
            onConfirmed = onApplied
        )
    }

    private fun showEditTextDialog(
        textItem: com.techno.whiteboard.model.WhiteboardText,
        canvas: WhiteboardCanvasView
    ) {
        val dm = resources.displayMetrics
        val pad = (18 * dm.density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#1A1F2C"))
                cornerRadius = 16f * dm.density
                setStroke((1 * dm.density).toInt(), Color.parseColor("#334155"))
            }
        }
        val title = TextView(this).apply {
            text = "Edit Recognized Text"
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 15f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, (10 * dm.density).toInt())
        }
        val editText = EditText(this).apply {
            setText(textItem.text)
            setSelection(textItem.text.length)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#64748B"))
            textSize = 15f
            minLines = 2
            maxLines = 5
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#0F172A"))
                cornerRadius = 10f * dm.density
                setStroke((1 * dm.density).toInt(), Color.parseColor("#38BDF8"))
            }
            val p = (12 * dm.density).toInt()
            setPadding(p, p, p, p)
        }
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, (14 * dm.density).toInt(), 0, 0)
        }
        val dialog = android.app.Dialog(this).apply {
            requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        }
        val btnCancel = TextView(this).apply {
            text = "Cancel"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 14f
            setPadding((14 * dm.density).toInt(), (8 * dm.density).toInt(), (14 * dm.density).toInt(), (8 * dm.density).toInt())
            setOnClickListener { dialog.dismiss() }
        }
        val btnApply = TextView(this).apply {
            text = "Save"
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#0284C7"))
                cornerRadius = 10f * dm.density
            }
            setPadding((18 * dm.density).toInt(), (8 * dm.density).toInt(), (18 * dm.density).toInt(), (8 * dm.density).toInt())
            setOnClickListener {
                canvas.updateTextContent(textItem, editText.text?.toString() ?: "")
                dialog.dismiss()
            }
        }
        btnRow.addView(btnCancel)
        btnRow.addView(btnApply)
        container.addView(title)
        container.addView(editText)
        container.addView(btnRow)
        dialog.setContentView(container)
        dialog.show()
        dialog.window?.setLayout((360 * dm.density).toInt().coerceAtMost((dm.widthPixels * 0.85f).toInt()), ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showAppUpdateDialog(info: RemoteVersionInfo) {
        if (isFinishing || isDestroyed) return
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dialog = android.app.Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_app_update)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)

        val dm = resources.displayMetrics
        val dialogW = (440 * dm.density).toInt().coerceAtMost((dm.widthPixels * 0.86f).toInt())
        val maxDialogH = (dm.heightPixels * 0.84f).toInt()

        val tvVersionBadge = dialog.findViewById<TextView>(R.id.tvUpdateVersionBadge)
        val tvVersionSummary = dialog.findViewById<TextView>(R.id.tvUpdateVersionSummary)
        val tvNotes = dialog.findViewById<TextView>(R.id.tvUpdateNotes)
        val llNotesCards = dialog.findViewById<LinearLayout>(R.id.llUpdateNotesCards)
        val btnClose = dialog.findViewById<ImageButton>(R.id.btnUpdateDialogClose)

        val llProgressContainer = dialog.findViewById<View>(R.id.llUpdateProgressContainer)
        val progressBar = dialog.findViewById<android.widget.ProgressBar>(R.id.progressUpdateDownload)
        val tvProgressDetail = dialog.findViewById<TextView>(R.id.tvUpdateProgressDetail)
        val tvProgressPercent = dialog.findViewById<TextView>(R.id.tvUpdateProgressPercent)

        val llPromptButtons = dialog.findViewById<View>(R.id.llUpdatePromptButtons)
        val llDownloadingButtons = dialog.findViewById<View>(R.id.llUpdateDownloadingButtons)
        val llReadyButtons = dialog.findViewById<View>(R.id.llUpdateReadyButtons)

        val btnSkip = dialog.findViewById<Button>(R.id.btnUpdateSkip)
        val btnLater = dialog.findViewById<Button>(R.id.btnUpdateLater)
        val btnDownload = dialog.findViewById<Button>(R.id.btnUpdateDownload)
        val btnCancelDownload = dialog.findViewById<Button>(R.id.btnUpdateCancelDownload)
        val btnInstallNow = dialog.findViewById<Button>(R.id.btnUpdateInstallNow)

        tvVersionBadge?.text = if (info.isBeta) "v${info.versionName} BETA" else "v${info.versionName}"
        tvVersionSummary?.text = "v${BuildConfig.VERSION_NAME} → v${info.versionName}" +
            (if (info.isBeta) " • Beta Preview" else " • Stable Release")
        tvNotes?.text = info.releaseNotes

        // Render clean, scannable highlight cards for each release note bullet
        if (llNotesCards != null) {
            llNotesCards.removeAllViews()
            val d = dm.density
            val lines = info.releaseNotes
                .split("\n")
                .map { it.trim().removePrefix("•").removePrefix("-").removePrefix("*").trim() }
                .filter { it.isNotBlank() }

            if (lines.isEmpty()) {
                tvNotes?.visibility = View.VISIBLE
            } else {
                tvNotes?.visibility = View.GONE
                lines.forEachIndexed { idx, line ->
                    val colonIdx = line.indexOf(':')
                    val hasHeading = colonIdx in 2..46
                    val heading = if (hasHeading) line.substring(0, colonIdx).trim() else null
                    val body = if (hasHeading) line.substring(colonIdx + 1).trim() else line

                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.TOP
                        setBackgroundResource(R.drawable.bg_settings_card_glass)
                        setPadding((11 * d).toInt(), (9 * d).toInt(), (11 * d).toInt(), (9 * d).toInt())
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            if (idx > 0) topMargin = (6 * d).toInt()
                        }
                    }

                    val dot = View(this).apply {
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(if (info.isBeta) Color.parseColor("#FBBF24") else Color.parseColor("#38BDF8"))
                        }
                        layoutParams = LinearLayout.LayoutParams((7 * d).toInt(), (7 * d).toInt()).apply {
                            topMargin = (5 * d).toInt()
                            marginEnd = (9 * d).toInt()
                        }
                    }

                    val col = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }

                    if (!heading.isNullOrBlank()) {
                        col.addView(TextView(this).apply {
                            text = heading
                            setTextColor(Color.parseColor("#F8FAFC"))
                            textSize = 11.5f
                            typeface = Typeface.DEFAULT_BOLD
                        })
                    }
                    if (body.isNotBlank()) {
                        col.addView(TextView(this).apply {
                            text = body
                            setTextColor(Color.parseColor("#94A3B8"))
                            textSize = 10.2f
                            setLineSpacing(2f * d, 1f)
                            if (!heading.isNullOrBlank()) {
                                setPadding(0, (2 * d).toInt(), 0, 0)
                            }
                        })
                    }

                    card.addView(dot)
                    card.addView(col)
                    llNotesCards.addView(card)
                }
            }
        }

        var isCancelled = false
        var downloadedApk: File? = null

        btnClose?.setOnClickListener {
            isCancelled = true
            dialog.dismiss()
        }
        btnSkip?.setOnClickListener {
            AppUpdateManager.recordSkipVersion(prefs, info.versionCode)
            dialog.dismiss()
        }
        btnLater?.setOnClickListener {
            AppUpdateManager.recordLaterClicked(prefs)
            dialog.dismiss()
        }
        btnCancelDownload?.setOnClickListener {
            isCancelled = true
            dialog.setCancelable(true)
            llProgressContainer?.visibility = View.GONE
            llDownloadingButtons?.visibility = View.GONE
            llPromptButtons?.visibility = View.VISIBLE
            btnClose?.visibility = View.VISIBLE
        }
        btnInstallNow?.setOnClickListener {
            downloadedApk?.let { launchApkInstallFlow(it) }
        }
        btnDownload?.setOnClickListener {
            isCancelled = false
            dialog.setCancelable(false)
            btnClose?.visibility = View.INVISIBLE
            llPromptButtons?.visibility = View.GONE
            llReadyButtons?.visibility = View.GONE
            llProgressContainer?.visibility = View.VISIBLE
            llDownloadingButtons?.visibility = View.VISIBLE
            progressBar?.progress = 0
            tvProgressPercent?.text = "0%"
            tvProgressDetail?.text = "Connecting to GitHub..."

            lifecycleScope.launch {
                val res = AppUpdateManager.downloadApk(
                    context = this@MainActivity,
                    info = info,
                    onProgress = { percent, downloaded, total ->
                        progressBar?.progress = percent
                        tvProgressPercent?.text = "$percent%"
                        val mbDone = downloaded / (1024f * 1024f)
                        val text = if (total > 0L) {
                            val mbTotal = total / (1024f * 1024f)
                            String.format("Downloading update • %.1f / %.1f MB", mbDone, mbTotal)
                        } else {
                            String.format("Downloading update • %.1f MB", mbDone)
                        }
                        tvProgressDetail?.text = text
                    },
                    isCancelled = { isCancelled }
                )

                dialog.setCancelable(true)
                btnClose?.visibility = View.VISIBLE
                llDownloadingButtons?.visibility = View.GONE

                res.onSuccess { apkFile ->
                    downloadedApk = apkFile
                    progressBar?.progress = 100
                    tvProgressPercent?.text = "100%"
                    tvProgressDetail?.text = "Ready to install v${info.versionName}"
                    llReadyButtons?.visibility = View.VISIBLE
                    launchApkInstallFlow(apkFile)
                }.onFailure { err ->
                    if (!isCancelled) {
                        tvProgressDetail?.text = "Download failed: ${err.message ?: "Error"}"
                        tvProgressPercent?.text = "!"
                        llPromptButtons?.visibility = View.VISIBLE
                    }
                }
            }
        }

        dialog.show()
        dialog.window?.setLayout(dialogW, maxDialogH)
    }

    private fun launchApkInstallFlow(apkFile: File) {
        if (!apkFile.exists()) {
            return
        }
        if (!AppUpdateManager.canInstallPackages(this)) {
            pendingInstallApkFile = apkFile
            unknownSourcesPermissionLauncher.launch(AppUpdateManager.buildInstallPermissionIntent(this))
            return
        }
        pendingInstallApkFile = null
        startActivity(AppUpdateManager.buildInstallApkIntent(this, apkFile))
    }

    private fun showTemplateDialog() {
        val dialog = android.app.Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_background_template)
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)

        val dm = resources.displayMetrics
        val dialogW = (330 * dm.density).toInt().coerceAtMost((dm.widthPixels * 0.90f).toInt())
        val wlp = dialog.window?.attributes
        if (wlp != null) {
            wlp.width = dialogW
            wlp.height = ViewGroup.LayoutParams.WRAP_CONTENT
            wlp.gravity = Gravity.TOP or Gravity.START
            wlp.x = (70 * dm.density).toInt()
            wlp.y = (55 * dm.density).toInt()
            wlp.dimAmount = 0.2f
            dialog.window?.attributes = wlp
        }

        val isSplit = splitBoardContainer.splitMode != SplitMode.FULL_SCREEN
        val llScopeContainer = dialog.findViewById<View>(R.id.llScopeContainer)
        val rbScopeAll = dialog.findViewById<RadioButton>(R.id.rbScopeAll)
        llScopeContainer.visibility = if (isSplit) View.VISIBLE else View.GONE

        val activeCanvas = splitBoardContainer.getActiveCanvas()

        fun applyColor(color: Int) {
            if (!isSplit || rbScopeAll.isChecked) {
                splitBoardContainer.setGlobalBackgroundColor(color)
            } else {
                splitBoardContainer.setActiveZoneBackgroundColor(color)
            }
            val active = splitBoardContainer.getActiveCanvas()
            if (color == Color.WHITE && active.toolState.color == Color.WHITE) {
                for (i in 0 until splitBoardContainer.getVisibleZoneCount()) {
                    splitBoardContainer.getCanvasForZone(i).toolState.color = Color.BLACK
                }
                syncUnifiedToolbarState(active)
            } else if (color == Color.parseColor("#164E3D") && active.toolState.color == Color.BLACK) {
                for (i in 0 until splitBoardContainer.getVisibleZoneCount()) {
                    splitBoardContainer.getCanvasForZone(i).toolState.color = Color.WHITE
                }
                syncUnifiedToolbarState(active)
            }
            saveThemePreferences(active.canvasBackgroundColor, active.patternType)
        }

        fun applyPattern(pattern: PatternType) {
            if (!isSplit || rbScopeAll.isChecked) {
                splitBoardContainer.setGlobalPattern(pattern)
            } else {
                splitBoardContainer.setActiveZonePattern(pattern)
            }
            val active = splitBoardContainer.getActiveCanvas()
            saveThemePreferences(active.canvasBackgroundColor, active.patternType)
        }

        // Color mapping
        val colorViews = listOf(
            dialog.findViewById<View>(R.id.colorWhite) to Color.WHITE,
            dialog.findViewById<View>(R.id.colorIvory) to Color.parseColor("#FAF7EE"),
            dialog.findViewById<View>(R.id.colorChalkboard) to Color.parseColor("#164E3D"),
            dialog.findViewById<View>(R.id.colorSlate) to Color.parseColor("#1E293B"),
            dialog.findViewById<View>(R.id.colorBlack) to Color.parseColor("#090D16"),
            dialog.findViewById<View>(R.id.colorNavy) to Color.parseColor("#0F2B5C"),
            dialog.findViewById<View>(R.id.colorLightGray) to Color.parseColor("#F1F5F9"),
            dialog.findViewById<View>(R.id.colorMint) to Color.parseColor("#ECFDF5")
        )

        fun updateColorSelection(selectedColor: Int) {
            for ((view, color) in colorViews) {
                val isSelected = (color == selectedColor)
                view.setBackgroundResource(if (isSelected) R.drawable.bg_menu_card_active else R.drawable.bg_menu_card)
            }
        }

        updateColorSelection(activeCanvas.canvasBackgroundColor)

        for ((view, color) in colorViews) {
            view.setOnClickListener {
                updateColorSelection(color)
                applyColor(color)
            }
        }

        // Pattern mapping
        val patternViews = listOf(
            dialog.findViewById<View>(R.id.patternLinedMargin) to PatternType.LINED_NOTEBOOK_MARGIN,
            dialog.findViewById<View>(R.id.patternLinedRuled) to PatternType.LINED_RULED,
            dialog.findViewById<View>(R.id.patternMathGrid) to PatternType.GRID,
            dialog.findViewById<View>(R.id.patternSmallGrid) to PatternType.SMALL_GRID,
            dialog.findViewById<View>(R.id.patternDotted) to PatternType.DOTTED,
            dialog.findViewById<View>(R.id.patternIsometric) to PatternType.ISOMETRIC,
            dialog.findViewById<View>(R.id.patternMusic) to PatternType.MUSIC_STAFF,
            dialog.findViewById<View>(R.id.patternHex) to PatternType.HEXAGONAL,
            dialog.findViewById<View>(R.id.patternBlank) to PatternType.NONE
        )

        fun updatePatternSelection(selectedPattern: PatternType) {
            for ((view, pattern) in patternViews) {
                val isSelected = (pattern == selectedPattern)
                view.setBackgroundResource(if (isSelected) R.drawable.bg_menu_card_active else R.drawable.bg_menu_card)
            }
        }

        updatePatternSelection(activeCanvas.patternType)

        for ((view, pattern) in patternViews) {
            view.setOnClickListener {
                updatePatternSelection(pattern)
                applyPattern(pattern)
            }
        }

        dialog.findViewById<View>(R.id.btnTemplateDialogClose).setOnClickListener {
            dialog.dismiss()
        }

        dialog.findViewById<View>(R.id.btnTemplateDone).setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }




    private var colorPickerDialog: android.app.Dialog? = null

    private fun showColorPickerDialog(targetCanvas: WhiteboardCanvasView) {
        colorPickerDialog?.dismiss()
        val dialog = android.app.Dialog(this)
        colorPickerDialog = dialog
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_color_picker)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)

        val dm = resources.displayMetrics
        dialog.window?.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val wlp = dialog.window?.attributes
        wlp?.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        wlp?.y = (78 * dm.density * computeEffectiveToolbarScale()).toInt()
        wlp?.dimAmount = 0.15f
        dialog.window?.attributes = wlp

        val swatchContainers = listOf(
            dialog.findViewById<FrameLayout>(R.id.swatchContainer1),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer2),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer3),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer4),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer5),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer6),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer7),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer8),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer9),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer10),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer11),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer12),
            dialog.findViewById<FrameLayout>(R.id.swatchContainer13)
        )

        val swatchRings = listOf(
            dialog.findViewById<View>(R.id.swatchRing1),
            dialog.findViewById<View>(R.id.swatchRing2),
            dialog.findViewById<View>(R.id.swatchRing3),
            dialog.findViewById<View>(R.id.swatchRing4),
            dialog.findViewById<View>(R.id.swatchRing5),
            dialog.findViewById<View>(R.id.swatchRing6),
            dialog.findViewById<View>(R.id.swatchRing7),
            dialog.findViewById<View>(R.id.swatchRing8),
            dialog.findViewById<View>(R.id.swatchRing9),
            dialog.findViewById<View>(R.id.swatchRing10),
            dialog.findViewById<View>(R.id.swatchRing11),
            dialog.findViewById<View>(R.id.swatchRing12),
            dialog.findViewById<View>(R.id.swatchRing13)
        )

        val swatchInners = listOf(
            dialog.findViewById<View>(R.id.swatchInner1),
            dialog.findViewById<View>(R.id.swatchInner2),
            dialog.findViewById<View>(R.id.swatchInner3),
            dialog.findViewById<View>(R.id.swatchInner4),
            dialog.findViewById<View>(R.id.swatchInner5),
            dialog.findViewById<View>(R.id.swatchInner6),
            dialog.findViewById<View>(R.id.swatchInner7),
            dialog.findViewById<View>(R.id.swatchInner8),
            dialog.findViewById<View>(R.id.swatchInner9),
            dialog.findViewById<View>(R.id.swatchInner10),
            dialog.findViewById<View>(R.id.swatchInner11),
            dialog.findViewById<View>(R.id.swatchInner12),
            dialog.findViewById<View>(R.id.swatchInner13)
        )

        val btnWheel = dialog.findViewById<FrameLayout>(R.id.btnCustomWheelShortcut)
        val wheelRing = dialog.findViewById<View>(R.id.wheelRing)
        val ivWheel = dialog.findViewById<ImageView>(R.id.ivCustomWheelIcon)

        // 13 Curated Colors: Row 1 (7) + Row 2 (6)
        val paletteColors = listOf(
            Color.WHITE,
            Color.parseColor("#EF4444"), // Red
            Color.parseColor("#F97316"), // Orange
            Color.parseColor("#EAB308"), // Yellow
            Color.parseColor("#10B981"), // Green
            Color.parseColor("#06B6D4"), // Cyan
            Color.parseColor("#3B82F6"), // Blue
            Color.parseColor("#8B5CF6"), // Purple
            Color.parseColor("#EC4899"), // Pink
            Color.parseColor("#14B8A6"), // Teal
            Color.parseColor("#F59E0B"), // Amber
            Color.parseColor("#64748B"), // Slate Gray
            Color.BLACK
        )

        // Initialize inner circles
        for (i in swatchInners.indices) {
            val c = paletteColors[i]
            val gd = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c)
                if (c == Color.WHITE) {
                    setStroke((1f * dm.density).toInt(), Color.parseColor("#94A3B8"))
                }
            }
            swatchInners[i].background = gd
        }

        // Draw rainbow sweep icon for custom wheel button
        val sizePx = (24 * dm.density).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val radius = cx - (1.5f * dm.density)
        val sweepColors = intArrayOf(
            Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED
        )
        val wheelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = SweepGradient(cx, cy, sweepColors, null)
        }
        canvas.drawCircle(cx, cy, radius, wheelPaint)
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1F2C")
        }
        canvas.drawCircle(cx, cy, radius * 0.44f, centerPaint)
        val hubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        canvas.drawCircle(cx, cy, radius * 0.18f, hubPaint)
        ivWheel.setImageBitmap(bmp)

        fun updateUI() {
            val currentColor = targetCanvas.toolState.color
            val activeGreen = Color.parseColor("#22C55E")
            val activeGreenTint = Color.parseColor("#132B20")
            val inactiveRingColor = Color.parseColor("#2A3245")
            val inactiveRingFill = Color.parseColor("#181E2E")

            var matchedPreset = false
            for (i in swatchContainers.indices) {
                val isSelected = (paletteColors[i] == currentColor)
                if (isSelected) matchedPreset = true

                val ringBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (isSelected) {
                        setColor(activeGreenTint)
                        setStroke((1.5f * dm.density).toInt(), activeGreen)
                    } else {
                        setColor(inactiveRingFill)
                        setStroke((1f * dm.density).toInt(), inactiveRingColor)
                    }
                }
                swatchRings[i].background = ringBg
            }

            // Wheel ring is active when using a custom color not in the preset swatches
            val wheelRingBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (!matchedPreset) {
                    setColor(activeGreenTint)
                    setStroke((1.5f * dm.density).toInt(), activeGreen)
                } else {
                    setColor(inactiveRingFill)
                    setStroke((1f * dm.density).toInt(), inactiveRingColor)
                }
            }
            wheelRing.background = wheelRingBg
        }

        updateUI()

        // Swatch clicks
        for (i in swatchContainers.indices) {
            swatchContainers[i].setOnClickListener {
                targetCanvas.toolState.color = paletteColors[i]
                syncUnifiedToolbarState(targetCanvas)
                updateUI()
            }
        }

        // Wheel shortcut click
        btnWheel.setOnClickListener {
            val loc = IntArray(2)
            btnWheel.getLocationOnScreen(loc)
            val anchorX = if (loc[0] > 0) loc[0] + btnWheel.width / 2 else null
            colorPickerDialog?.dismiss()
            showCustomColorWheelDialog(targetCanvas.toolState.color, "Pen Color", anchorX) { pickedColor ->
                targetCanvas.toolState.color = pickedColor
                syncUnifiedToolbarState(targetCanvas)
                updateUI()
            }
        }

        dialog.show()
        com.techno.whiteboard.ui.UiScaleHelper.applyDialogRootZoom(dialog)
    }




    private var penCustomizerDialog: android.app.Dialog? = null

    private fun showPenCustomizerDialog(targetCanvas: WhiteboardCanvasView) {
        penCustomizerDialog?.dismiss()
        val dialog = android.app.Dialog(this)
        penCustomizerDialog = dialog
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_pen_customizer)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)

        val dm = resources.displayMetrics
        dialog.window?.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val wlp = dialog.window?.attributes
        wlp?.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        wlp?.y = (78 * dm.density * computeEffectiveToolbarScale()).toInt()
        wlp?.dimAmount = 0.15f
        dialog.window?.attributes = wlp

        val cardNormal = dialog.findViewById<View>(R.id.cardPenNormal)
        val ivNormal = dialog.findViewById<ImageView>(R.id.ivPenNormal)
        val tvNormal = dialog.findViewById<TextView>(R.id.tvPenNormal)

        val cardDotted = dialog.findViewById<View>(R.id.cardPenDotted)
        val ivDotted = dialog.findViewById<ImageView>(R.id.ivPenDotted)
        val tvDotted = dialog.findViewById<TextView>(R.id.tvPenDotted)

        val cardWavy = dialog.findViewById<View>(R.id.cardPenWavy)
        val ivWavy = dialog.findViewById<ImageView>(R.id.ivPenWavy)
        val tvWavy = dialog.findViewById<TextView>(R.id.tvPenWavy)

        val dotContainers = listOf(
            dialog.findViewById<FrameLayout>(R.id.dotContainer1),
            dialog.findViewById<FrameLayout>(R.id.dotContainer2),
            dialog.findViewById<FrameLayout>(R.id.dotContainer3),
            dialog.findViewById<FrameLayout>(R.id.dotContainer4),
            dialog.findViewById<FrameLayout>(R.id.dotContainer5),
            dialog.findViewById<FrameLayout>(R.id.dotContainer6)
        )

        val dotRings = listOf(
            dialog.findViewById<View>(R.id.dotRing1),
            dialog.findViewById<View>(R.id.dotRing2),
            dialog.findViewById<View>(R.id.dotRing3),
            dialog.findViewById<View>(R.id.dotRing4),
            dialog.findViewById<View>(R.id.dotRing5),
            dialog.findViewById<View>(R.id.dotRing6)
        )

        val dotInners = listOf(
            dialog.findViewById<View>(R.id.dotInner1),
            dialog.findViewById<View>(R.id.dotInner2),
            dialog.findViewById<View>(R.id.dotInner3),
            dialog.findViewById<View>(R.id.dotInner4),
            dialog.findViewById<View>(R.id.dotInner5),
            dialog.findViewById<View>(R.id.dotInner6)
        )

        // Pen preset sizes: 2pt (XS), 4pt (S), 8pt (M - Default), 14pt (L), 22pt (XL), 32pt (XXL)
        val dotSizes = listOf(2f, 4f, 8f, 14f, 22f, 32f)

        fun updateStyleUI(style: PenStyle) {
            targetCanvas.toolState.penStyle = style
            targetCanvas.toolState.toolType = ToolType.PEN
            syncUnifiedToolbarState(targetCanvas)

            val activeGreen = Color.parseColor("#22C55E")
            val inactiveIcon = Color.parseColor("#94A3B8")
            val inactiveText = Color.parseColor("#CBD5E1")

            val selectedBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 8f * dm.density
                setColor(Color.parseColor("#132B20"))
                setStroke((1.5f * dm.density).toInt(), activeGreen)
            }

            fun unselectedBg() = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 8f * dm.density
                setColor(Color.TRANSPARENT)
            }

            cardNormal.background = if (style == PenStyle.NORMAL) selectedBg else unselectedBg()
            ivNormal.setColorFilter(if (style == PenStyle.NORMAL) activeGreen else inactiveIcon)
            tvNormal.setTextColor(if (style == PenStyle.NORMAL) activeGreen else inactiveText)
            tvNormal.setTypeface(null, if (style == PenStyle.NORMAL) Typeface.BOLD else Typeface.NORMAL)

            cardDotted.background = if (style == PenStyle.DOTTED) selectedBg else unselectedBg()
            ivDotted.setColorFilter(if (style == PenStyle.DOTTED) activeGreen else inactiveIcon)
            tvDotted.setTextColor(if (style == PenStyle.DOTTED) activeGreen else inactiveText)
            tvDotted.setTypeface(null, if (style == PenStyle.DOTTED) Typeface.BOLD else Typeface.NORMAL)

            cardWavy.background = if (style == PenStyle.WAVY) selectedBg else unselectedBg()
            ivWavy.setColorFilter(if (style == PenStyle.WAVY) activeGreen else inactiveIcon)
            tvWavy.setTextColor(if (style == PenStyle.WAVY) activeGreen else inactiveText)
            tvWavy.setTypeface(null, if (style == PenStyle.WAVY) Typeface.BOLD else Typeface.NORMAL)
        }

        fun updateDotUI(selectedIdx: Int) {
            val thickness = dotSizes[selectedIdx.coerceIn(0, dotSizes.size - 1)]
            targetCanvas.toolState.strokeWidth = thickness
            targetCanvas.toolState.toolType = ToolType.PEN
            syncUnifiedToolbarState(targetCanvas)

            val activeGreen = Color.parseColor("#22C55E")
            val activeGreenTint = Color.parseColor("#132B20")
            val inactiveRingColor = Color.parseColor("#2A3245")
            val inactiveRingFill = Color.parseColor("#181E2E")
            val inactiveDotColor = Color.parseColor("#E2E8F0")

            for (i in dotContainers.indices) {
                val isSelected = (i == selectedIdx)
                val ringBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (isSelected) {
                        setColor(activeGreenTint)
                        setStroke((1.5f * dm.density).toInt(), activeGreen)
                    } else {
                        setColor(inactiveRingFill)
                        setStroke((1f * dm.density).toInt(), inactiveRingColor)
                    }
                }
                dotRings[i].background = ringBg

                val innerBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSelected) activeGreen else inactiveDotColor)
                }
                dotInners[i].background = innerBg
            }
        }

        // Initialize state
        updateStyleUI(targetCanvas.toolState.penStyle)
        val initialIdx = dotSizes.indices.minByOrNull { kotlin.math.abs(dotSizes[it] - targetCanvas.toolState.strokeWidth) } ?: 2
        updateDotUI(initialIdx)

        cardNormal.setOnClickListener { updateStyleUI(PenStyle.NORMAL) }
        cardDotted.setOnClickListener { updateStyleUI(PenStyle.DOTTED) }
        cardWavy.setOnClickListener { updateStyleUI(PenStyle.WAVY) }

        for (i in dotContainers.indices) {
            dotContainers[i].setOnClickListener {
                updateDotUI(i)
            }
        }

        dialog.show()
        com.techno.whiteboard.ui.UiScaleHelper.applyDialogRootZoom(dialog)
    }




    private fun showCustomColorWheelDialog(
        initialColor: Int,
        titleText: String = "Custom Color",
        anchorX: Int? = null,
        onColorSelected: (Int) -> Unit
    ) {
        val wheelDialog = android.app.Dialog(this)
        wheelDialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        wheelDialog.setContentView(R.layout.dialog_laser_color_wheel)
        wheelDialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        wheelDialog.setCanceledOnTouchOutside(true)

        val dm = resources.displayMetrics
        val dialogW = (240 * dm.density).toInt().coerceAtMost((dm.widthPixels * 0.9f).toInt())

        val wlp = wheelDialog.window?.attributes
        if (wlp != null) {
            wlp.width = dialogW
            wlp.height = ViewGroup.LayoutParams.WRAP_CONTENT
            if (anchorX != null && anchorX > 0) {
                wlp.gravity = Gravity.BOTTOM or Gravity.START
                val margin = (8 * dm.density).toInt()
                val targetLeft = anchorX - dialogW / 2
                wlp.x = targetLeft.coerceIn(margin, dm.widthPixels - dialogW - margin)
            } else {
                wlp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            }
            wlp.y = (55 * dm.density).toInt()
            wlp.dimAmount = 0.2f
            wheelDialog.window?.attributes = wlp
        }

        val tvTitle = wheelDialog.findViewById<TextView>(R.id.tvLaserWheelTitle)
        val btnClose = wheelDialog.findViewById<ImageButton>(R.id.btnLaserWheelClose)
        val colorWheel = wheelDialog.findViewById<com.techno.whiteboard.ui.ColorWheelView>(R.id.laserColorWheel)
        val sbBrightness = wheelDialog.findViewById<SeekBar>(R.id.sbLaserWheelBrightness)
        val viewPreview = wheelDialog.findViewById<View>(R.id.viewLaserWheelPreview)
        val tvHex = wheelDialog.findViewById<TextView>(R.id.tvLaserWheelHex)
        val btnApply = wheelDialog.findViewById<View>(R.id.btnApplyLaserWheelColor)

        tvTitle.text = titleText
        var pickedColor = initialColor

        fun isColorTooDark(c: Int): Boolean {
            val r = Color.red(c) / 255.0
            val g = Color.green(c) / 255.0
            val b = Color.blue(c) / 255.0
            return (0.2126 * r + 0.7152 * g + 0.0722 * b) < 0.25
        }

        fun updateWheelPreview(color: Int) {
            pickedColor = color
            viewPreview.backgroundTintList = null
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke((1.5f * dm.density).toInt(), Color.parseColor("#475569"))
            }
            viewPreview.background = bg
            val hex = String.format("#%06X", (0xFFFFFF and color))
            tvHex.text = hex
            tvHex.setTextColor(if (isColorTooDark(color)) Color.parseColor("#22C55E") else color)
        }

        // Initialize with initialColor HSV
        val hsv = FloatArray(3)
        Color.colorToHSV(initialColor, hsv)
        val initB = (hsv[2] * 100).toInt().coerceIn(10, 100)
        colorWheel.brightness = initB / 100f
        sbBrightness.progress = initB
        colorWheel.setColor(initialColor)
        updateWheelPreview(initialColor)

        // Setup 8 preset swatches
        val presetColors = intArrayOf(
            Color.WHITE,
            Color.parseColor("#EF4444"), // Red
            Color.parseColor("#F97316"), // Orange
            Color.parseColor("#FACC15"), // Yellow
            Color.parseColor("#22C55E"), // Green
            Color.parseColor("#06B6D4"), // Cyan
            Color.parseColor("#3B82F6"), // Blue
            Color.parseColor("#A855F7")  // Purple
        )
        val presetIds = intArrayOf(
            R.id.presetColor1, R.id.presetColor2, R.id.presetColor3, R.id.presetColor4,
            R.id.presetColor5, R.id.presetColor6, R.id.presetColor7, R.id.presetColor8
        )
        for (i in presetIds.indices) {
            val pView = wheelDialog.findViewById<View>(presetIds[i]) ?: continue
            val c = presetColors[i]
            val swatchBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c)
                setStroke((1.5f * dm.density).toInt(), Color.parseColor("#334155"))
            }
            pView.background = swatchBg
            pView.setOnClickListener {
                sbBrightness.progress = 100
                colorWheel.brightness = 1.0f
                colorWheel.setColor(c)
                updateWheelPreview(c)
                onColorSelected(c)
            }
        }

        colorWheel.onColorChanged = { newColor ->
            updateWheelPreview(newColor)
            onColorSelected(newColor)
        }

        sbBrightness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    val b = (progress.coerceAtLeast(10)) / 100f
                    colorWheel.brightness = b
                    updateWheelPreview(colorWheel.currentColor)
                    onColorSelected(colorWheel.currentColor)
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        btnClose.setOnClickListener {
            wheelDialog.dismiss()
        }

        btnApply.setOnClickListener {
            onColorSelected(pickedColor)
            wheelDialog.dismiss()
        }

        wheelDialog.show()
    }

    private var highlighterCustomizerDialog: android.app.Dialog? = null

    private fun showHighlighterCustomizerDialog(targetCanvas: WhiteboardCanvasView) {
        highlighterCustomizerDialog?.dismiss()
        val dialog = android.app.Dialog(this)
        highlighterCustomizerDialog = dialog
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_highlighter_customizer)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)

        val dm = resources.displayMetrics
        dialog.window?.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val wlp = dialog.window?.attributes
        wlp?.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        wlp?.y = (78 * dm.density * computeEffectiveToolbarScale()).toInt()
        wlp?.dimAmount = 0.15f
        dialog.window?.attributes = wlp

        val cardSimple = dialog.findViewById<View>(R.id.cardHlSimple)
        val ivSimple = dialog.findViewById<ImageView>(R.id.ivHlSimple)
        val tvSimple = dialog.findViewById<TextView>(R.id.tvHlSimple)

        val cardWavy = dialog.findViewById<View>(R.id.cardHlWavy)
        val ivWavy = dialog.findViewById<ImageView>(R.id.ivHlWavy)
        val tvWavy = dialog.findViewById<TextView>(R.id.tvHlWavy)

        val cardDotted = dialog.findViewById<View>(R.id.cardHlDotted)
        val ivDotted = dialog.findViewById<ImageView>(R.id.ivHlDotted)
        val tvDotted = dialog.findViewById<TextView>(R.id.tvHlDotted)

        val cardLaser = dialog.findViewById<View>(R.id.cardHlLaser)
        val ivLaser = dialog.findViewById<ImageView>(R.id.ivHlLaser)
        val tvLaser = dialog.findViewById<TextView>(R.id.tvHlLaser)

        val cardColor = dialog.findViewById<View>(R.id.cardHlColor)
        val viewColorDot = dialog.findViewById<View>(R.id.viewHlColorDot)

        val dotContainers = listOf(
            dialog.findViewById<FrameLayout>(R.id.dotContainer1),
            dialog.findViewById<FrameLayout>(R.id.dotContainer2),
            dialog.findViewById<FrameLayout>(R.id.dotContainer3),
            dialog.findViewById<FrameLayout>(R.id.dotContainer4),
            dialog.findViewById<FrameLayout>(R.id.dotContainer5),
            dialog.findViewById<FrameLayout>(R.id.dotContainer6)
        )

        val dotRings = listOf(
            dialog.findViewById<View>(R.id.dotRing1),
            dialog.findViewById<View>(R.id.dotRing2),
            dialog.findViewById<View>(R.id.dotRing3),
            dialog.findViewById<View>(R.id.dotRing4),
            dialog.findViewById<View>(R.id.dotRing5),
            dialog.findViewById<View>(R.id.dotRing6)
        )

        val dotInners = listOf(
            dialog.findViewById<View>(R.id.dotInner1),
            dialog.findViewById<View>(R.id.dotInner2),
            dialog.findViewById<View>(R.id.dotInner3),
            dialog.findViewById<View>(R.id.dotInner4),
            dialog.findViewById<View>(R.id.dotInner5),
            dialog.findViewById<View>(R.id.dotInner6)
        )

        val hlSizes = listOf(12f, 18f, 28f, 40f, 56f, 75f)
        val laserSizes = listOf(6f, 10f, 14f, 20f, 28f, 38f)

        fun isLaser() = targetCanvas.toolState.toolType == ToolType.LASER_PEN

        fun updateColorDotUI() {
            val color = if (isLaser()) targetCanvas.toolState.laserColor else targetCanvas.toolState.highlighterColor
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke((1.5f * dm.density).toInt(), Color.parseColor("#94A3B8"))
            }
            viewColorDot.background = bg
        }

        fun updateDotUI(selectedIdx: Int) {
            val sizes = if (isLaser()) laserSizes else hlSizes
            val thickness = sizes[selectedIdx.coerceIn(0, sizes.size - 1)]
            if (isLaser()) {
                targetCanvas.toolState.laserWidth = thickness
            } else {
                targetCanvas.toolState.highlighterWidth = thickness
            }
            syncUnifiedToolbarState(targetCanvas)

            val activeGreen = Color.parseColor("#22C55E")
            val activeGreenTint = Color.parseColor("#132B20")
            val inactiveRingColor = Color.parseColor("#2A3245")
            val inactiveRingFill = Color.parseColor("#181E2E")
            val inactiveDotColor = Color.parseColor("#E2E8F0")

            for (i in dotContainers.indices) {
                val isSelected = (i == selectedIdx)
                val ringBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (isSelected) {
                        setColor(activeGreenTint)
                        setStroke((1.5f * dm.density).toInt(), activeGreen)
                    } else {
                        setColor(inactiveRingFill)
                        setStroke((1f * dm.density).toInt(), inactiveRingColor)
                    }
                }
                dotRings[i].background = ringBg

                val innerBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSelected) activeGreen else inactiveDotColor)
                }
                dotInners[i].background = innerBg
            }
        }

        fun updateModeUI() {
            val laser = isLaser()
            val style = targetCanvas.toolState.highlighterStyle

            val activeGreen = Color.parseColor("#22C55E")
            val inactiveIcon = Color.parseColor("#94A3B8")
            val inactiveText = Color.parseColor("#CBD5E1")

            val selectedBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 8f * dm.density
                setColor(Color.parseColor("#132B20"))
                setStroke((1.5f * dm.density).toInt(), activeGreen)
            }

            fun unselectedBg() = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 8f * dm.density
                setColor(Color.TRANSPARENT)
            }

            val isSimpleSelected = !laser && style == PenStyle.NORMAL
            cardSimple.background = if (isSimpleSelected) selectedBg else unselectedBg()
            ivSimple.setColorFilter(if (isSimpleSelected) activeGreen else inactiveIcon)
            tvSimple.setTextColor(if (isSimpleSelected) activeGreen else inactiveText)
            tvSimple.setTypeface(null, if (isSimpleSelected) Typeface.BOLD else Typeface.NORMAL)

            val isWavySelected = !laser && style == PenStyle.WAVY
            cardWavy.background = if (isWavySelected) selectedBg else unselectedBg()
            ivWavy.setColorFilter(if (isWavySelected) activeGreen else inactiveIcon)
            tvWavy.setTextColor(if (isWavySelected) activeGreen else inactiveText)
            tvWavy.setTypeface(null, if (isWavySelected) Typeface.BOLD else Typeface.NORMAL)

            val isDottedSelected = !laser && style == PenStyle.DOTTED
            cardDotted.background = if (isDottedSelected) selectedBg else unselectedBg()
            ivDotted.setColorFilter(if (isDottedSelected) activeGreen else inactiveIcon)
            tvDotted.setTextColor(if (isDottedSelected) activeGreen else inactiveText)
            tvDotted.setTypeface(null, if (isDottedSelected) Typeface.BOLD else Typeface.NORMAL)

            cardLaser.background = if (laser) selectedBg else unselectedBg()
            ivLaser.setColorFilter(if (laser) activeGreen else inactiveIcon)
            tvLaser.setTextColor(if (laser) activeGreen else inactiveText)
            tvLaser.setTypeface(null, if (laser) Typeface.BOLD else Typeface.NORMAL)

            updateColorDotUI()

            val currentWidth = if (laser) targetCanvas.toolState.laserWidth else targetCanvas.toolState.highlighterWidth
            val sizes = if (laser) laserSizes else hlSizes
            val idx = sizes.indices.minByOrNull { kotlin.math.abs(sizes[it] - currentWidth) } ?: 2
            updateDotUI(idx)

            syncUnifiedToolbarState(targetCanvas)
        }

        // Initialize state
        updateModeUI()

        cardSimple.setOnClickListener {
            targetCanvas.toolState.toolType = ToolType.HIGHLIGHTER
            targetCanvas.toolState.highlighterStyle = PenStyle.NORMAL
            updateModeUI()
        }

        cardWavy.setOnClickListener {
            targetCanvas.toolState.toolType = ToolType.HIGHLIGHTER
            targetCanvas.toolState.highlighterStyle = PenStyle.WAVY
            updateModeUI()
        }

        cardDotted.setOnClickListener {
            targetCanvas.toolState.toolType = ToolType.HIGHLIGHTER
            targetCanvas.toolState.highlighterStyle = PenStyle.DOTTED
            updateModeUI()
        }

        cardLaser.setOnClickListener {
            targetCanvas.toolState.toolType = ToolType.LASER_PEN
            updateModeUI()
        }

        cardColor.setOnClickListener {
            val laser = isLaser()
            val currentColor = if (laser) targetCanvas.toolState.laserColor else targetCanvas.toolState.highlighterColor
            val title = if (laser) "Laser Color" else "Highlighter Color"
            val loc = IntArray(2)
            cardColor.getLocationOnScreen(loc)
            val anchorX = if (loc[0] > 0) loc[0] + cardColor.width / 2 else null
            highlighterCustomizerDialog?.dismiss()
            showCustomColorWheelDialog(currentColor, title, anchorX) { pickedColor ->
                if (laser) {
                    targetCanvas.toolState.laserColor = pickedColor
                } else {
                    targetCanvas.toolState.highlighterColor = pickedColor
                }
                updateColorDotUI()
            }
        }

        for (i in dotContainers.indices) {
            dotContainers[i].setOnClickListener {
                updateDotUI(i)
            }
        }

        dialog.show()
        com.techno.whiteboard.ui.UiScaleHelper.applyDialogRootZoom(dialog)
    }


    private var eraserCustomizerDialog: android.app.Dialog? = null

    private fun showEraserCustomizerDialog(targetCanvas: WhiteboardCanvasView) {
        eraserCustomizerDialog?.dismiss()
        val dialog = android.app.Dialog(this)
        eraserCustomizerDialog = dialog
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_eraser_customizer)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)

        val dm = resources.displayMetrics
        dialog.window?.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val wlp = dialog.window?.attributes
        wlp?.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        wlp?.y = (78 * dm.density * computeEffectiveToolbarScale()).toInt()
        wlp?.dimAmount = 0.15f
        dialog.window?.attributes = wlp

        // Modes
        val cardPixel = dialog.findViewById<View>(R.id.cardEraserPixel)
        val ivPixel = dialog.findViewById<ImageView>(R.id.ivEraserPixel)
        val tvPixel = dialog.findViewById<TextView>(R.id.tvEraserPixel)

        val cardElement = dialog.findViewById<View>(R.id.cardEraserElement)
        val ivElement = dialog.findViewById<ImageView>(R.id.ivEraserElement)
        val tvElement = dialog.findViewById<TextView>(R.id.tvEraserElement)

        val cardSelection = dialog.findViewById<View>(R.id.cardEraserSelection)
        val ivSelection = dialog.findViewById<ImageView>(R.id.ivEraserSelection)
        val tvSelection = dialog.findViewById<TextView>(R.id.tvEraserSelection)

        val btnClearAll = dialog.findViewById<View>(R.id.btnClearAllZoneStrokes)

        // 6 Size Dot Containers
        val dotContainers = listOf(
            dialog.findViewById<FrameLayout>(R.id.dotContainer1),
            dialog.findViewById<FrameLayout>(R.id.dotContainer2),
            dialog.findViewById<FrameLayout>(R.id.dotContainer3),
            dialog.findViewById<FrameLayout>(R.id.dotContainer4),
            dialog.findViewById<FrameLayout>(R.id.dotContainer5),
            dialog.findViewById<FrameLayout>(R.id.dotContainer6)
        )

        val dotRings = listOf(
            dialog.findViewById<View>(R.id.dotRing1),
            dialog.findViewById<View>(R.id.dotRing2),
            dialog.findViewById<View>(R.id.dotRing3),
            dialog.findViewById<View>(R.id.dotRing4),
            dialog.findViewById<View>(R.id.dotRing5),
            dialog.findViewById<View>(R.id.dotRing6)
        )

        val dotInners = listOf(
            dialog.findViewById<View>(R.id.dotInner1),
            dialog.findViewById<View>(R.id.dotInner2),
            dialog.findViewById<View>(R.id.dotInner3),
            dialog.findViewById<View>(R.id.dotInner4),
            dialog.findViewById<View>(R.id.dotInner5),
            dialog.findViewById<View>(R.id.dotInner6)
        )

        // Radii for XS, S, M, L, XL, XXL (12px to 105px)
        val dotRadii = listOf(12f, 20f, 32f, 48f, 72f, 105f)

        fun updateModeUI(mode: EraserMode) {
            targetCanvas.toolState.eraserMode = mode
            targetCanvas.toolState.toolType = ToolType.ERASER_STROKE
            syncUnifiedToolbarState(targetCanvas)

            val activeGreen = Color.parseColor("#22C55E")
            val inactiveIcon = Color.parseColor("#94A3B8")
            val inactiveText = Color.parseColor("#CBD5E1")

            val selectedBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 8f * dm.density
                setColor(Color.parseColor("#132B20"))
                setStroke((1.5f * dm.density).toInt(), activeGreen)
            }

            fun unselectedBg() = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 8f * dm.density
                setColor(Color.TRANSPARENT)
            }

            cardPixel.background = if (mode == EraserMode.PIXEL) selectedBg else unselectedBg()
            ivPixel.setColorFilter(if (mode == EraserMode.PIXEL) activeGreen else inactiveIcon)
            tvPixel.setTextColor(if (mode == EraserMode.PIXEL) activeGreen else inactiveText)
            tvPixel.setTypeface(null, if (mode == EraserMode.PIXEL) Typeface.BOLD else Typeface.NORMAL)

            cardElement.background = if (mode == EraserMode.ELEMENT) selectedBg else unselectedBg()
            ivElement.setColorFilter(if (mode == EraserMode.ELEMENT) activeGreen else inactiveIcon)
            tvElement.setTextColor(if (mode == EraserMode.ELEMENT) activeGreen else inactiveText)
            tvElement.setTypeface(null, if (mode == EraserMode.ELEMENT) Typeface.BOLD else Typeface.NORMAL)

            cardSelection.background = if (mode == EraserMode.SELECTION) selectedBg else unselectedBg()
            ivSelection.setColorFilter(if (mode == EraserMode.SELECTION) activeGreen else inactiveIcon)
            tvSelection.setTextColor(if (mode == EraserMode.SELECTION) activeGreen else inactiveText)
            tvSelection.setTypeface(null, if (mode == EraserMode.SELECTION) Typeface.BOLD else Typeface.NORMAL)
        }

        fun updateDotUI(selectedIdx: Int) {
            val radius = dotRadii[selectedIdx.coerceIn(0, dotRadii.size - 1)]
            targetCanvas.toolState.eraserRadius = radius
            targetCanvas.toolState.toolType = ToolType.ERASER_STROKE
            syncUnifiedToolbarState(targetCanvas)

            val activeGreen = Color.parseColor("#22C55E")
            val activeGreenTint = Color.parseColor("#132B20")
            val inactiveRingColor = Color.parseColor("#2A3245")
            val inactiveRingFill = Color.parseColor("#181E2E")
            val inactiveDotColor = Color.parseColor("#E2E8F0")

            for (i in dotContainers.indices) {
                val isSelected = (i == selectedIdx)
                val ringBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (isSelected) {
                        setColor(activeGreenTint)
                        setStroke((1.5f * dm.density).toInt(), activeGreen)
                    } else {
                        setColor(inactiveRingFill)
                        setStroke((1f * dm.density).toInt(), inactiveRingColor)
                    }
                }
                dotRings[i].background = ringBg

                val innerBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSelected) activeGreen else inactiveDotColor)
                }
                dotInners[i].background = innerBg
            }
        }

        // Initialize state
        updateModeUI(targetCanvas.toolState.eraserMode)
        val initialIdx = dotRadii.indices.minByOrNull { kotlin.math.abs(dotRadii[it] - targetCanvas.toolState.eraserRadius) } ?: 2
        updateDotUI(initialIdx)

        // Mode clicks
        cardPixel.setOnClickListener { updateModeUI(EraserMode.PIXEL) }
        cardElement.setOnClickListener { updateModeUI(EraserMode.ELEMENT) }
        cardSelection.setOnClickListener { updateModeUI(EraserMode.SELECTION) }

        // Size dot clicks
        for (i in dotContainers.indices) {
            dotContainers[i].setOnClickListener {
                updateDotUI(i)
            }
        }

        // Clear All
        btnClearAll.setOnClickListener {
            targetCanvas.clearCanvas()
            dialog.dismiss()
        }

        dialog.show()
        com.techno.whiteboard.ui.UiScaleHelper.applyDialogRootZoom(dialog)
    }

    private var shapeCustomizerDialog: android.app.Dialog? = null

    private fun showShapeCustomizerDialog(targetCanvas: WhiteboardCanvasView) {
        shapeCustomizerDialog?.dismiss()
        val dialog = android.app.Dialog(this)
        shapeCustomizerDialog = dialog
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_shapes_customizer)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)

        val dm = resources.displayMetrics
        dialog.window?.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val wlp = dialog.window?.attributes
        wlp?.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        wlp?.y = (78 * dm.density * computeEffectiveToolbarScale()).toInt()
        wlp?.dimAmount = 0.15f
        dialog.window?.attributes = wlp

        val activeGreen = Color.parseColor("#22C55E")
        val activeGreenTint = Color.parseColor("#132B20")
        val inactiveIcon = Color.parseColor("#94A3B8")
        val inactiveText = Color.parseColor("#CBD5E1")

        fun selectedBg() = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 8f * dm.density
            setColor(activeGreenTint)
            setStroke((1.5f * dm.density).toInt(), activeGreen)
        }

        fun unselectedBg() = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 8f * dm.density
            setColor(Color.TRANSPARENT)
        }

        // Category tabs (Frequently used, 2D, Lines, 3D, Math)
        val tabFrequent = dialog.findViewById<View>(R.id.tabShapeFrequent)
        val tvTabFrequent = dialog.findViewById<TextView>(R.id.tvTabShapeFrequent)
        val tab2D = dialog.findViewById<View>(R.id.tabShape2D)
        val tvTab2D = dialog.findViewById<TextView>(R.id.tvTabShape2D)
        val tabLines = dialog.findViewById<View>(R.id.tabShapeLines)
        val tvTabLines = dialog.findViewById<TextView>(R.id.tvTabShapeLines)
        val tab3D = dialog.findViewById<View>(R.id.tabShape3D)
        val tvTab3D = dialog.findViewById<TextView>(R.id.tvTabShape3D)
        val tabMath = dialog.findViewById<View>(R.id.tabShapeMath)
        val tvTabMath = dialog.findViewById<TextView>(R.id.tvTabShapeMath)

        val etShapeSearch = dialog.findViewById<EditText>(R.id.etShapeSearch)
        val rvShapeCatalogGrid = dialog.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvShapeCatalogGrid)
        rvShapeCatalogGrid.layoutManager = androidx.recyclerview.widget.GridLayoutManager(this, 5)

        var activeCategory = com.techno.whiteboard.shapes.ShapeCategory.FREQUENT
        var selectedItemId = com.techno.whiteboard.shapes.ShapeCatalog.allShapes
            .firstOrNull {
                val cid = targetCanvas.toolState.customShapeId
                if (cid != null) it.customShapeId == cid
                else (it.customShapeId == null && it.shapeType == targetCanvas.toolState.shapeType)
            }?.id
            ?: targetCanvas.toolState.shapeType.name

        lateinit var shapeAdapter: com.techno.whiteboard.shapes.ShapePickerAdapter
        fun refreshShapeGrid() {
            val q = etShapeSearch.text?.toString()?.trim()?.lowercase() ?: ""
            val list = if (q.isNotEmpty()) {
                com.techno.whiteboard.shapes.ShapeCatalog.allShapes.filter {
                    it.label.lowercase().contains(q) || it.id.lowercase().contains(q)
                }
            } else {
                com.techno.whiteboard.shapes.ShapeCatalog.getShapesForCategory(this, activeCategory)
            }
            shapeAdapter.submitList(list, selectedItemId)
        }

        shapeAdapter = com.techno.whiteboard.shapes.ShapePickerAdapter(
            items = emptyList(),
            selectedId = selectedItemId
        ) { item ->
            selectedItemId = item.id
            com.techno.whiteboard.shapes.ShapeCatalog.recordShapeUsed(this, item.id)
            targetCanvas.toolState.shapeType = item.shapeType
            targetCanvas.toolState.customShapeId = item.customShapeId
            targetCanvas.toolState.toolType = ToolType.SHAPE
            syncUnifiedToolbarState(targetCanvas)
            splitBoardContainer.updateAllZoneToolbarStates()
            if (activeCategory == com.techno.whiteboard.shapes.ShapeCategory.FREQUENT) {
                refreshShapeGrid()
            }
        }
        rvShapeCatalogGrid.adapter = shapeAdapter

        fun selectCategory(cat: com.techno.whiteboard.shapes.ShapeCategory) {
            activeCategory = cat
            val tabs = listOf(
                Triple(tabFrequent, tvTabFrequent, com.techno.whiteboard.shapes.ShapeCategory.FREQUENT),
                Triple(tab2D, tvTab2D, com.techno.whiteboard.shapes.ShapeCategory.TWO_D),
                Triple(tabLines, tvTabLines, com.techno.whiteboard.shapes.ShapeCategory.LINES),
                Triple(tab3D, tvTab3D, com.techno.whiteboard.shapes.ShapeCategory.THREE_D),
                Triple(tabMath, tvTabMath, com.techno.whiteboard.shapes.ShapeCategory.MATH)
            )
            for ((tabView, tv, tabCat) in tabs) {
                val isSel = (tabCat == cat)
                tabView.background = if (isSel) selectedBg() else unselectedBg()
                tv.setTextColor(if (isSel) activeGreen else inactiveIcon)
                tv.setTypeface(null, if (isSel) Typeface.BOLD else Typeface.NORMAL)
            }
            refreshShapeGrid()
        }

        tabFrequent.setOnClickListener { selectCategory(com.techno.whiteboard.shapes.ShapeCategory.FREQUENT) }
        tab2D.setOnClickListener { selectCategory(com.techno.whiteboard.shapes.ShapeCategory.TWO_D) }
        tabLines.setOnClickListener { selectCategory(com.techno.whiteboard.shapes.ShapeCategory.LINES) }
        tab3D.setOnClickListener { selectCategory(com.techno.whiteboard.shapes.ShapeCategory.THREE_D) }
        tabMath.setOnClickListener { selectCategory(com.techno.whiteboard.shapes.ShapeCategory.MATH) }

        etShapeSearch.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) {
                refreshShapeGrid()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        })

        // Fill Mode Toggle
        val cardFillOutline = dialog.findViewById<View>(R.id.cardFillOutline)
        val ivFillOutline = dialog.findViewById<ImageView>(R.id.ivFillOutline)
        val tvFillOutline = dialog.findViewById<TextView>(R.id.tvFillOutline)

        val cardFillSolid = dialog.findViewById<View>(R.id.cardFillSolid)
        val ivFillSolid = dialog.findViewById<ImageView>(R.id.ivFillSolid)
        val tvFillSolid = dialog.findViewById<TextView>(R.id.tvFillSolid)

        fun updateFillModeUI(isFilled: Boolean) {
            targetCanvas.toolState.shapeFilled = isFilled
            cardFillOutline.background = if (!isFilled) selectedBg() else unselectedBg()
            ivFillOutline.setColorFilter(if (!isFilled) activeGreen else inactiveIcon)
            tvFillOutline.setTextColor(if (!isFilled) activeGreen else inactiveText)
            tvFillOutline.setTypeface(null, if (!isFilled) Typeface.BOLD else Typeface.NORMAL)

            cardFillSolid.background = if (isFilled) selectedBg() else unselectedBg()
            ivFillSolid.setColorFilter(if (isFilled) activeGreen else inactiveIcon)
            tvFillSolid.setTextColor(if (isFilled) activeGreen else inactiveText)
            tvFillSolid.setTypeface(null, if (isFilled) Typeface.BOLD else Typeface.NORMAL)
        }

        cardFillOutline.setOnClickListener { updateFillModeUI(false) }
        cardFillSolid.setOnClickListener { updateFillModeUI(true) }

        // Stroke Width Dots
        val dotContainers = listOf(
            dialog.findViewById<FrameLayout>(R.id.dotContainer1),
            dialog.findViewById<FrameLayout>(R.id.dotContainer2),
            dialog.findViewById<FrameLayout>(R.id.dotContainer3),
            dialog.findViewById<FrameLayout>(R.id.dotContainer4),
            dialog.findViewById<FrameLayout>(R.id.dotContainer5),
            dialog.findViewById<FrameLayout>(R.id.dotContainer6)
        )

        val dotRings = listOf(
            dialog.findViewById<View>(R.id.dotRing1),
            dialog.findViewById<View>(R.id.dotRing2),
            dialog.findViewById<View>(R.id.dotRing3),
            dialog.findViewById<View>(R.id.dotRing4),
            dialog.findViewById<View>(R.id.dotRing5),
            dialog.findViewById<View>(R.id.dotRing6)
        )

        val dotInners = listOf(
            dialog.findViewById<View>(R.id.dotInner1),
            dialog.findViewById<View>(R.id.dotInner2),
            dialog.findViewById<View>(R.id.dotInner3),
            dialog.findViewById<View>(R.id.dotInner4),
            dialog.findViewById<View>(R.id.dotInner5),
            dialog.findViewById<View>(R.id.dotInner6)
        )

        val shapeSizes = listOf(4f, 8f, 14f, 20f, 28f, 38f)

        fun updateDotUI(selectedIdx: Int) {
            val thickness = shapeSizes[selectedIdx.coerceIn(0, shapeSizes.size - 1)]
            targetCanvas.toolState.strokeWidth = thickness
            targetCanvas.toolState.toolType = ToolType.SHAPE

            val inactiveRingColor = Color.parseColor("#2A3245")
            val inactiveRingFill = Color.parseColor("#181E2E")
            val inactiveDotColor = Color.parseColor("#E2E8F0")

            for (i in dotContainers.indices) {
                val isSelected = (i == selectedIdx)
                val ringBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (isSelected) {
                        setColor(activeGreenTint)
                        setStroke((1.5f * dm.density).toInt(), activeGreen)
                    } else {
                        setColor(inactiveRingFill)
                        setStroke((1f * dm.density).toInt(), inactiveRingColor)
                    }
                }
                dotRings[i].background = ringBg

                val innerBg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSelected) activeGreen else inactiveDotColor)
                }
                dotInners[i].background = innerBg
            }
        }

        for (i in dotContainers.indices) {
            dotContainers[i].setOnClickListener {
                updateDotUI(i)
            }
        }

        // Initialize state
        var initialShape = targetCanvas.toolState.shapeType
        if (initialShape == ShapeType.NONE) {
            initialShape = ShapeType.RECTANGLE
            targetCanvas.toolState.shapeType = initialShape
        }
        selectedItemId = com.techno.whiteboard.shapes.ShapeCatalog.allShapes
            .firstOrNull { it.shapeType == initialShape }?.id ?: initialShape.name
        selectCategory(com.techno.whiteboard.shapes.ShapeCategory.FREQUENT)
        updateFillModeUI(targetCanvas.toolState.shapeFilled)

        // Find closest size index
        val currentW = targetCanvas.toolState.strokeWidth
        val closestIdx = shapeSizes.indices.minByOrNull { kotlin.math.abs(shapeSizes[it] - currentW) } ?: 1
        updateDotUI(closestIdx)

        dialog.show()
        com.techno.whiteboard.ui.UiScaleHelper.applyDialogRootZoom(dialog)
    }





    private fun togglePanZoom(target: WhiteboardCanvasView) {
        if (target.toolState.toolType == ToolType.PAN_ZOOM) {
            target.toolState.toolType = ToolType.PEN
        } else {
            target.toolState.toolType = ToolType.PAN_ZOOM
        }
        syncUnifiedToolbarState(target)
    }

    private fun setupTooltips() {
        // Full Top Toolbar
        TooltipHelper.setupTooltip(findViewById(R.id.btnGlobalSplit), "Split Screen Mode", "Split whiteboard into 1, 2, 3, or 4 independent writing zones.")
        TooltipHelper.setupTooltip(findViewById(R.id.btnGlobalTemplates), "Background Templates", "Change board background: Plain White, Blackboard, Math Grid, etc.")
        TooltipHelper.setupTooltip(findViewById(R.id.btnGlobalBrowser), "Floating Web Browser", "Open an in-app browser window for websites and screenshots.")
        TooltipHelper.setupTooltip(findViewById(R.id.btnGlobalTimer), "Timer & Stopwatch", "Open draggable floating timer with stopwatch & countdown modes.")
        androidx.appcompat.widget.TooltipCompat.setTooltipText(findViewById(R.id.btnGlobalScoreboard), "Scoreboard: Tap to toggle Per-Zone scoreboards. Hold for menu.")
        TooltipHelper.setupTooltip(findViewById(R.id.btnGlobalPdf), "Import Document", "Import PDF, Word (.docx), Excel (.xlsx/.csv), or PowerPoint (.pptx).")
        TooltipHelper.setupTooltip(findViewById(R.id.btnGlobalExport), "Export Whiteboard", "Save board as PNG image to device storage.")

        // Split Top Toolbar
        TooltipHelper.setupTooltip(btnSplitModeSelect, "Split Mode Selector", "Switch split screen layout (Full Canvas, 2-Way, 3-Way, 4-Way).")
        TooltipHelper.setupTooltip(btnSplitBrowserMenu, "Multi-Zone Floating Browser", "Launch separate floating browsers for Zone 1, Zone 2, etc.")
        TooltipHelper.setupTooltip(btnSplitToolbarsToggle, "Toolbars Mode", "Switch between 1 Unified bottom toolbar vs Separate per-zone toolbars.")
        TooltipHelper.setupTooltip(btnSplitActiveZoneToggle, "Active Zone", "Select which split zone is active.")
        TooltipHelper.setupTooltip(btnSplitTemplates, "Background Templates", "Change board background for all split zones.")
        TooltipHelper.setupTooltip(findViewById(R.id.btnSplitTimer), "Timer & Stopwatch", "Open draggable floating timer with stopwatch & countdown modes.")
        TooltipHelper.setupTooltip(findViewById(R.id.btnSplitScoreboard), "Scoreboard", "Open Unified or Per-Zone scoreboard menu.")
        TooltipHelper.setupTooltip(btnSplitClearAll, "Clear Canvas", "Clear active zone or clear all split zones.")
        TooltipHelper.setupTooltip(btnSplitExitToFull, "Exit Split Screen", "Return directly to single full-screen canvas.")

        // Unified Bottom Toolbar
        androidx.appcompat.widget.TooltipCompat.setTooltipText(btnUnifiedPen, "Pen Tool (Tap to select, tap again or hold for styles & sizes)")
        androidx.appcompat.widget.TooltipCompat.setTooltipText(viewUnifiedColorDot, "Color Palette & Wheel (Tap to pick quick color or custom wheel)")
        androidx.appcompat.widget.TooltipCompat.setTooltipText(btnUnifiedHighlighter, "Highlighter & Laser (Tap to select, tap again or hold for modes & sizes)")
        androidx.appcompat.widget.TooltipCompat.setTooltipText(btnUnifiedEraser, "Eraser Tool (Tap to select, tap again or hold for options)")
        TooltipHelper.setupTooltip(btnUnifiedShapes, "Geometric Shapes", "Draw lines, arrows, rectangles, circles, triangles, axes.")
        androidx.appcompat.widget.TooltipCompat.setTooltipText(btnUnifiedHand, "Hand & Selection (Tap to switch, hold for Hand / Lasso Select)")
        TooltipHelper.setupTooltip(btnUnifiedElements, "Elements", "3D Objects, Excalidraw libraries, and educational icons.")
        TooltipHelper.setupTooltip(btnUnifiedUndo, "Undo", "Revert last action in active zone.")
        TooltipHelper.setupTooltip(btnUnifiedRedo, "Redo", "Restore reverted action in active zone.")
        TooltipHelper.setupTooltip(btnUnifiedToolbarsToggle, "Toggle Toolbars", "Turn ON/OFF separate bottom toolbars for each split zone.")

        // Bottom Right Zoom Controls
        TooltipHelper.setupTooltip(btnZoomCollapse, "Hide Zoom Bar", "Drag to move anywhere. Swipe left or tap to minimize.")
        TooltipHelper.setupTooltip(btnZoomOut, "Zoom Out", "Zoom out whiteboard canvas (-20%).")
        TooltipHelper.setupTooltip(tvZoomPercent, "Zoom Presets", "Current zoom level. Tap to select presets or fit content.")
        TooltipHelper.setupTooltip(btnZoomIn, "Zoom In", "Zoom in whiteboard canvas (+20%).")
        TooltipHelper.setupTooltip(btnZoomReset, "Reset View", "Reset zoom back to 100% and center canvas.")
        TooltipHelper.setupTooltip(btnZoomExpand, "Zoom Controls", "Tap to open full zoom controls, or drag anywhere.")
    }

    private fun openElementsDialog(targetCanvas: WhiteboardCanvasView, startWithIcons: Boolean = false) {
        activeElementsDialog = ElementsDialog(
            context = this,
            onElementSelected = { bmp ->
                val adapted = SvgRasterizer.adaptBitmapForCanvasBackground(
                    bmp,
                    SvgRasterizer.isColorDark(targetCanvas.canvasBackgroundColor)
                )
                targetCanvas.addImageAtCenter(adapted)
            },
            onRequestImportLibrary = {
                importLibraryLauncher.launch("*/*")
            },
            onRequestImport3D = {
                import3DLauncher.launch("*/*")
            },
            onRequestSketchfab = {
                openSketchfab3DDialog()
            },
            onRequestOnlineExcalidraw = {
                openOnlineAssetsDialog(OnlineAssetMode.EXCALIDRAW_PACKS)
            },
            onInteractive3DSelected = { modelId ->
                val item = SketchfabModelItem(
                    uid = modelId,
                    name = modelId.replaceFirstChar { it.uppercase() },
                    thumbUrl = "",
                    isLocal = true,
                    localModelId = modelId
                )
                addInteractive3DModelToCanvas(item)
            },
            initialTabIsIcons = startWithIcons
        )
        activeElementsDialog?.setOnDismissListener {
            activeElementsDialog = null
        }
        activeElementsDialog?.show()
    }

    fun addInteractive3DModelToCanvas(item: SketchfabModelItem) {
        flFloating3DContainer.bringToFront()
        val floating3D = Floating3DModelView(this)
        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        )

        val dm = resources.displayMetrics
        val offsetX = (dm.widthPixels * 0.12f).toInt()
        val offsetY = (dm.heightPixels * 0.12f).toInt()
        floating3D.translationX = offsetX.toFloat()
        floating3D.translationY = offsetY.toFloat()

        floating3D.onCloseListener = {
            flFloating3DContainer.removeView(floating3D)
            active3DModels.remove(floating3D)
        }

        active3DModels.add(floating3D)
        flFloating3DContainer.addView(floating3D, lp)
        floating3D.bringToFront()

        if (item.isLocal) {
            floating3D.loadLocal3DModel(item.localModelId)
        } else {
            floating3D.loadSketchfabModel(item.uid)
        }

    }

    private fun openSketchfab3DDialog() {
        if (activeSketchfabDialog?.isShowing == true) {
            activeSketchfabDialog?.dismiss()
        }
        activeSketchfabDialog = Sketchfab3DDialog(this) { item ->
            addInteractive3DModelToCanvas(item)
        }
        activeSketchfabDialog?.show()
    }

    private fun openOnlineAssetsDialog(mode: OnlineAssetMode) {
        if (activeOnlineAssetsDialog?.isShowing == true) {
            activeOnlineAssetsDialog?.dismiss()
        }
        activeOnlineAssetsDialog = OnlineAssetsSearchDialog(
            context = this,
            initialMode = mode,
            isDarkCanvasProvider = {
                val canvas = splitBoardContainer.getActiveCanvas()
                SvgRasterizer.isColorDark(canvas.canvasBackgroundColor)
            },
            onInsertBitmap = { bmp, title ->
                splitBoardContainer.getActiveCanvas().addImageAtCenter(bmp)
            },
            onPackImported = { _ ->
                activeElementsDialog?.refreshIconsData()
            }
        )
        activeOnlineAssetsDialog?.show()
    }

    private fun showElementsOptionPicker() {
        val popupView = layoutInflater.inflate(R.layout.popup_elements_picker, null)
        val dm = resources.displayMetrics
        val popupWidth = (175 * dm.density).toInt()
        val popup = PopupWindow(
            popupView,
            popupWidth,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        )
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        popup.elevation = 20f

        popupView.findViewById<View>(R.id.opt3DModels).setOnClickListener {
            popup.dismiss()
            openSketchfab3DDialog()
        }

        popupView.findViewById<View>(R.id.optSvgIcons).setOnClickListener {
            popup.dismiss()
            openOnlineAssetsDialog(OnlineAssetMode.SVG_ICONS)
        }

        val location = IntArray(2)
        btnUnifiedElements.getLocationOnScreen(location)
        popupView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val x = location[0] + (btnUnifiedElements.width - popupWidth) / 2
        val y = location[1] - popupView.measuredHeight - 12
        popup.showAtLocation(btnUnifiedElements, Gravity.NO_GRAVITY, x.coerceAtLeast(16), y)
    }

    private fun showHandToolsPopup(anchor: View, targetCanvas: WhiteboardCanvasView = splitBoardContainer.getActiveCanvas()) {
        val popupView = layoutInflater.inflate(R.layout.popup_hand_tools, null)
        val dm = resources.displayMetrics
        val popupWidth = (270 * dm.density).toInt()
        val popup = PopupWindow(
            popupView,
            popupWidth,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            elevation = 20f
            isOutsideTouchable = true
        }

        val isLasso = targetCanvas.toolState.toolType == ToolType.LASSO_SELECT || (targetCanvas.toolState.toolType != ToolType.PAN_ZOOM && currentHandToolType == ToolType.LASSO_SELECT)
        val ivCheckHandPan = popupView.findViewById<ImageView>(R.id.ivCheckHandPan)
        val ivCheckLassoSelect = popupView.findViewById<ImageView>(R.id.ivCheckLassoSelect)

        ivCheckHandPan.visibility = if (!isLasso) View.VISIBLE else View.GONE
        ivCheckLassoSelect.visibility = if (isLasso) View.VISIBLE else View.GONE

        popupView.findViewById<View>(R.id.optHandPan).setOnClickListener {
            popup.dismiss()
            currentHandToolType = ToolType.PAN_ZOOM
            btnUnifiedHand.setImageResource(R.drawable.ic_hand)
            targetCanvas.toolState.toolType = ToolType.PAN_ZOOM
            targetCanvas.clearSelection()
            syncUnifiedToolbarState(targetCanvas)
        }

        popupView.findViewById<View>(R.id.optLassoSelect).setOnClickListener {
            popup.dismiss()
            currentHandToolType = ToolType.LASSO_SELECT
            btnUnifiedHand.setImageResource(R.drawable.ic_lasso)
            targetCanvas.toolState.toolType = ToolType.LASSO_SELECT
            syncUnifiedToolbarState(targetCanvas)
        }

        val location = IntArray(2)
        anchor.getLocationOnScreen(location)
        popupView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val x = location[0] + (anchor.width - popupWidth) / 2
        val y = location[1] - popupView.measuredHeight - 12
        popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x.coerceAtLeast(16), y)
    }

    private fun openImageSearchDialog(targetCanvas: WhiteboardCanvasView) {
        val dialog = ImageSearchDialog(this) { bitmap ->
            targetCanvas.addImageAtCenter(bitmap)
        }
        dialog.show()
    }




    private fun handleSelectedDocument(uri: Uri) {
        lifecycleScope.launch {
            val session = com.techno.whiteboard.pdf.DocumentImportParser.openDocument(this@MainActivity, uri)
            if (session == null || session.pageCount <= 0) {
                return@launch
            }
            val dialog = com.techno.whiteboard.pdf.ImportPagesDialog(
                context = this@MainActivity,
                session = session,
                onImportPages = { bitmaps, arrangeMode ->
                    splitBoardContainer.getActiveCanvas().addImportedDocumentPages(bitmaps, arrangeMode)
                },
                onOpenPdfReader = if (session.format == com.techno.whiteboard.pdf.DocumentFormat.PDF) {
                    {
                        session.close()
                        loadPdfDocument(uri)
                    }
                } else null
            )
            dialog.show()
        }
    }

    private fun loadPdfDocument(uri: Uri) {
        pdfRenderJob?.cancel()
        lifecycleScope.launch {
            val success = pdfHelper.openPdf(uri)
            if (success) {
                pdfPageAnnotations.clear()
                lastDisplayedPdfPageIndex = -1
                btnPdfLayoutToggle.text = "1P"
                btnPdfLayoutToggle.setTextColor(Color.parseColor("#E2E8F0"))

                val canvas = splitBoardContainer.getActiveCanvas()
                if (canvas.toolState.color == Color.WHITE) {
                    canvas.toolState.color = Color.parseColor("#0F172A")
                    didAutoSwitchPdfDarkInk = true
                    syncUnifiedToolbarState(canvas)
                } else {
                    didAutoSwitchPdfDarkInk = false
                }

                llPdfControls.visibility = View.VISIBLE
                applyToolbarScale(toolbarScale)
                updatePdfDisplay(fitToScreen = true)
            } else {
            }
        }
    }

    private fun updatePdfDisplay(fitToScreen: Boolean = true) {
        val targetPage = pdfHelper.currentPageIndex
        val canvas = splitBoardContainer.getActiveCanvas()

        // Preserve ink annotations per PDF page before switching
        if (lastDisplayedPdfPageIndex >= 0 && lastDisplayedPdfPageIndex != targetPage) {
            val savedForOld = canvas.replaceAllStrokesForPageSwitch(pdfPageAnnotations[targetPage].orEmpty())
            pdfPageAnnotations[lastDisplayedPdfPageIndex] = savedForOld
        }
        lastDisplayedPdfPageIndex = targetPage

        tvPdfPageIndicator.text = "${pdfHelper.getPageIndicatorText()} ▾"
        val hasPrev = pdfHelper.hasPreviousPage()
        val hasNext = pdfHelper.hasNextPage()
        btnPdfPrev.isEnabled = hasPrev
        btnPdfPrev.alpha = if (hasPrev) 1.0f else 0.35f
        btnPdfNext.isEnabled = hasNext
        btnPdfNext.alpha = if (hasNext) 1.0f else 0.35f

        pdfRenderJob?.cancel()
        pdfRenderJob = lifecycleScope.launch {
            val targetWidth = if (pdfHelper.isTwoPageMode) 2200 else 1600
            val bmp = pdfHelper.renderCurrentPage(targetWidth)
            if (bmp != null && pdfHelper.currentPageIndex == targetPage) {
                canvas.pdfBitmap = bmp
                if (fitToScreen) {
                    canvas.fitPdfToScreen()
                } else {
                    canvas.invalidate()
                }
            }
        }
    }

    private fun showPdfGoToPageDialog() {
        val total = pdfHelper.pageCount
        if (total <= 0) return
        showStyledNumberInputDialog(
            title = "Go to Page",
            subtitle = "Enter page number (1 - $total)",
            initialValue = (pdfHelper.currentPageIndex + 1).toString(),
            hintText = "1 - $total",
            confirmLabel = "Go",
            minVal = 1,
            maxVal = total,
            onConfirmed = { num ->
                if (pdfHelper.jumpToPage(num)) {
                    updatePdfDisplay(fitToScreen = false)
                }
            }
        )
    }

    private fun saveWhiteboardImage(scale: Float = 1f) {
        val bitmap = splitBoardContainer.getActiveCanvas().exportToBitmap(scale = scale)
        val suffix = if (scale > 1.1f) "_HD" else ""
        val filename = "Whiteboard${suffix}_${System.currentTimeMillis()}.png"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/TechnoWhiteboard")
            }
        }

        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            val stream: OutputStream? = contentResolver.openOutputStream(uri)
            stream?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        } else {
        }
    }

    private fun showShapePackDownloadDialog(
        onSuccess: () -> Unit,
        onCancelOrFail: () -> Unit
    ) {
        val dm = resources.displayMetrics
        val dialog = android.app.Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * dm.density).toInt()
            setPadding(p, p, p, p)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#0F172A"))
                cornerRadius = 14f * dm.density
                setStroke((1 * dm.density).toInt(), Color.parseColor("#334155"))
            }
        }

        val title = TextView(this).apply {
            text = "Shape Recognition Pack"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }
        val subtitle = TextView(this).apply {
            text = "Download the 100-shape auto-recognition & correction bundle:"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, (6 * dm.density).toInt(), 0, (8 * dm.density).toInt())
        }
        val previewScroll = android.widget.ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (150 * dm.density).toInt()
            )
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = 10f * dm.density
                setStroke((1 * dm.density).toInt(), Color.parseColor("#334155"))
            }
            val sp = (10 * dm.density).toInt()
            setPadding(sp, sp, sp, sp)
        }
        val previewList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        com.techno.whiteboard.shapes.ShapePackManager.getPackPreviewSummary().forEach { (catTitle, sampleText) ->
            previewList.addView(TextView(this).apply {
                text = catTitle
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#38BDF8"))
                setPadding(0, (4 * dm.density).toInt(), 0, (1 * dm.density).toInt())
            })
            previewList.addView(TextView(this).apply {
                text = sampleText
                textSize = 10.5f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, 0, 0, (5 * dm.density).toInt())
            })
        }
        previewScroll.addView(previewList)
        val progressBar = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
            progressTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#38BDF8"))
        }
        val statusText = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#38BDF8"))
            visibility = View.GONE
            setPadding(0, (4 * dm.density).toInt(), 0, (10 * dm.density).toInt())
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, (6 * dm.density).toInt(), 0, 0)
        }
        val btnCancel = TextView(this).apply {
            text = "Cancel"
            textSize = 12.5f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding((12 * dm.density).toInt(), (8 * dm.density).toInt(), (12 * dm.density).toInt(), (8 * dm.density).toInt())
            setOnClickListener {
                dialog.dismiss()
                onCancelOrFail()
            }
        }
        val btnDownload = TextView(this).apply {
            text = "Download Pack"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding((14 * dm.density).toInt(), (8 * dm.density).toInt(), (14 * dm.density).toInt(), (8 * dm.density).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#0284C7"))
                cornerRadius = 8f * dm.density
            }
        }

        btnDownload.setOnClickListener {
            btnDownload.isEnabled = false
            btnDownload.alpha = 0.5f
            btnCancel.visibility = View.GONE
            progressBar.visibility = View.VISIBLE
            statusText.visibility = View.VISIBLE
            statusText.text = "Downloading shape bundle..."

            lifecycleScope.launch {
                val result = com.techno.whiteboard.shapes.ShapePackManager.downloadPack(this@MainActivity) { pct ->
                    progressBar.progress = pct
                    statusText.text = "Downloading... $pct%"
                }
                if (result.isSuccess) {
                    dialog.dismiss()
                    onSuccess()
                } else {
                    statusText.setTextColor(Color.parseColor("#EF4444"))
                    statusText.text = "Download failed: ${result.exceptionOrNull()?.message ?: "Check internet"}"
                    btnCancel.visibility = View.VISIBLE
                    btnCancel.text = "Close"
                    btnDownload.isEnabled = true
                    btnDownload.alpha = 1f
                    btnDownload.text = "Retry"
                }
            }
        }

        btnRow.addView(btnCancel)
        btnRow.addView(btnDownload)
        card.addView(title)
        card.addView(subtitle)
        card.addView(previewScroll)
        card.addView(progressBar)
        card.addView(statusText)
        card.addView(btnRow)

        dialog.setContentView(card)
        dialog.window?.setLayout((340 * dm.density).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
        com.techno.whiteboard.ui.UiScaleHelper.applyDialogRootZoom(dialog)
        dialog.show()
    }

    private fun showRecognizedShapesDialog(onPackDownloaded: (() -> Unit)? = null) {
        val dm = resources.displayMetrics
        val dialog = android.app.Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * dm.density).toInt()
            setPadding(p, p, p, p)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#0F172A"))
                cornerRadius = 14f * dm.density
                setStroke((1 * dm.density).toInt(), Color.parseColor("#334155"))
            }
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val shapes = com.techno.whiteboard.shapes.ShapePackManager.getLoadedShapes(this)
        val title = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            text = if (shapes.isNotEmpty()) "Recognized Shapes (${shapes.size})" else "Recognized Shapes Pack"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }
        val btnClose = TextView(this).apply {
            text = "✕"
            textSize = 15f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding((8 * dm.density).toInt(), (4 * dm.density).toInt(), (4 * dm.density).toInt(), (4 * dm.density).toInt())
            setOnClickListener { dialog.dismiss() }
        }
        headerRow.addView(title)
        headerRow.addView(btnClose)
        card.addView(headerRow)

        val searchBox = EditText(this).apply {
            hint = "Filter shapes by name or category..."
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 12f
            val hp = (10 * dm.density).toInt()
            val vp = (7 * dm.density).toInt()
            setPadding(hp, vp, hp, vp)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = 8f * dm.density
                setStroke((1 * dm.density).toInt(), Color.parseColor("#334155"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (8 * dm.density).toInt()
                bottomMargin = (8 * dm.density).toInt()
            }
        }
        if (shapes.isNotEmpty()) {
            card.addView(searchBox)
        }

        val scrollView = android.widget.ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (260 * dm.density).toInt()
            )
        }
        val listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scrollView.addView(listContainer)

        fun renderList(query: String) {
            listContainer.removeAllViews()
            if (shapes.isEmpty()) {
                com.techno.whiteboard.shapes.ShapePackManager.getPackPreviewSummary().forEach { (catTitle, sampleText) ->
                    listContainer.addView(TextView(this).apply {
                        text = catTitle
                        textSize = 12f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(Color.parseColor("#38BDF8"))
                        setPadding(0, (6 * dm.density).toInt(), 0, (2 * dm.density).toInt())
                    })
                    listContainer.addView(TextView(this).apply {
                        text = sampleText
                        textSize = 11f
                        setTextColor(Color.parseColor("#CBD5E1"))
                    })
                }
                return
            }
            val q = query.trim().lowercase()
            val filtered = if (q.isEmpty()) shapes else shapes.filter {
                it.label.lowercase().contains(q) || it.category.lowercase().contains(q)
            }
            val grouped = filtered.groupBy { it.category }
            if (grouped.isEmpty()) {
                listContainer.addView(TextView(this).apply {
                    text = "No matching shapes"
                    textSize = 12f
                    setTextColor(Color.parseColor("#94A3B8"))
                    setPadding(0, (12 * dm.density).toInt(), 0, 0)
                })
                return
            }
            grouped.forEach { (cat, items) ->
                listContainer.addView(TextView(this).apply {
                    text = "$cat (${items.size})"
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor("#38BDF8"))
                    setPadding(0, (8 * dm.density).toInt(), 0, (3 * dm.density).toInt())
                })
                items.forEach { entry ->
                    val itemRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding((6 * dm.density).toInt(), (3 * dm.density).toInt(), (6 * dm.density).toInt(), (3 * dm.density).toInt())
                    }
                    val labelView = TextView(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        text = entry.label
                        textSize = 11.5f
                        setTextColor(Color.parseColor("#E2E8F0"))
                    }
                    val thumbView = com.techno.whiteboard.shapes.ShapeThumbnailView(this, entry.id).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            (28 * dm.density).toInt(),
                            (22 * dm.density).toInt()
                        )
                    }
                    itemRow.addView(labelView)
                    itemRow.addView(thumbView)
                    listContainer.addView(itemRow)
                }
            }
        }

        renderList("")
        searchBox.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) {
                renderList(s?.toString() ?: "")
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        })

        card.addView(scrollView)

        if (shapes.size < 100) {
            val btnDownloadNow = TextView(this).apply {
                text = if (shapes.isEmpty()) "Download Shape Pack (100 Shapes)" else "Update Pack to 100 Shapes"
                textSize = 12.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setPadding((14 * dm.density).toInt(), (9 * dm.density).toInt(), (14 * dm.density).toInt(), (9 * dm.density).toInt())
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.parseColor("#0284C7"))
                    cornerRadius = 8f * dm.density
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = (10 * dm.density).toInt() }
                setOnClickListener {
                    dialog.dismiss()
                    showShapePackDownloadDialog(
                        onSuccess = { onPackDownloaded?.invoke() },
                        onCancelOrFail = {}
                    )
                }
            }
            card.addView(btnDownloadNow)
        }

        dialog.setContentView(card)
        dialog.window?.setLayout((350 * dm.density).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
        com.techno.whiteboard.ui.UiScaleHelper.applyDialogRootZoom(dialog)
        dialog.show()
    }

    override fun onDestroy() {
        super.onDestroy()
        pdfHelper.close()
        for (m in active3DModels) {
            m.destroy()
            flFloating3DContainer.removeView(m)
        }
        active3DModels.clear()
        if (activeSketchfabDialog?.isShowing == true) {
            activeSketchfabDialog?.dismiss()
            activeSketchfabDialog = null
        }
        if (activeOnlineAssetsDialog?.isShowing == true) {
            activeOnlineAssetsDialog?.dismiss()
            activeOnlineAssetsDialog = null
        }
        for (b in activeBrowsers) {
            flFloatingBrowserContainer.removeView(b)
        }
        activeBrowsers.clear()
        if (activeTimerView != null) {
            flFloatingTimerContainer.removeView(activeTimerView)
            activeTimerView = null
        }
    }

    companion object {
        const val PREFS_NAME = "techno_whiteboard_prefs"
        const val KEY_BG_COLOR = "canvas_bg_color"
        const val KEY_PATTERN_TYPE = "canvas_pattern_type"
        const val KEY_THEME_MODE = "app_theme_mode"
        const val KEY_DEFAULT_DARK_BG_STYLE = "default_dark_bg_style"
        const val KEY_DEFAULT_LIGHT_BG_STYLE = "default_light_bg_style"
        const val KEY_DEFAULT_PEN_STYLE = "default_pen_style"
        const val KEY_DEFAULT_PEN_SIZE = "default_pen_size"
        const val KEY_DEFAULT_PEN_COLOR = "default_pen_color"
        const val KEY_DEFAULT_HL_STYLE = "default_hl_style"
        const val KEY_DEFAULT_HL_IS_LASER = "default_hl_is_laser"
        const val KEY_DEFAULT_HL_SIZE = "default_hl_size"
        const val KEY_DEFAULT_HL_COLOR = "default_hl_color"
        const val KEY_DEFAULT_ERASER_MODE = "default_eraser_mode"
        const val KEY_DEFAULT_ERASER_SIZE = "default_eraser_size"
        const val KEY_SMARTBOARD_DUAL_TIP = "smartboard_dual_tip_enabled"
        const val KEY_PALM_TO_ERASE = "palm_to_erase_enabled"
        const val KEY_STYLUS_CIRCLE_TO_SELECT = "stylus_circle_to_select_enabled"
        const val KEY_STYLUS_SCRIBBLE_TO_ERASE = "stylus_scribble_to_erase_enabled"
        const val KEY_STYLUS_TWO_FINGER_UNDO = "stylus_two_finger_undo_enabled"
        const val KEY_STYLUS_THREE_FINGER_GESTURES = "stylus_three_finger_gestures_enabled"
        const val KEY_STYLUS_SMOOTH_INK = "stylus_smooth_ink_enabled"
        const val KEY_RECOG_SHAPE_SNAP = "recog_shape_snap_enabled"
        const val KEY_RECOG_HANDWRITING_TO_TEXT = "recog_handwriting_to_text_enabled"
        const val KEY_RECOG_AUTO_CONVERT_TEXT = "recog_auto_convert_text_enabled"
        const val KEY_TOOLBAR_SCALE = "toolbar_scale_factor"
        const val KEY_SPLIT_TOP_TOOLBAR_SCALE = "split_top_toolbar_scale"
        const val KEY_SPLIT_TOP_TOOLBAR_ALIGN = "split_top_toolbar_align"
        const val KEY_SPLIT_TOP_DEFAULT_CENTER_V1 = "split_top_default_center_v1"
        const val KEY_TOP_TOOLBAR_SIDE = "top_toolbar_side"
        const val KEY_TOP_TOOLBAR_VALIGN = "top_toolbar_valign"
        const val KEY_TIMER_SCALE = "floating_timer_scale"
        const val KEY_BROWSER_DEFAULT_SCALE = "floating_browser_default_scale"
        const val KEY_BROWSER_DOUBLE_TAP_ZOOM = "floating_browser_double_tap_zoom"
        const val KEY_BROWSER_DEFAULT_DESKTOP_MODE = "floating_browser_default_desktop_mode"
        const val KEY_TIMER_ALERT_DURATION = "floating_timer_alert_duration"
        const val KEY_TIMER_DEFAULT_COUNTDOWN = "floating_timer_default_countdown"
        const val KEY_TIMER_DEFAULT_MODE = "floating_timer_default_mode"
        const val KEY_SHOW_TODAY_DATE = "show_today_date_corner"
        const val KEY_TODAY_DATE_FORMAT = "today_date_format"
        const val KEY_ANDY_ADMIN_PASSWORD = "andy_admin_password"
        const val KEY_SPLASH_ENABLED = "splash_screen_enabled"
        const val KEY_SPLASH_DURATION = "splash_screen_duration"
    }
}
