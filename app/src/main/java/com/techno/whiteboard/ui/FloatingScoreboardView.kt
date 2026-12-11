package com.techno.whiteboard.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.techno.whiteboard.R
import com.techno.whiteboard.model.ScoreboardManager
import com.techno.whiteboard.model.ScoreboardMode

class FloatingScoreboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    var visibleZoneCount: Int = 2
        set(value) {
            field = value.coerceIn(2, 4)
            updateVisibleColumns()
        }

    var onSwitchToSeparateRequested: (() -> Unit)? = null
    var onCloseRequested: (() -> Unit)? = null

    // UI elements
    private val llScoreboardPanelRoot: LinearLayout
    private val ivTrophyDrag: ImageView
    private val btnSwitchToSeparate: Button
    private val btnScoreboardResetAll: ImageButton
    private val btnCloseScoreboard: ImageButton

    private val colZone1: LinearLayout
    private val colZone2: LinearLayout
    private val colZone3: LinearLayout
    private val colZone4: LinearLayout

    private val divZone2: View
    private val divZone3: View
    private val divZone4: View

    private val tvUnifiedBadgeZ1: TextView
    private val tvUnifiedBadgeZ2: TextView
    private val tvUnifiedBadgeZ3: TextView
    private val tvUnifiedBadgeZ4: TextView

    private val tvUnifiedScoreZ1: TextView
    private val tvUnifiedScoreZ2: TextView
    private val tvUnifiedScoreZ3: TextView
    private val tvUnifiedScoreZ4: TextView

    private val btnUnifiedMinusZ1: ImageButton
    private val btnUnifiedPlusZ1: ImageButton
    private val btnUnifiedMinusZ2: ImageButton
    private val btnUnifiedPlusZ2: ImageButton
    private val btnUnifiedMinusZ3: ImageButton
    private val btnUnifiedPlusZ3: ImageButton
    private val btnUnifiedMinusZ4: ImageButton
    private val btnUnifiedPlusZ4: ImageButton

    // Dragging
    private var dX = 0f
    private var dY = 0f
    private var isDragging = false
    private var startRawX = 0f
    private var startRawY = 0f
    private val gestureDetector: GestureDetector

    private val scoreListener = {
        updateScoresDisplay()
    }

    init {
        LayoutInflater.from(context).inflate(R.layout.view_floating_scoreboard, this, true)

        llScoreboardPanelRoot = findViewById(R.id.llScoreboardPanelRoot)
        ivTrophyDrag = findViewById(R.id.ivTrophyDrag)
        btnSwitchToSeparate = findViewById(R.id.btnSwitchToSeparate)
        btnScoreboardResetAll = findViewById(R.id.btnScoreboardResetAll)
        btnCloseScoreboard = findViewById(R.id.btnCloseScoreboard)

        colZone1 = findViewById(R.id.colZone1)
        colZone2 = findViewById(R.id.colZone2)
        colZone3 = findViewById(R.id.colZone3)
        colZone4 = findViewById(R.id.colZone4)

        divZone2 = findViewById(R.id.divZone2)
        divZone3 = findViewById(R.id.divZone3)
        divZone4 = findViewById(R.id.divZone4)

        tvUnifiedBadgeZ1 = findViewById(R.id.tvUnifiedBadgeZ1)
        tvUnifiedBadgeZ2 = findViewById(R.id.tvUnifiedBadgeZ2)
        tvUnifiedBadgeZ3 = findViewById(R.id.tvUnifiedBadgeZ3)
        tvUnifiedBadgeZ4 = findViewById(R.id.tvUnifiedBadgeZ4)

        tvUnifiedScoreZ1 = findViewById(R.id.tvUnifiedScoreZ1)
        tvUnifiedScoreZ2 = findViewById(R.id.tvUnifiedScoreZ2)
        tvUnifiedScoreZ3 = findViewById(R.id.tvUnifiedScoreZ3)
        tvUnifiedScoreZ4 = findViewById(R.id.tvUnifiedScoreZ4)

        btnUnifiedMinusZ1 = findViewById(R.id.btnUnifiedMinusZ1)
        btnUnifiedPlusZ1 = findViewById(R.id.btnUnifiedPlusZ1)
        btnUnifiedMinusZ2 = findViewById(R.id.btnUnifiedMinusZ2)
        btnUnifiedPlusZ2 = findViewById(R.id.btnUnifiedPlusZ2)
        btnUnifiedMinusZ3 = findViewById(R.id.btnUnifiedMinusZ3)
        btnUnifiedPlusZ3 = findViewById(R.id.btnUnifiedPlusZ3)
        btnUnifiedMinusZ4 = findViewById(R.id.btnUnifiedMinusZ4)
        btnUnifiedPlusZ4 = findViewById(R.id.btnUnifiedPlusZ4)

        // Zone 1 controls
        btnUnifiedPlusZ1.setOnClickListener { ScoreboardManager.incrementScore(0) }
        btnUnifiedMinusZ1.setOnClickListener { ScoreboardManager.decrementScore(0) }

        // Zone 2 controls
        btnUnifiedPlusZ2.setOnClickListener { ScoreboardManager.incrementScore(1) }
        btnUnifiedMinusZ2.setOnClickListener { ScoreboardManager.decrementScore(1) }

        // Zone 3 controls
        btnUnifiedPlusZ3.setOnClickListener { ScoreboardManager.incrementScore(2) }
        btnUnifiedMinusZ3.setOnClickListener { ScoreboardManager.decrementScore(2) }

        // Zone 4 controls
        btnUnifiedPlusZ4.setOnClickListener { ScoreboardManager.incrementScore(3) }
        btnUnifiedMinusZ4.setOnClickListener { ScoreboardManager.decrementScore(3) }

        // Switch to Per-Zone Mode
        btnSwitchToSeparate.setOnClickListener {
            ScoreboardManager.setScoreboardMode(ScoreboardMode.SEPARATE)
            onSwitchToSeparateRequested?.invoke()
        }

        ivTrophyDrag.setOnClickListener {
            ScoreboardManager.setScoreboardMode(ScoreboardMode.SEPARATE)
            onSwitchToSeparateRequested?.invoke()
        }

        // Reset All
        btnScoreboardResetAll.setOnClickListener {
            ScoreboardManager.resetAllScores()
        }

        // Close
        btnCloseScoreboard.setOnClickListener {
            ScoreboardManager.setScoreboardMode(ScoreboardMode.OFF)
            onCloseRequested?.invoke()
        }

        gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                ScoreboardManager.setScoreboardMode(ScoreboardMode.SEPARATE)
                onSwitchToSeparateRequested?.invoke()
                return true
            }
        })

        setupBadgeStyles()
        setupDragListeners()
        updateVisibleColumns()
        updateScoresDisplay()
    }

    private fun setupBadgeStyles() {
        val density = resources.displayMetrics.density
        val badges = arrayOf(tvUnifiedBadgeZ1, tvUnifiedBadgeZ2, tvUnifiedBadgeZ3, tvUnifiedBadgeZ4)
        for (i in badges.indices) {
            val color = ScoreboardManager.zoneColors.getOrElse(i) { android.graphics.Color.GRAY }
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 6f * density
                setColor(color)
            }
            badges[i].background = bg
            badges[i].text = "Z${i + 1}"
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ScoreboardManager.addScoreListener(scoreListener)
        updateScoresDisplay()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        ScoreboardManager.removeScoreListener(scoreListener)
    }

    private fun setupDragListeners() {
        val dragTouchListener = OnTouchListener { v, event ->
            gestureDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dX = x - event.rawX
                    dY = y - event.rawY
                    startRawX = event.rawX
                    startRawY = event.rawY
                    isDragging = false
                    parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dist = Math.hypot((event.rawX - startRawX).toDouble(), (event.rawY - startRawY).toDouble())
                    if (dist > 6) {
                        isDragging = true
                        val bounds = FloatingWindowBoundsHelper.computeSafeBounds(this@FloatingScoreboardView, width.toFloat(), height.toFloat())
                        val newX = (event.rawX + dX).coerceIn(bounds.minX, bounds.maxX)
                        val newY = (event.rawY + dY).coerceIn(bounds.minY, bounds.maxY)
                        x = newX
                        y = newY
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (!isDragging) {
                        v.performClick()
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }

        ivTrophyDrag.setOnTouchListener(dragTouchListener)
        llScoreboardPanelRoot.setOnTouchListener(dragTouchListener)
    }

    fun updateVisibleColumns() {
        colZone1.visibility = View.VISIBLE
        divZone2.visibility = View.VISIBLE
        colZone2.visibility = View.VISIBLE

        val show3 = visibleZoneCount >= 3
        divZone3.visibility = if (show3) View.VISIBLE else View.GONE
        colZone3.visibility = if (show3) View.VISIBLE else View.GONE

        val show4 = visibleZoneCount >= 4
        divZone4.visibility = if (show4) View.VISIBLE else View.GONE
        colZone4.visibility = if (show4) View.VISIBLE else View.GONE
    }

    fun updateScoresDisplay() {
        tvUnifiedScoreZ1.text = ScoreboardManager.getScore(0).toString()
        tvUnifiedScoreZ2.text = ScoreboardManager.getScore(1).toString()
        tvUnifiedScoreZ3.text = ScoreboardManager.getScore(2).toString()
        tvUnifiedScoreZ4.text = ScoreboardManager.getScore(3).toString()
    }
}
