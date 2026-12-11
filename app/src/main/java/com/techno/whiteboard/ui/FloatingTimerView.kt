package com.techno.whiteboard.ui

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.cardview.widget.CardView
import com.techno.whiteboard.R
import java.util.Locale
import kotlin.math.abs

class FloatingTimerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    enum class TimerMode {
        STOPWATCH,
        COUNTDOWN
    }

    private var currentMode = TimerMode.STOPWATCH

    // Views
    private val cardTimerContainer: CardView
    private val llTimerPill: LinearLayout
    private val ivTimerIcon: ImageView
    private val llModeDots: LinearLayout
    private val vDotStopwatch: View
    private val vDotCountdown: View
    private val tvTimerMode: TextView
    private val tvTimerDisplay: TextView
    private val tvTimerAlert: TextView
    private val clockAnimationView: ClockAnimationView
    private val btnTimerStartPause: ImageButton
    private val btnTimerReset: ImageButton
    private val btnTimerPresets: ImageButton
    private val btnCloseTimer: ImageButton
    private val btnToggleResize: ImageButton
    private val flSelectionOverlay: FrameLayout
    private val vTimerSelectionBorder: View
    private val flResizeHandle: FrameLayout
    private val ivResizeHandle: View

    // Resize Mode
    var isResizeModeActive = false
        private set
    private var isResizing = false
    private var resizeTouchStartX = 0f
    private var resizeTouchStartY = 0f
    private var initialResizeScale = 1.0f

    var onScaleChangeListener: ((Float) -> Unit)? = null

    // Drag tracking
    private var initialViewX = 0f
    private var initialViewY = 0f
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var isDragging = false

    // Stopwatch State
    private var isStopwatchRunning = false
    private var stopwatchBaseTime = 0L
    private var stopwatchElapsed = 0L

    // Countdown State
    private var isCountdownRunning = false
    private var countdownTargetTime = 0L
    private var countdownRemainingMs = 300_000L // 5 minutes default
    private var countdownInitialMs = 300_000L

    // Alert & Sound Settings
    var alertDurationSec: Int = 5
    private var flashAnim: AlphaAnimation? = null
    private var alertToneGenerator: ToneGenerator? = null
    private var alertRingtone: Ringtone? = null
    private val alertSoundHandler = Handler(Looper.getMainLooper())
    private var alertBeepCount = 0

    private val alertBeepRunnable = object : Runnable {
        override fun run() {
            val maxBeeps = (alertDurationSec * 2).coerceAtLeast(2)
            if (alertBeepCount < maxBeeps) {
                try {
                    if (alertToneGenerator == null) {
                        alertToneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, 100)
                    }
                    alertToneGenerator?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 350)
                } catch (_: Exception) {
                }
                alertBeepCount++
                alertSoundHandler.postDelayed(this, 500)
            } else {
                stopSoundAlert()
            }
        }
    }

    // Handler for periodic ticks
    private val handler = Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() {
            if (currentMode == TimerMode.STOPWATCH && isStopwatchRunning) {
                stopwatchElapsed = SystemClock.elapsedRealtime() - stopwatchBaseTime
                updateDisplay()
                handler.postDelayed(this, 50)
            } else if (currentMode == TimerMode.COUNTDOWN && isCountdownRunning) {
                val remaining = countdownTargetTime - SystemClock.elapsedRealtime()
                if (remaining <= 0) {
                    countdownRemainingMs = 0
                    isCountdownRunning = false
                    updateDisplay()
                    updateStartPauseButton()
                    triggerCountdownFinished()
                } else {
                    countdownRemainingMs = remaining
                    updateDisplay()
                    handler.postDelayed(this, 100)
                }
            }
        }
    }

    var onCloseListener: (() -> Unit)? = null

    // Native double-tap gesture detector
    private val gestureDetector: GestureDetector

    init {
        layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        LayoutInflater.from(context).inflate(R.layout.view_floating_timer, this, true)

        cardTimerContainer = findViewById(R.id.cardTimerContainer)
        llTimerPill = findViewById(R.id.llTimerPill)
        ivTimerIcon = findViewById(R.id.ivTimerIcon)
        llModeDots = findViewById(R.id.llModeDots)
        vDotStopwatch = findViewById(R.id.vDotStopwatch)
        vDotCountdown = findViewById(R.id.vDotCountdown)
        tvTimerMode = findViewById(R.id.tvTimerMode)
        tvTimerDisplay = findViewById(R.id.tvTimerDisplay)
        tvTimerAlert = findViewById(R.id.tvTimerAlert)
        clockAnimationView = findViewById(R.id.clockAnimationView)
        btnTimerStartPause = findViewById(R.id.btnTimerStartPause)
        btnTimerReset = findViewById(R.id.btnTimerReset)
        btnTimerPresets = findViewById(R.id.btnTimerPresets)
        btnCloseTimer = findViewById(R.id.btnCloseTimer)
        btnToggleResize = findViewById(R.id.btnToggleResize)
        flSelectionOverlay = findViewById(R.id.flSelectionOverlay)
        vTimerSelectionBorder = findViewById(R.id.vTimerSelectionBorder)
        flResizeHandle = findViewById(R.id.flResizeHandle)
        ivResizeHandle = findViewById(R.id.ivResizeHandle)

        gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                toggleMode()
                return true
            }
        })

        setupListeners()
        setupTooltips()

        val prefs = context.getSharedPreferences("whiteboard_prefs", Context.MODE_PRIVATE)
        alertDurationSec = prefs.getInt("floating_timer_alert_duration", 5)
        val savedCountdown = prefs.getLong("floating_timer_default_countdown", 300_000L)
        countdownRemainingMs = savedCountdown
        countdownInitialMs = savedCountdown
        val savedMode = prefs.getString("floating_timer_default_mode", "STOPWATCH")
        if (savedMode == "COUNTDOWN") {
            setMode(TimerMode.COUNTDOWN)
        } else {
            setMode(TimerMode.STOPWATCH)
        }
        updateDisplay()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val dm = resources.displayMetrics
        val basePx = (142 * dm.density).toInt()
        val card = cardTimerContainer
        measureChild(card, widthMeasureSpec, heightMeasureSpec)
        val w = if (card.measuredWidth > 0) card.measuredWidth else basePx
        val h = if (card.measuredHeight > 0) card.measuredHeight else basePx
        setMeasuredDimension(w, h)
    }

    fun applyScale(scale: Float) {
        val s = scale.coerceIn(0.65f, 1.80f)
        pivotX = 0f
        pivotY = 0f
        scaleX = s
        scaleY = s
        post {
            val parentView = parent as? View
            if (parentView != null && parentView.width > 0 && parentView.height > 0) {
                val effectiveW = width * s
                val effectiveH = height * s
                val bounds = FloatingWindowBoundsHelper.computeSafeBounds(this, effectiveW, effectiveH)
                x = x.coerceIn(bounds.minX, bounds.maxX)
                y = y.coerceIn(bounds.minY, bounds.maxY)
            }
        }
    }

    fun toggleResizeMode() {
        if (isResizeModeActive) {
            hideResizeMode()
        } else {
            showResizeMode()
        }
    }

    fun showResizeMode() {
        isResizeModeActive = true
        flSelectionOverlay.visibility = View.VISIBLE
        btnToggleResize.imageTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
    }

    fun hideResizeMode() {
        isResizeModeActive = false
        isResizing = false
        flSelectionOverlay.visibility = View.GONE
        btnToggleResize.imageTintList = ColorStateList.valueOf(Color.parseColor("#94A3B8"))
    }

    private fun saveScalePreference(scale: Float) {
        try {
            val prefs = context.getSharedPreferences("whiteboard_prefs", Context.MODE_PRIVATE)
            prefs.edit().putFloat("floating_timer_scale", scale).apply()
        } catch (_: Exception) {
        }
    }

    private fun isTouchOnResizeHandle(ev: MotionEvent): Boolean {
        if (!isResizeModeActive || flSelectionOverlay.visibility != View.VISIBLE) return false
        val viewLocation = IntArray(2)
        getLocationOnScreen(viewLocation)
        val sX = scaleX
        val sY = scaleY
        val cardRight = viewLocation[0] + width * sX
        val cardBottom = viewLocation[1] + height * sY
        val dm = resources.displayMetrics
        val handleSize = (44f * dm.density) * sX
        val slop = 20f * dm.density
        val touchLeft = cardRight - handleSize - slop
        val touchTop = cardBottom - handleSize - slop
        val touchRight = cardRight + slop
        val touchBottom = cardBottom + slop
        return ev.rawX in touchLeft..touchRight && ev.rawY in touchTop..touchBottom
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(ev)

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = ev.rawX
                touchDownY = ev.rawY
                initialViewX = x
                initialViewY = y
                isDragging = false
                isResizing = false
                parent?.requestDisallowInterceptTouchEvent(true)

                if (isResizeModeActive && isTouchOnResizeHandle(ev)) {
                    isResizing = true
                    resizeTouchStartX = ev.rawX
                    resizeTouchStartY = ev.rawY
                    initialResizeScale = scaleX
                    return true
                }

                // Pass to children (buttons, etc.) so they can be clicked
                super.dispatchTouchEvent(ev)
                // Always return true so FloatingTimerView receives subsequent ACTION_MOVE and ACTION_UP for dragging
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isResizing) {
                    val deltaX = ev.rawX - resizeTouchStartX
                    val deltaY = ev.rawY - resizeTouchStartY
                    val delta = (deltaX + deltaY) / 2f
                    val dm = resources.displayMetrics
                    val baseSizePx = 142f * dm.density

                    val bounds = FloatingWindowBoundsHelper.computeSafeBounds(this, width * initialResizeScale, height * initialResizeScale)
                    val maxScaleX = if (bounds.maxX + (width * initialResizeScale) > x) (bounds.maxX + (width * initialResizeScale) - x) / baseSizePx else 1.8f
                    val maxScaleY = if (bounds.maxY + (height * initialResizeScale) > y) (bounds.maxY + (height * initialResizeScale) - y) / baseSizePx else 1.8f
                    val maxAllowed = minOf(1.80f, maxScaleX, maxScaleY).coerceAtLeast(0.65f)
                    val newScale = (initialResizeScale + delta / baseSizePx).coerceIn(0.65f, maxAllowed)

                    applyScale(newScale)
                    return true
                }

                val dx = ev.rawX - touchDownX
                val dy = ev.rawY - touchDownY
                if (!isDragging && (abs(dx) > 10 || abs(dy) > 10)) {
                    isDragging = true
                    // Cancel pressed state on child buttons so dragging does not trigger click
                    val cancelEvent = MotionEvent.obtain(ev).apply {
                        action = MotionEvent.ACTION_CANCEL
                    }
                    super.dispatchTouchEvent(cancelEvent)
                    cancelEvent.recycle()
                }
                if (isDragging) {
                    val sX = scaleX
                    val sY = scaleY
                    val effectiveW = width * sX
                    val effectiveH = height * sY

                    val bounds = FloatingWindowBoundsHelper.computeSafeBounds(this, effectiveW, effectiveH)
                    val newX = (initialViewX + dx).coerceIn(bounds.minX, bounds.maxX)
                    val newY = (initialViewY + dy).coerceIn(bounds.minY, bounds.maxY)
                    x = newX
                    y = newY
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (isResizing) {
                    isResizing = false
                    saveScalePreference(scaleX)
                    onScaleChangeListener?.invoke(scaleX)
                    return true
                }
                if (isDragging) {
                    isDragging = false
                    return true
                }
            }
        }

        return super.dispatchTouchEvent(ev)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        // Direct touch listener on corner resize handle
        flResizeHandle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isResizing = true
                    resizeTouchStartX = event.rawX
                    resizeTouchStartY = event.rawY
                    initialResizeScale = scaleX
                    parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isResizing) {
                        val deltaX = event.rawX - resizeTouchStartX
                        val deltaY = event.rawY - resizeTouchStartY
                        val delta = (deltaX + deltaY) / 2f
                        val dm = resources.displayMetrics
                        val baseSizePx = 142f * dm.density

                        val bounds = FloatingWindowBoundsHelper.computeSafeBounds(this, width * initialResizeScale, height * initialResizeScale)
                        val maxScaleX = if (bounds.maxX + (width * initialResizeScale) > x) (bounds.maxX + (width * initialResizeScale) - x) / baseSizePx else 1.8f
                        val maxScaleY = if (bounds.maxY + (height * initialResizeScale) > y) (bounds.maxY + (height * initialResizeScale) - y) / baseSizePx else 1.8f
                        val maxAllowed = minOf(1.80f, maxScaleX, maxScaleY).coerceAtLeast(0.65f)
                        val newScale = (initialResizeScale + delta / baseSizePx).coerceIn(0.65f, maxAllowed)

                        applyScale(newScale)
                        true
                    } else false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isResizing) {
                        isResizing = false
                        saveScalePreference(scaleX)
                        onScaleChangeListener?.invoke(scaleX)
                        true
                    } else false
                }
                else -> false
            }
        }
        // Mode toggle via direct tap on dots, mode badge, or icon
        llModeDots.setOnClickListener { toggleMode() }
        tvTimerMode.setOnClickListener { toggleMode() }
        ivTimerIcon.setOnClickListener { toggleMode() }

        // Play / Pause button
        btnTimerStartPause.setOnClickListener {
            dismissAlert()
            if (currentMode == TimerMode.STOPWATCH) {
                toggleStopwatch()
            } else {
                toggleCountdown()
            }
        }

        // Reset button
        btnTimerReset.setOnClickListener {
            dismissAlert()
            if (currentMode == TimerMode.STOPWATCH) {
                resetStopwatch()
            } else {
                resetCountdown()
            }
        }

        // Tap alert banner to dismiss sound & flash alert
        tvTimerAlert.setOnClickListener {
            dismissAlert()
        }

        // Presets button (for Countdown Mode): opens sleek modern custom dialog
        btnTimerPresets.setOnClickListener {
            showCountdownPresetDialog()
        }

        // Size adjust option activated ONLY when clicking the resize icon button (left of close button)
        btnToggleResize.setOnClickListener { toggleResizeMode() }
        tvTimerDisplay.setOnLongClickListener {
            if (currentMode == TimerMode.COUNTDOWN) {
                showCountdownPresetDialog()
                true
            } else false
        }

        // Close button
        btnCloseTimer.setOnClickListener {
            dismissAlert()
            handler.removeCallbacks(tickRunnable)
            if (onCloseListener != null) {
                onCloseListener?.invoke()
            } else {
                visibility = GONE
            }
        }
    }

    private fun setupTooltips() {
        TooltipHelper.setupTooltip(btnCloseTimer, "Close Timer", "Dismiss and close this floating timer.")
        TooltipHelper.setupTooltip(btnToggleResize, "Adjust Size", "Tap to show/hide the corner resize handle to change clock scale.")
        TooltipHelper.setupTooltip(btnTimerStartPause, "Start or Pause", "Start or pause the timer.")
        TooltipHelper.setupTooltip(btnTimerReset, "Reset Timer", "Reset timer back to zero or default duration.")
        TooltipHelper.setupTooltip(btnTimerPresets, "Presets", "Open countdown duration presets.")
        TooltipHelper.setupTooltip(llModeDots, "Timer Mode", "Two dots represent mode: Dot 1 = Stopwatch, Dot 2 = Countdown.")
    }

    fun toggleMode() {
        if (currentMode == TimerMode.STOPWATCH) {
            setMode(TimerMode.COUNTDOWN)
        } else {
            setMode(TimerMode.STOPWATCH)
        }
    }

    fun setMode(mode: TimerMode) {
        currentMode = mode
        dismissAlert()
        if (mode == TimerMode.STOPWATCH) {
            // Dot 1 active (Cyan), Dot 2 dim (Dark Slate)
            vDotStopwatch.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#38BDF8"))
            vDotCountdown.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#475569"))
            tvTimerMode.text = "SW"
            tvTimerMode.setTextColor(Color.parseColor("#38BDF8"))
            ivTimerIcon.setImageResource(R.drawable.ic_timer)
            ivTimerIcon.setColorFilter(Color.parseColor("#38BDF8"))
            clockAnimationView.accentColor = Color.parseColor("#38BDF8")
            btnTimerPresets.visibility = INVISIBLE
            updateStartPauseButton()
            updateDisplay()
        } else {
            // Dot 1 dim (Dark Slate), Dot 2 active (Amber)
            vDotStopwatch.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#475569"))
            vDotCountdown.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#F59E0B"))
            tvTimerMode.text = "CD"
            tvTimerMode.setTextColor(Color.parseColor("#F59E0B"))
            ivTimerIcon.setImageResource(R.drawable.ic_timer)
            ivTimerIcon.setColorFilter(Color.parseColor("#F59E0B"))
            clockAnimationView.accentColor = Color.parseColor("#F59E0B")
            btnTimerPresets.visibility = VISIBLE
            updateStartPauseButton()
            updateDisplay()
        }
    }

    private fun toggleStopwatch() {
        if (isStopwatchRunning) {
            isStopwatchRunning = false
            handler.removeCallbacks(tickRunnable)
        } else {
            isStopwatchRunning = true
            stopwatchBaseTime = SystemClock.elapsedRealtime() - stopwatchElapsed
            handler.post(tickRunnable)
        }
        updateStartPauseButton()
    }

    private fun resetStopwatch() {
        isStopwatchRunning = false
        handler.removeCallbacks(tickRunnable)
        stopwatchElapsed = 0L
        updateDisplay()
        updateStartPauseButton()
    }

    private fun toggleCountdown() {
        if (isCountdownRunning) {
            isCountdownRunning = false
            handler.removeCallbacks(tickRunnable)
        } else {
            if (countdownRemainingMs <= 0L) {
                countdownRemainingMs = if (countdownInitialMs > 0L) countdownInitialMs else 300_000L
            }
            isCountdownRunning = true
            countdownTargetTime = SystemClock.elapsedRealtime() + countdownRemainingMs
            handler.post(tickRunnable)
        }
        updateStartPauseButton()
    }

    private fun resetCountdown() {
        isCountdownRunning = false
        handler.removeCallbacks(tickRunnable)
        countdownRemainingMs = if (countdownInitialMs > 0L) countdownInitialMs else 300_000L
        updateDisplay()
        updateStartPauseButton()
    }

    private fun adjustCountdown(deltaMs: Long) {
        dismissAlert()
        if (isCountdownRunning) {
            countdownTargetTime = (countdownTargetTime + deltaMs).coerceAtLeast(SystemClock.elapsedRealtime())
            countdownRemainingMs = (countdownTargetTime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else {
            countdownRemainingMs = (countdownRemainingMs + deltaMs).coerceAtLeast(0L)
            countdownInitialMs = countdownRemainingMs
        }
        updateDisplay()
    }

    /**
     * Dedicated, beautiful dark-themed Countdown Presets dialog.
     * Positioned directly below the floating clock/timer.
     */
    private fun showCountdownPresetDialog() {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_countdown_preset)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setDimAmount(0.2f)
        dialog.setCanceledOnTouchOutside(true)

        // Position dialog directly below the floating clock/timer
        val window = dialog.window
        if (window != null) {
            val loc = IntArray(2)
            getLocationOnScreen(loc)
            val dm = resources.displayMetrics
            val screenW = dm.widthPixels
            val screenH = dm.heightPixels

            val sX = scaleX
            val sY = scaleY
            val clockLeft = loc[0]
            val clockTop = loc[1]
            val clockW = if (width > 0) (width * sX).toInt() else (142 * dm.density * sX).toInt()
            val clockH = if (height > 0) (height * sY).toInt() else (142 * dm.density * sY).toInt()

            val dialogW = (260 * dm.density).toInt()
            val dialogH = (190 * dm.density).toInt()
            val marginPx = (8 * dm.density).toInt()

            // Centered under the clock, clamped within screen margins
            val targetX = (clockLeft + (clockW - dialogW) / 2).coerceIn(marginPx, screenW - dialogW - marginPx)

            // Below the clock (or above if insufficient room below)
            var targetY = clockTop + clockH + marginPx
            if (targetY + dialogH > screenH && clockTop - dialogH - marginPx > 0) {
                targetY = clockTop - dialogH - marginPx
            }
            targetY = targetY.coerceIn(marginPx, (screenH - dialogH - marginPx).coerceAtLeast(marginPx))

            val wlp = window.attributes
            wlp.gravity = android.view.Gravity.TOP or android.view.Gravity.START
            wlp.x = targetX
            wlp.y = targetY
            window.attributes = wlp
        }

        var tempMs = if (countdownRemainingMs > 0L) countdownRemainingMs else 300_000L
        val tvPreview = dialog.findViewById<TextView>(R.id.tvPresetPreviewDisplay)

        fun updatePreview() {
            val totalSec = Math.ceil(tempMs / 1000.0).toLong()
            val hours = totalSec / 3600
            val minutes = (totalSec % 3600) / 60
            val seconds = totalSec % 60
            tvPreview.text = if (hours > 0) {
                String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }
        updatePreview()

        val repeatHandler = Handler(Looper.getMainLooper())

        // Stepper for + and - on both sides of time display with auto-repeat on hold
        fun setupStepper(view: View, step: Long) {
            val stepRunnable = object : Runnable {
                override fun run() {
                    tempMs = (tempMs + step).coerceAtLeast(0L)
                    updatePreview()
                    repeatHandler.postDelayed(this, 90)
                }
            }
            view.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        tempMs = (tempMs + step).coerceAtLeast(0L)
                        updatePreview()
                        repeatHandler.postDelayed(stepRunnable, 350)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        repeatHandler.removeCallbacks(stepRunnable)
                        true
                    }
                    else -> false
                }
            }
        }

        setupStepper(dialog.findViewById(R.id.btnPresetMinus), -60_000L)
        setupStepper(dialog.findViewById(R.id.btnPresetPlus), 60_000L)

        // Reset button: left side of close button
        dialog.findViewById<View>(R.id.btnPresetDialogReset).setOnClickListener {
            tempMs = 0L
            updatePreview()
        }

        // Action Buttons
        dialog.findViewById<View>(R.id.btnPresetDialogCancel).setOnClickListener {
            repeatHandler.removeCallbacksAndMessages(null)
            dialog.dismiss()
        }
        dialog.findViewById<View>(R.id.btnPresetDialogClose).setOnClickListener {
            repeatHandler.removeCallbacksAndMessages(null)
            dialog.dismiss()
        }
        dialog.findViewById<View>(R.id.btnPresetDialogApply).setOnClickListener {
            repeatHandler.removeCallbacksAndMessages(null)
            dismissAlert()
            countdownRemainingMs = tempMs
            countdownInitialMs = tempMs
            if (isCountdownRunning) {
                countdownTargetTime = SystemClock.elapsedRealtime() + countdownRemainingMs
            }
            updateDisplay()
            dialog.dismiss()
        }
        dialog.setOnDismissListener {
            repeatHandler.removeCallbacksAndMessages(null)
        }

        dialog.show()
    }

    private fun updateDisplay() {
        if (currentMode == TimerMode.STOPWATCH) {
            val totalMs = stopwatchElapsed
            clockAnimationView.updateTime(totalMs, isStopwatchRunning, false)
            val minutes = (totalMs / 60000) % 60
            val seconds = (totalMs / 1000) % 60
            val tenths = (totalMs / 100) % 10
            val hours = totalMs / 3600000

            tvTimerDisplay.text = if (hours > 0) {
                String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
            }
        } else {
            clockAnimationView.updateTime(countdownRemainingMs, isCountdownRunning, true)
            val totalSec = Math.ceil(countdownRemainingMs / 1000.0).toLong()
            val hours = totalSec / 3600
            val minutes = (totalSec % 3600) / 60
            val seconds = totalSec % 60

            tvTimerDisplay.text = if (hours > 0) {
                String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }
    }

    private fun updateStartPauseButton() {
        val isRunning = if (currentMode == TimerMode.STOPWATCH) isStopwatchRunning else isCountdownRunning
        clockAnimationView.isRunning = isRunning
        if (isRunning) {
            btnTimerStartPause.setImageResource(R.drawable.ic_pause)
            btnTimerStartPause.setColorFilter(Color.parseColor("#F59E0B")) // Amber
        } else {
            btnTimerStartPause.setImageResource(R.drawable.ic_play)
            btnTimerStartPause.setColorFilter(Color.parseColor("#10B981")) // Green
        }
    }

    private fun triggerCountdownFinished() {
        tvTimerAlert.visibility = VISIBLE
        tvTimerDisplay.setTextColor(Color.parseColor("#EF4444"))
        val anim = AlphaAnimation(0.2f, 1.0f).apply {
            duration = 350
            repeatMode = Animation.REVERSE
            repeatCount = 14 // ~5 seconds flashing
        }
        tvTimerAlert.startAnimation(anim)
        flashAnim = anim

        startSoundAlert()
    }

    private fun startSoundAlert() {
        stopSoundAlert()
        alertBeepCount = 0

        // 1. Play default alarm / notification ringtone
        try {
            val alertUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            alertRingtone = RingtoneManager.getRingtone(context.applicationContext, alertUri)
            alertRingtone?.play()
        } catch (_: Exception) {
        }

        // 2. Play 5-second pulse beeping sequence via ToneGenerator
        alertSoundHandler.post(alertBeepRunnable)

        // 3. Auto-shutoff after duration
        alertSoundHandler.postDelayed({
            stopSoundAlert()
        }, alertDurationSec * 1000L)
    }

    fun applyPreferences() {
        val prefs = context.getSharedPreferences("whiteboard_prefs", Context.MODE_PRIVATE)
        alertDurationSec = prefs.getInt("floating_timer_alert_duration", 5)
        val savedCountdown = prefs.getLong("floating_timer_default_countdown", 300_000L)
        if (!isCountdownRunning && currentMode == TimerMode.COUNTDOWN) {
            countdownRemainingMs = savedCountdown
            countdownInitialMs = savedCountdown
            updateDisplay()
        }
    }

    private fun stopSoundAlert() {
        alertSoundHandler.removeCallbacks(alertBeepRunnable)
        try {
            alertRingtone?.stop()
        } catch (_: Exception) {
        }
        alertRingtone = null
        try {
            alertToneGenerator?.stopTone()
            alertToneGenerator?.release()
        } catch (_: Exception) {
        }
        alertToneGenerator = null
    }

    private fun dismissAlert() {
        flashAnim?.cancel()
        flashAnim = null
        tvTimerAlert.clearAnimation()
        tvTimerAlert.visibility = GONE
        tvTimerDisplay.setTextColor(Color.WHITE)
        stopSoundAlert()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacks(tickRunnable)
        dismissAlert()
    }
}
