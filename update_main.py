import os

path = r'C:\Users\Badri\.gemini\antigravity\scratch\whiteboard-app\app\src\main\java\com\techno\whiteboard\MainActivity.kt'
with open(path, 'r', encoding='utf-8') as f:
    content = f.read()

# Add ColorStateList import if not present
if "import android.content.res.ColorStateList" not in content:
    idx = content.find("import android.graphics.Color")
    if idx != -1:
        content = content[:idx] + "import android.content.res.ColorStateList\n" + content[idx:]

start_marker = "    private fun getDarkBackgroundConfig(style: String): Pair<Int, PatternType> {"
end_marker = "    private fun showTemplateDialog() {"

start_idx = content.find(start_marker)
end_idx = content.find(end_marker)

if start_idx == -1 or end_idx == -1:
    print(f"Error: markers not found. start_idx={start_idx}, end_idx={end_idx}")
    exit(1)

replacement = """    private fun getDarkBackgroundConfig(style: String): Pair<Int, PatternType> {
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
        // Compact 50% scale-down width (~260dp) to eliminate empty void space on right side
        val dialogW = (260 * dm.density).toInt().coerceAtMost((dm.widthPixels * 0.90f).toInt())
        val dialogH = (275 * dm.density).toInt().coerceAtMost((dm.heightPixels * 0.94f).toInt())
        dialog.window?.setLayout(dialogW, dialogH)
        val wlp = dialog.window?.attributes
        if (topToolbarSide == "left") {
            wlp?.gravity = Gravity.TOP or Gravity.START
            wlp?.x = (50 * dm.density).toInt()
        } else {
            wlp?.gravity = Gravity.TOP or Gravity.END
            wlp?.x = (50 * dm.density).toInt()
        }
        wlp?.y = (16 * dm.density).toInt()
        wlp?.dimAmount = 0.20f
        dialog.window?.attributes = wlp

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Read current saved values
        var curTheme = prefs.getString(KEY_THEME_MODE, "dark") ?: "dark"
        var curDarkBgStyle = prefs.getString(KEY_DEFAULT_DARK_BG_STYLE, "GRID") ?: "GRID"
        var curLightBgStyle = prefs.getString(KEY_DEFAULT_LIGHT_BG_STYLE, "WHITE") ?: "WHITE"

        val penStyleStr = prefs.getString(KEY_DEFAULT_PEN_STYLE, PenStyle.NORMAL.name) ?: PenStyle.NORMAL.name
        var curPenStyle = try { PenStyle.valueOf(penStyleStr) } catch (e: Exception) { PenStyle.NORMAL }
        var curPenSize = prefs.getFloat(KEY_DEFAULT_PEN_SIZE, 8f)
        val defaultPenColor = if (curTheme == "light") Color.BLACK else Color.WHITE
        var curPenColor = prefs.getInt(KEY_DEFAULT_PEN_COLOR, defaultPenColor)
        if (curTheme == "light" && curPenColor == Color.WHITE) {
            curPenColor = Color.BLACK
        }

        val hlStyleStr = prefs.getString(KEY_DEFAULT_HL_STYLE, PenStyle.NORMAL.name) ?: PenStyle.NORMAL.name
        var curHlStyle = try { PenStyle.valueOf(hlStyleStr) } catch (e: Exception) { PenStyle.NORMAL }
        var curHlIsLaser = prefs.getBoolean(KEY_DEFAULT_HL_IS_LASER, false)
        var curHlSize = prefs.getFloat(KEY_DEFAULT_HL_SIZE, 28f)
        var curHlColor = prefs.getInt(KEY_DEFAULT_HL_COLOR, Color.parseColor("#FACC15"))

        val eraserModeStr = prefs.getString(KEY_DEFAULT_ERASER_MODE, EraserMode.PIXEL.name) ?: EraserMode.PIXEL.name
        var curEraserMode = try { EraserMode.valueOf(eraserModeStr) } catch (e: Exception) { EraserMode.PIXEL }
        var curEraserSize = prefs.getFloat(KEY_DEFAULT_ERASER_SIZE, 32f)

        var curDualTipStylus = prefs.getBoolean(KEY_SMARTBOARD_DUAL_TIP, true)
        var curToolbarSide = topToolbarSide
        var curToolbarScale = toolbarScale

        var curBrowserScale = prefs.getInt(KEY_BROWSER_DEFAULT_SCALE, 67)
        var curBrowserDoubleTap = prefs.getBoolean(KEY_BROWSER_DOUBLE_TAP_ZOOM, false)

        var curClockAlertDuration = prefs.getInt(KEY_TIMER_ALERT_DURATION, 5)
        var curClockCountdownMs = prefs.getLong(KEY_TIMER_DEFAULT_COUNTDOWN, 180_000L)
        var curClockMode = prefs.getString(KEY_TIMER_DEFAULT_MODE, "STOPWATCH") ?: "STOPWATCH"
        var curClockScale = timerScale

        // Category Sidebar views
        val catTheme = dialog.findViewById<View>(R.id.llCatTheme)
        val ivCatTheme = dialog.findViewById<ImageView>(R.id.ivCatTheme)
        val tvCatTheme = dialog.findViewById<TextView>(R.id.tvCatTheme)
        val tvChevronTheme = dialog.findViewById<TextView>(R.id.tvChevronTheme)

        val catBackground = dialog.findViewById<View>(R.id.llCatBackground)
        val ivCatBackground = dialog.findViewById<ImageView>(R.id.ivCatBackground)
        val tvCatBackground = dialog.findViewById<TextView>(R.id.tvCatBackground)
        val tvChevronBackground = dialog.findViewById<TextView>(R.id.tvChevronBackground)

        val catPen = dialog.findViewById<View>(R.id.llCatPen)
        val ivCatPen = dialog.findViewById<ImageView>(R.id.ivCatPen)
        val tvCatPen = dialog.findViewById<TextView>(R.id.tvCatPen)
        val tvChevronPen = dialog.findViewById<TextView>(R.id.tvChevronPen)

        val catHighlighter = dialog.findViewById<View>(R.id.llCatHighlighter)
        val ivCatHighlighter = dialog.findViewById<ImageView>(R.id.ivCatHighlighter)
        val tvCatHighlighter = dialog.findViewById<TextView>(R.id.tvCatHighlighter)
        val tvChevronHighlighter = dialog.findViewById<TextView>(R.id.tvChevronHighlighter)

        val catEraser = dialog.findViewById<View>(R.id.llCatEraser)
        val ivCatEraser = dialog.findViewById<ImageView>(R.id.ivCatEraser)
        val tvCatEraser = dialog.findViewById<TextView>(R.id.tvCatEraser)
        val tvChevronEraser = dialog.findViewById<TextView>(R.id.tvChevronEraser)

        val catBrowser = dialog.findViewById<View>(R.id.llCatBrowser)
        val ivCatBrowser = dialog.findViewById<ImageView>(R.id.ivCatBrowser)
        val tvCatBrowser = dialog.findViewById<TextView>(R.id.tvCatBrowser)
        val tvChevronBrowser = dialog.findViewById<TextView>(R.id.tvChevronBrowser)

        val catClock = dialog.findViewById<View>(R.id.llCatClock)
        val ivCatClock = dialog.findViewById<ImageView>(R.id.ivCatClock)
        val tvCatClock = dialog.findViewById<TextView>(R.id.tvCatClock)
        val tvChevronClock = dialog.findViewById<TextView>(R.id.tvChevronClock)

        val catToolbar = dialog.findViewById<View>(R.id.llCatToolbar)
        val ivCatToolbar = dialog.findViewById<ImageView>(R.id.ivCatToolbar)
        val tvCatToolbar = dialog.findViewById<TextView>(R.id.tvCatToolbar)
        val tvChevronToolbar = dialog.findViewById<TextView>(R.id.tvChevronToolbar)

        val categoryRows = listOf(catTheme, catBackground, catPen, catHighlighter, catEraser, catBrowser, catClock, catToolbar)
        val categoryIcons = listOf(ivCatTheme, ivCatBackground, ivCatPen, ivCatHighlighter, ivCatEraser, ivCatBrowser, ivCatClock, ivCatToolbar)
        val categoryTexts = listOf(tvCatTheme, tvCatBackground, tvCatPen, tvCatHighlighter, tvCatEraser, tvCatBrowser, tvCatClock, tvCatToolbar)
        val categoryChevrons = listOf(tvChevronTheme, tvChevronBackground, tvChevronPen, tvChevronHighlighter, tvChevronEraser, tvChevronBrowser, tvChevronClock, tvChevronToolbar)

        // Detail panels
        val panelTheme = dialog.findViewById<View>(R.id.panelTheme)
        val panelBackground = dialog.findViewById<View>(R.id.panelBackground)
        val panelPen = dialog.findViewById<View>(R.id.panelPen)
        val panelHighlighter = dialog.findViewById<View>(R.id.panelHighlighter)
        val panelEraser = dialog.findViewById<View>(R.id.panelEraser)
        val panelBrowser = dialog.findViewById<View>(R.id.panelBrowser)
        val panelClock = dialog.findViewById<View>(R.id.panelClock)
        val panelToolbar = dialog.findViewById<View>(R.id.panelToolbar)

        val categoryPanels = listOf(panelTheme, panelBackground, panelPen, panelHighlighter, panelEraser, panelBrowser, panelClock, panelToolbar)

        fun selectCategory(index: Int) {
            for (i in categoryPanels.indices) {
                categoryPanels[i]?.visibility = if (i == index) View.VISIBLE else View.GONE
                val isSelected = (i == index)
                categoryRows[i]?.setBackgroundResource(
                    if (isSelected) R.drawable.bg_settings_cat_selected else R.drawable.bg_settings_cat_unselected
                )
                val activeColor = Color.parseColor("#38BDF8")
                val inactiveColor = Color.parseColor("#94A3B8")
                val chevronInactiveColor = Color.parseColor("#64748B")

                categoryIcons[i]?.imageTintList = ColorStateList.valueOf(if (isSelected) activeColor else inactiveColor)
                categoryTexts[i]?.setTextColor(if (isSelected) Color.WHITE else inactiveColor)
                categoryTexts[i]?.setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
                categoryChevrons[i]?.setTextColor(if (isSelected) activeColor else chevronInactiveColor)
                categoryChevrons[i]?.setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
            }
        }

        for (i in categoryRows.indices) {
            categoryRows[i]?.setOnClickListener { selectCategory(i) }
        }

        // --- Controls binding ---
        val btnClose = dialog.findViewById<ImageButton>(R.id.btnSettingsClose)
        val btnReset = dialog.findViewById<Button>(R.id.btnResetDefaults)
        val btnSave = dialog.findViewById<Button>(R.id.btnSaveSettings)

        // 1. Theme
        val rgTheme = dialog.findViewById<RadioGroup>(R.id.rgTheme)
        val rbThemeDark = dialog.findViewById<RadioButton>(R.id.rbThemeDark)
        val rbThemeLight = dialog.findViewById<RadioButton>(R.id.rbThemeLight)
        val tvThemeAutoNote = dialog.findViewById<TextView>(R.id.tvThemeTip)

        // 2. Background
        val rgDarkBg = dialog.findViewById<RadioGroup>(R.id.rgDarkBg)
        val rbDarkBgGrid = dialog.findViewById<RadioButton>(R.id.rbDarkBgGrid)
        val rbDarkBgSmallGrid = dialog.findViewById<RadioButton>(R.id.rbDarkBgSmallGrid)
        val rbDarkBgSlate = dialog.findViewById<RadioButton>(R.id.rbDarkBgSlate)
        val rbDarkBgDots = dialog.findViewById<RadioButton>(R.id.rbDarkBgDots)
        val rbDarkBgRuled = dialog.findViewById<RadioButton>(R.id.rbDarkBgRuled)

        val rgLightBg = dialog.findViewById<RadioGroup>(R.id.rgLightBg)
        val rbLightBgWhite = dialog.findViewById<RadioButton>(R.id.rbLightBgWhite)
        val rbLightBgGrid = dialog.findViewById<RadioButton>(R.id.rbLightBgGrid)
        val rbLightBgSmallGrid = dialog.findViewById<RadioButton>(R.id.rbLightBgSmallGrid)
        val rbLightBgDots = dialog.findViewById<RadioButton>(R.id.rbLightBgDots)
        val rbLightBgRuled = dialog.findViewById<RadioButton>(R.id.rbLightBgRuled)

        // 3. Pen
        val rgPenStyle = dialog.findViewById<RadioGroup>(R.id.rgPenStyle)
        val rbPenNormal = dialog.findViewById<RadioButton>(R.id.rbPenNormal)
        val rbPenDotted = dialog.findViewById<RadioButton>(R.id.rbPenDotted)
        val rbPenWavy = dialog.findViewById<RadioButton>(R.id.rbPenWavy)
        val swDualTipStylus = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swDualTipStylus)

        // 4. Highlighter
        val rgHlStyle = dialog.findViewById<RadioGroup>(R.id.rgHlStyle)
        val rbHlTranslucent = dialog.findViewById<RadioButton>(R.id.rbHlTranslucent)
        val rbHlDotted = dialog.findViewById<RadioButton>(R.id.rbHlDotted)
        val rbHlWavy = dialog.findViewById<RadioButton>(R.id.rbHlWavy)

        // 5. Eraser
        val rgEraserMode = dialog.findViewById<RadioGroup>(R.id.rgEraserMode)
        val rbEraserStroke = dialog.findViewById<RadioButton>(R.id.rbEraserStroke)
        val rbEraserSegment = dialog.findViewById<RadioButton>(R.id.rbEraserSegment)
        val rbEraserArea = dialog.findViewById<RadioButton>(R.id.rbEraserArea)

        // 6. Browser Stepper & Toggle
        val browserScales = listOf(50, 67, 75, 100, 125, 150)
        val tvBrowserScaleValue = dialog.findViewById<TextView>(R.id.tvBrowserScaleValue)
        val btnBrowserScaleDown = dialog.findViewById<ImageButton>(R.id.btnBrowserScaleDown)
        val btnBrowserScaleUp = dialog.findViewById<ImageButton>(R.id.btnBrowserScaleUp)
        val swBrowserDoubleTap = dialog.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.swBrowserDoubleTap)

        fun updateBrowserScaleText() {
            tvBrowserScaleValue?.text = "$curBrowserScale%"
        }
        btnBrowserScaleDown?.setOnClickListener {
            val idx = browserScales.indexOf(curBrowserScale).let { if (it >= 0) it else 1 }
            if (idx > 0) {
                curBrowserScale = browserScales[idx - 1]
                updateBrowserScaleText()
            }
        }
        btnBrowserScaleUp?.setOnClickListener {
            val idx = browserScales.indexOf(curBrowserScale).let { if (it >= 0) it else 1 }
            if (idx < browserScales.size - 1) {
                curBrowserScale = browserScales[idx + 1]
                updateBrowserScaleText()
            }
        }

        // 7. Clock Steppers & Modes
        val alertDurations = listOf(3, 5, 10, 15, 30, 60)
        val tvClockAlertValue = dialog.findViewById<TextView>(R.id.tvClockAlertValue)
        val btnClockAlertDown = dialog.findViewById<ImageButton>(R.id.btnClockAlertDown)
        val btnClockAlertUp = dialog.findViewById<ImageButton>(R.id.btnClockAlertUp)

        fun updateClockAlertText() {
            tvClockAlertValue?.text = "${curClockAlertDuration}s"
        }
        btnClockAlertDown?.setOnClickListener {
            val idx = alertDurations.indexOf(curClockAlertDuration).let { if (it >= 0) it else 1 }
            if (idx > 0) {
                curClockAlertDuration = alertDurations[idx - 1]
                updateClockAlertText()
            }
        }
        btnClockAlertUp?.setOnClickListener {
            val idx = alertDurations.indexOf(curClockAlertDuration).let { if (it >= 0) it else 1 }
            if (idx < alertDurations.size - 1) {
                curClockAlertDuration = alertDurations[idx + 1]
                updateClockAlertText()
            }
        }

        val countdownMinutes = listOf(1, 2, 3, 5, 10, 15, 25, 45)
        val tvCountdownValue = dialog.findViewById<TextView>(R.id.tvCountdownValue)
        val btnCountdownDown = dialog.findViewById<ImageButton>(R.id.btnCountdownDown)
        val btnCountdownUp = dialog.findViewById<ImageButton>(R.id.btnCountdownUp)

        fun updateCountdownText() {
            val mins = (curClockCountdownMs / 60_000L).toInt().coerceAtLeast(1)
            tvCountdownValue?.text = "$mins min"
        }
        btnCountdownDown?.setOnClickListener {
            val mins = (curClockCountdownMs / 60_000L).toInt().coerceAtLeast(1)
            val idx = countdownMinutes.indexOf(mins).let { if (it >= 0) it else 2 }
            if (idx > 0) {
                curClockCountdownMs = countdownMinutes[idx - 1] * 60_000L
                updateCountdownText()
            }
        }
        btnCountdownUp?.setOnClickListener {
            val mins = (curClockCountdownMs / 60_000L).toInt().coerceAtLeast(1)
            val idx = countdownMinutes.indexOf(mins).let { if (it >= 0) it else 2 }
            if (idx < countdownMinutes.size - 1) {
                curClockCountdownMs = countdownMinutes[idx + 1] * 60_000L
                updateCountdownText()
            }
        }

        val clockScales = listOf(70, 80, 90, 100, 115, 130)
        val tvClockScaleValue = dialog.findViewById<TextView>(R.id.tvClockScaleValue)
        val btnClockScaleDown = dialog.findViewById<ImageButton>(R.id.btnClockScaleDown)
        val btnClockScaleUp = dialog.findViewById<ImageButton>(R.id.btnClockScaleUp)

        fun updateClockScaleText() {
            tvClockScaleValue?.text = "${(curClockScale * 100).toInt()}%"
        }
        btnClockScaleDown?.setOnClickListener {
            val curPct = (curClockScale * 100).toInt()
            val idx = clockScales.indexOfFirst { it >= curPct - 5 }.let { if (it >= 0) it else 3 }
            if (idx > 0) {
                curClockScale = clockScales[idx - 1] / 100f
                updateClockScaleText()
                activeTimerView?.applyScale(curClockScale)
            }
        }
        btnClockScaleUp?.setOnClickListener {
            val curPct = (curClockScale * 100).toInt()
            val idx = clockScales.indexOfFirst { it >= curPct - 5 }.let { if (it >= 0) it else 3 }
            if (idx < clockScales.size - 1) {
                curClockScale = clockScales[idx + 1] / 100f
                updateClockScaleText()
                activeTimerView?.applyScale(curClockScale)
            }
        }

        val rgClockMode = dialog.findViewById<RadioGroup>(R.id.rgClockMode)
        val rbClockStopwatch = dialog.findViewById<RadioButton>(R.id.rbClockStopwatch)
        val rbClockCountdown = dialog.findViewById<RadioButton>(R.id.rbClockCountdown)

        // 8. Toolbar Stepper & Position
        val toolbarScales = listOf(80, 90, 100, 110, 120, 135)
        val tvToolbarScaleValue = dialog.findViewById<TextView>(R.id.tvToolbarScaleValue)
        val btnToolbarScaleDown = dialog.findViewById<ImageButton>(R.id.btnToolbarScaleDown)
        val btnToolbarScaleUp = dialog.findViewById<ImageButton>(R.id.btnToolbarScaleUp)

        fun updateToolbarScaleText() {
            tvToolbarScaleValue?.text = "${(curToolbarScale * 100).toInt()}%"
        }
        btnToolbarScaleDown?.setOnClickListener {
            val curPct = (curToolbarScale * 100).toInt()
            val idx = toolbarScales.indexOfFirst { it >= curPct - 5 }.let { if (it >= 0) it else 2 }
            if (idx > 0) {
                curToolbarScale = toolbarScales[idx - 1] / 100f
                updateToolbarScaleText()
                applyToolbarScale(curToolbarScale)
            }
        }
        btnToolbarScaleUp?.setOnClickListener {
            val curPct = (curToolbarScale * 100).toInt()
            val idx = toolbarScales.indexOfFirst { it >= curPct - 5 }.let { if (it >= 0) it else 2 }
            if (idx < toolbarScales.size - 1) {
                curToolbarScale = toolbarScales[idx + 1] / 100f
                updateToolbarScaleText()
                applyToolbarScale(curToolbarScale)
            }
        }

        val rgToolbarPosition = dialog.findViewById<RadioGroup>(R.id.rgToolbarPosition)
        val rbToolbarLeft = dialog.findViewById<RadioButton>(R.id.rbToolbarLeft)
        val rbToolbarRight = dialog.findViewById<RadioButton>(R.id.rbToolbarRight)

        fun updateAllControlsFromState() {
            // Theme
            if (curTheme == "dark") rbThemeDark.isChecked = true else rbThemeLight.isChecked = true
            tvThemeAutoNote?.text = if (curTheme == "dark") "🌙 Dark mode: White ink default" else "☀️ Light mode: Black ink default"

            // Backgrounds
            when (curDarkBgStyle) {
                "SMALL_GRID" -> rbDarkBgSmallGrid.isChecked = true
                "SLATE" -> rbDarkBgSlate.isChecked = true
                "DOTS" -> rbDarkBgDots.isChecked = true
                "RULED" -> rbDarkBgRuled.isChecked = true
                else -> rbDarkBgGrid.isChecked = true
            }
            when (curLightBgStyle) {
                "SMALL_GRID" -> rbLightBgSmallGrid.isChecked = true
                "GRID" -> rbLightBgGrid.isChecked = true
                "DOTS" -> rbLightBgDots.isChecked = true
                "RULED" -> rbLightBgRuled.isChecked = true
                else -> rbLightBgWhite.isChecked = true
            }

            // Pen
            when (curPenStyle) {
                PenStyle.DOTTED -> rbPenDotted.isChecked = true
                PenStyle.WAVY -> rbPenWavy.isChecked = true
                else -> rbPenNormal.isChecked = true
            }
            swDualTipStylus.isChecked = curDualTipStylus

            // Highlighter
            when (curHlStyle) {
                PenStyle.WAVY -> rbHlWavy.isChecked = true
                PenStyle.DOTTED -> rbHlDotted.isChecked = true
                else -> rbHlTranslucent.isChecked = true
            }

            // Eraser
            when (curEraserMode) {
                EraserMode.ELEMENT -> rbEraserSegment.isChecked = true
                EraserMode.SELECTION -> rbEraserArea.isChecked = true
                else -> rbEraserStroke.isChecked = true
            }

            // Browser
            updateBrowserScaleText()
            swBrowserDoubleTap.isChecked = curBrowserDoubleTap

            // Clock
            updateClockAlertText()
            updateCountdownText()
            updateClockScaleText()
            if (curClockMode == "COUNTDOWN") rbClockCountdown.isChecked = true else rbClockStopwatch.isChecked = true

            // Toolbar
            updateToolbarScaleText()
            if (curToolbarSide == "right") rbToolbarRight.isChecked = true else rbToolbarLeft.isChecked = true
        }

        // Listeners for RadioGroups
        rgTheme.setOnCheckedChangeListener { _, checkedId ->
            curTheme = if (checkedId == R.id.rbThemeLight) "light" else "dark"
            if (curTheme == "light" && curPenColor == Color.WHITE) curPenColor = Color.BLACK
            if (curTheme == "dark" && curPenColor == Color.BLACK) curPenColor = Color.WHITE
            tvThemeAutoNote?.text = if (curTheme == "dark") "🌙 Dark mode: White ink default" else "☀️ Light mode: Black ink default"
        }

        rgDarkBg.setOnCheckedChangeListener { _, checkedId ->
            curDarkBgStyle = when (checkedId) {
                R.id.rbDarkBgSmallGrid -> "SMALL_GRID"
                R.id.rbDarkBgSlate -> "SLATE"
                R.id.rbDarkBgDots -> "DOTS"
                R.id.rbDarkBgRuled -> "RULED"
                else -> "GRID"
            }
        }

        rgLightBg.setOnCheckedChangeListener { _, checkedId ->
            curLightBgStyle = when (checkedId) {
                R.id.rbLightBgSmallGrid -> "SMALL_GRID"
                R.id.rbLightBgGrid -> "GRID"
                R.id.rbLightBgDots -> "DOTS"
                R.id.rbLightBgRuled -> "RULED"
                else -> "WHITE"
            }
        }

        rgPenStyle.setOnCheckedChangeListener { _, checkedId ->
            curPenStyle = when (checkedId) {
                R.id.rbPenDotted -> PenStyle.DOTTED
                R.id.rbPenWavy -> PenStyle.WAVY
                else -> PenStyle.NORMAL
            }
        }

        swDualTipStylus.setOnCheckedChangeListener { _, isChecked ->
            curDualTipStylus = isChecked
        }

        rgHlStyle.setOnCheckedChangeListener { _, checkedId ->
            curHlStyle = when (checkedId) {
                R.id.rbHlWavy -> PenStyle.WAVY
                R.id.rbHlDotted -> PenStyle.DOTTED
                else -> PenStyle.NORMAL
            }
        }

        rgEraserMode.setOnCheckedChangeListener { _, checkedId ->
            curEraserMode = when (checkedId) {
                R.id.rbEraserSegment -> EraserMode.ELEMENT
                R.id.rbEraserArea -> EraserMode.SELECTION
                else -> EraserMode.PIXEL
            }
        }

        swBrowserDoubleTap.setOnCheckedChangeListener { _, isChecked ->
            curBrowserDoubleTap = isChecked
        }

        rgClockMode.setOnCheckedChangeListener { _, checkedId ->
            curClockMode = if (checkedId == R.id.rbClockCountdown) "COUNTDOWN" else "STOPWATCH"
        }

        rgToolbarPosition.setOnCheckedChangeListener { _, checkedId ->
            curToolbarSide = if (checkedId == R.id.rbToolbarRight) "right" else "left"
            updateTopToolbarPosition(curToolbarSide, animate = true)
        }

        // Initialize UI
        selectCategory(0)
        updateAllControlsFromState()

        btnReset.setOnClickListener {
            curTheme = "dark"
            curDarkBgStyle = "GRID"
            curLightBgStyle = "WHITE"
            curPenStyle = PenStyle.NORMAL
            curPenSize = 8f
            curPenColor = Color.WHITE
            curHlStyle = PenStyle.NORMAL
            curHlIsLaser = false
            curHlSize = 28f
            curHlColor = Color.parseColor("#FACC15")
            curEraserMode = EraserMode.PIXEL
            curEraserSize = 32f
            curDualTipStylus = true
            curBrowserScale = 67
            curBrowserDoubleTap = false
            curClockAlertDuration = 5
            curClockCountdownMs = 180_000L
            curClockMode = "STOPWATCH"
            curClockScale = 1.0f
            curToolbarSide = "left"
            curToolbarScale = 1.0f

            updateTopToolbarPosition("left", animate = true)
            applyToolbarScale(1.0f)
            activeTimerView?.applyScale(1.0f)

            updateAllControlsFromState()
            Toast.makeText(this, "Reset to factory defaults", Toast.LENGTH_SHORT).show()
        }

        btnSave.setOnClickListener {
            updateTopToolbarPosition(curToolbarSide, animate = false)
            toolbarScale = curToolbarScale
            applyToolbarScale(curToolbarScale)

            timerScale = curClockScale
            activeTimerView?.applyScale(timerScale)

            if (curTheme == "light" && curPenColor == Color.WHITE) {
                curPenColor = Color.BLACK
            }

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
                .putInt(KEY_BROWSER_DEFAULT_SCALE, curBrowserScale)
                .putBoolean(KEY_BROWSER_DOUBLE_TAP_ZOOM, curBrowserDoubleTap)
                .putInt(KEY_TIMER_ALERT_DURATION, curClockAlertDuration)
                .putLong(KEY_TIMER_DEFAULT_COUNTDOWN, curClockCountdownMs)
                .putString(KEY_TIMER_DEFAULT_MODE, curClockMode)
                .putFloat(KEY_TIMER_SCALE, timerScale)
                .putFloat(KEY_TOOLBAR_SCALE, toolbarScale)
                .putString(KEY_TOP_TOOLBAR_SIDE, curToolbarSide)
                .apply()

            // Update active browsers
            for (browser in activeBrowsers) {
                browser.setDefaultScale(curBrowserScale)
            }

            // Update active timer
            activeTimerView?.applyPreferences()

            // Apply selected background style for active theme
            if (curTheme == "dark") {
                val (bgCol, pat) = getDarkBackgroundConfig(curDarkBgStyle)
                splitBoardContainer.setGlobalBackgroundColor(bgCol)
                splitBoardContainer.setGlobalPattern(pat)
                saveThemePreferences(bgCol, pat)
            } else {
                val (bgCol, pat) = getLightBackgroundConfig(curLightBgStyle)
                splitBoardContainer.setGlobalBackgroundColor(bgCol)
                splitBoardContainer.setGlobalPattern(pat)
                saveThemePreferences(bgCol, pat)
            }

            splitBoardContainer.setDualTipStylusEnabled(curDualTipStylus)

            for (i in 0 until splitBoardContainer.getVisibleZoneCount()) {
                val canvas = splitBoardContainer.getCanvasForZone(i)
                canvas.isDualTipStylusEnabled = curDualTipStylus
                canvas.toolState.penStyle = curPenStyle
                canvas.toolState.strokeWidth = curPenSize
                canvas.toolState.color = curPenColor
                canvas.toolState.highlighterStyle = curHlStyle
                canvas.toolState.highlighterWidth = curHlSize
                canvas.toolState.highlighterColor = curHlColor
                canvas.toolState.eraserMode = curEraserMode
                canvas.toolState.eraserRadius = curEraserSize
                if (curHlIsLaser) {
                    canvas.toolState.laserWidth = curHlSize
                    canvas.toolState.laserColor = curHlColor
                }
            }

            val active = splitBoardContainer.getActiveCanvas()
            syncUnifiedToolbarState(active)
            dialog.dismiss()
            Toast.makeText(this, "Settings saved: ${if (curTheme == "light") "Light Theme" else "Dark Theme"}", Toast.LENGTH_SHORT).show()
        }

        btnClose.setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener {
            activeTimerView?.applyScale(timerScale)
        }

        dialog.show()
    }
"""

new_content = content[:start_idx] + replacement + "\n" + content[end_idx:]
with open(path, 'w', encoding='utf-8') as f:
    f.write(new_content)

print("Successfully updated MainActivity.kt")
