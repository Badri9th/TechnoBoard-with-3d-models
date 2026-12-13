package com.techno.whiteboard.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.widget.PopupMenu
import com.techno.whiteboard.R
import com.techno.whiteboard.model.ScoreboardManager
import com.techno.whiteboard.model.ScoreboardMode

class ZoneScoreboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    var zoneIndex: Int = 0
        set(value) {
            field = value
            updateZoneDisplay()
        }

    var onSwitchToUnifiedRequested: (() -> Unit)? = null
    var onCloseRequested: (() -> Unit)? = null

    private val tvZoneBadge: TextView
    private val tvZoneScore: TextView
    private val btnZoneMinus: ImageButton
    private val btnZonePlus: ImageButton
    private val btnZoneReset: ImageButton

    // Drag support inside zone
    private var dX = 0f
    private var dY = 0f
    private var isDragging = false
    private var startRawX = 0f
    private var startRawY = 0f

    private val scoreListener = {
        updateZoneDisplay()
    }

    init {
        LayoutInflater.from(context).inflate(R.layout.view_zone_scoreboard, this, true)

        tvZoneBadge = findViewById(R.id.tvZoneBadge)
        tvZoneScore = findViewById(R.id.tvZoneScore)
        btnZoneMinus = findViewById(R.id.btnZoneMinus)
        btnZonePlus = findViewById(R.id.btnZonePlus)
        btnZoneReset = findViewById(R.id.btnZoneReset)

        btnZonePlus.setOnClickListener {
            ScoreboardManager.incrementScore(zoneIndex)
        }

        btnZoneMinus.setOnClickListener {
            ScoreboardManager.decrementScore(zoneIndex)
        }

        btnZoneReset.setOnClickListener {
            ScoreboardManager.resetScore(zoneIndex)
        }

        btnZoneReset.setOnLongClickListener { v ->
            showQuickMenu(v)
            true
        }

        tvZoneBadge.setOnClickListener { v ->
            showQuickMenu(v)
        }

        // Dragging handler
        setupDragTouch()

        updateZoneDisplay()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ScoreboardManager.addScoreListener(scoreListener)
        updateZoneDisplay()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        ScoreboardManager.removeScoreListener(scoreListener)
    }

    private fun showQuickMenu(anchor: View) {
        val popup = PopupMenu(context, anchor)
        popup.menu.add(0, 1, 0, "Reset Zone ${zoneIndex + 1} Score (0)")
        popup.menu.add(0, 2, 1, "Reset All Zones (0 - 0)")
        popup.menu.add(0, 4, 2, "Hide Scoreboard")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> ScoreboardManager.resetScore(zoneIndex)
                2 -> ScoreboardManager.resetAllScores()
                4 -> {
                    ScoreboardManager.setScoreboardMode(ScoreboardMode.OFF)
                    onCloseRequested?.invoke()
                }
            }
            true
        }
        popup.show()
    }

    private fun setupDragTouch() {
        val dragTouchListener = OnTouchListener { v, event ->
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
                    val moveDist = Math.hypot((event.rawX - startRawX).toDouble(), (event.rawY - startRawY).toDouble())
                    if (moveDist > 6) {
                        isDragging = true
                        val bounds = FloatingWindowBoundsHelper.computeSafeBounds(
                            this@ZoneScoreboardView,
                            width.toFloat(),
                            height.toFloat(),
                            restrictToZoneIndex = zoneIndex
                        )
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
                        if (v == tvZoneBadge) {
                            showQuickMenu(v)
                        } else {
                            v.performClick()
                        }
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

        tvZoneBadge.setOnTouchListener(dragTouchListener)
        tvZoneScore.setOnTouchListener(dragTouchListener)
        findViewById<View>(R.id.llZoneScoreboardRoot)?.setOnTouchListener(dragTouchListener)
    }

    fun updateZoneDisplay() {
        val color = ScoreboardManager.zoneColors.getOrElse(zoneIndex) { android.graphics.Color.GRAY }
        val badgeBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 6f * resources.displayMetrics.density
            setColor(color)
        }
        tvZoneBadge.background = badgeBg
        tvZoneBadge.text = "Z${zoneIndex + 1}"
        tvZoneScore.text = ScoreboardManager.getScore(zoneIndex).toString()
    }
}
