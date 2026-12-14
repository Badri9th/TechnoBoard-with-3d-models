package com.techno.whiteboard.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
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
            updateScoresDisplay()
        }

    var onSwitchToSeparateRequested: (() -> Unit)? = null
    var onShowResultsRequested: (() -> Unit)? = null
    var onCloseRequested: (() -> Unit)? = null

    private val llScoreboardPanelRoot: LinearLayout
    private val llScoreboardHeader: LinearLayout
    private val ivTrophyDrag: ImageView
    private val btnSwitchToSeparate: Button
    private val btnShowResults: Button
    private val btnScoreboardResetAll: ImageButton
    private val btnCloseScoreboard: ImageButton

    private val colZones: Array<LinearLayout>
    private val divZone2: View
    private val divZone3: View
    private val divZone4: View

    private val badges: Array<TextView>
    private val leaders: Array<ImageView>
    private val scores: Array<TextView>
    private val minusButtons: Array<ImageButton>
    private val plusButtons: Array<ImageButton>

    // Dragging
    private var dX = 0f
    private var dY = 0f
    private var isDragging = false
    private var startRawX = 0f
    private var startRawY = 0f
    private val gestureDetector: GestureDetector

    private val scoreListener = {
        updateScoresDisplay()
        val idx = ScoreboardManager.lastScoredZoneIndex
        if (idx in 0..3 && ScoreboardManager.lastScoreDelta != 0) {
            animateScorePop(idx)
        }
    }

    init {
        LayoutInflater.from(context).inflate(R.layout.view_floating_scoreboard, this, true)

        llScoreboardPanelRoot = findViewById(R.id.llScoreboardPanelRoot)
        llScoreboardHeader = findViewById(R.id.llScoreboardHeader)
        ivTrophyDrag = findViewById(R.id.ivTrophyDrag)
        btnSwitchToSeparate = findViewById(R.id.btnSwitchToSeparate)
        btnShowResults = findViewById(R.id.btnShowResults)
        btnScoreboardResetAll = findViewById(R.id.btnScoreboardResetAll)
        btnCloseScoreboard = findViewById(R.id.btnCloseScoreboard)

        colZones = arrayOf(
            findViewById(R.id.colZone1),
            findViewById(R.id.colZone2),
            findViewById(R.id.colZone3),
            findViewById(R.id.colZone4)
        )
        divZone2 = findViewById(R.id.divZone2)
        divZone3 = findViewById(R.id.divZone3)
        divZone4 = findViewById(R.id.divZone4)

        badges = arrayOf(
            findViewById(R.id.tvUnifiedBadgeZ1),
            findViewById(R.id.tvUnifiedBadgeZ2),
            findViewById(R.id.tvUnifiedBadgeZ3),
            findViewById(R.id.tvUnifiedBadgeZ4)
        )
        leaders = arrayOf(
            findViewById(R.id.ivUnifiedLeaderZ1),
            findViewById(R.id.ivUnifiedLeaderZ2),
            findViewById(R.id.ivUnifiedLeaderZ3),
            findViewById(R.id.ivUnifiedLeaderZ4)
        )
        scores = arrayOf(
            findViewById(R.id.tvUnifiedScoreZ1),
            findViewById(R.id.tvUnifiedScoreZ2),
            findViewById(R.id.tvUnifiedScoreZ3),
            findViewById(R.id.tvUnifiedScoreZ4)
        )
        minusButtons = arrayOf(
            findViewById(R.id.btnUnifiedMinusZ1),
            findViewById(R.id.btnUnifiedMinusZ2),
            findViewById(R.id.btnUnifiedMinusZ3),
            findViewById(R.id.btnUnifiedMinusZ4)
        )
        plusButtons = arrayOf(
            findViewById(R.id.btnUnifiedPlusZ1),
            findViewById(R.id.btnUnifiedPlusZ2),
            findViewById(R.id.btnUnifiedPlusZ3),
            findViewById(R.id.btnUnifiedPlusZ4)
        )

        for (i in 0..3) {
            plusButtons[i].setOnClickListener { ScoreboardManager.incrementScore(i, 1) }
            plusButtons[i].setOnLongClickListener {
                ScoreboardManager.incrementScore(i, 5)
                true
            }
            minusButtons[i].setOnClickListener { ScoreboardManager.decrementScore(i, 1) }
            badges[i].setOnClickListener { showRenameDialog(i) }
        }

        btnSwitchToSeparate.setOnClickListener {
            ScoreboardManager.setScoreboardMode(ScoreboardMode.SEPARATE)
            onSwitchToSeparateRequested?.invoke()
        }

        btnShowResults.setOnClickListener {
            onShowResultsRequested?.invoke()
        }

        btnScoreboardResetAll.setOnClickListener {
            ScoreboardManager.resetAllScores()
        }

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

    private fun animateScorePop(zoneIdx: Int) {
        val tv = scores[zoneIdx]
        tv.animate().cancel()
        tv.scaleX = 1.35f
        tv.scaleY = 1.35f
        tv.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(220)
            .start()
    }

    private fun showRenameDialog(zoneIdx: Int) {
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val input = EditText(context).apply {
            setText(ScoreboardManager.getGroupName(zoneIdx))
            setSelection(text.length)
            hint = "Group or student name"
            setSingleLine(true)
        }
        val wrapper = FrameLayout(context).apply {
            setPadding(pad, (8 * density).toInt(), pad, 0)
            addView(input)
        }
        AlertDialog.Builder(context)
            .setTitle("Rename ${ScoreboardManager.getGroupName(zoneIdx)}")
            .setView(wrapper)
            .setPositiveButton("Save") { _, _ ->
                ScoreboardManager.setGroupName(zoneIdx, input.text.toString())
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun setupBadgeStyles() {
        val density = resources.displayMetrics.density
        for (i in badges.indices) {
            val color = ScoreboardManager.zoneColors.getOrElse(i) { Color.GRAY }
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 6f * density
                setColor(color)
            }
            badges[i].background = bg
            badges[i].text = ScoreboardManager.getGroupName(i)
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
                        val effectiveW = llScoreboardPanelRoot.width.takeIf { it > 0 }?.toFloat() ?: width.toFloat()
                        val effectiveH = llScoreboardPanelRoot.height.takeIf { it > 0 }?.toFloat() ?: height.toFloat()
                        val bounds = FloatingWindowBoundsHelper.computeSafeBounds(
                            this@FloatingScoreboardView,
                            effectiveW,
                            effectiveH
                        )
                        x = (event.rawX + dX).coerceIn(bounds.minX, bounds.maxX)
                        y = (event.rawY + dY).coerceIn(bounds.minY, bounds.maxY)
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
        llScoreboardHeader.setOnTouchListener(dragTouchListener)
        llScoreboardPanelRoot.setOnTouchListener(dragTouchListener)
    }

    fun updateVisibleColumns() {
        colZones[0].visibility = View.VISIBLE
        divZone2.visibility = View.VISIBLE
        colZones[1].visibility = View.VISIBLE

        val show3 = visibleZoneCount >= 3
        divZone3.visibility = if (show3) View.VISIBLE else View.GONE
        colZones[2].visibility = if (show3) View.VISIBLE else View.GONE

        val show4 = visibleZoneCount >= 4
        divZone4.visibility = if (show4) View.VISIBLE else View.GONE
        colZones[3].visibility = if (show4) View.VISIBLE else View.GONE
    }

    fun updateScoresDisplay() {
        val density = resources.displayMetrics.density
        for (i in 0..3) {
            badges[i].text = ScoreboardManager.getGroupName(i)
            scores[i].text = ScoreboardManager.getScore(i).toString()
            val isLeader = ScoreboardManager.isLeader(i, visibleZoneCount)
            leaders[i].visibility = if (isLeader) View.VISIBLE else View.GONE
            colZones[i].background = if (isLeader) {
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 10f * density
                    setColor(Color.parseColor("#1A2642"))
                    setStroke((1.5f * density).toInt().coerceAtLeast(1), Color.parseColor("#FBBF24"))
                }
            } else {
                null
            }
        }
    }
}
