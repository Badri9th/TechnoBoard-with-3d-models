package com.techno.whiteboard.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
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

    private val llZoneScoreboardRoot: LinearLayout
    private val tvZoneBadge: TextView
    private val ivZoneLeader: ImageView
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
        if (ScoreboardManager.lastScoredZoneIndex == zoneIndex && ScoreboardManager.lastScoreDelta != 0) {
            animateScorePop()
        }
    }

    init {
        LayoutInflater.from(context).inflate(R.layout.view_zone_scoreboard, this, true)

        llZoneScoreboardRoot = findViewById(R.id.llZoneScoreboardRoot)
        tvZoneBadge = findViewById(R.id.tvZoneBadge)
        ivZoneLeader = findViewById(R.id.ivZoneLeader)
        tvZoneScore = findViewById(R.id.tvZoneScore)
        btnZoneMinus = findViewById(R.id.btnZoneMinus)
        btnZonePlus = findViewById(R.id.btnZonePlus)
        btnZoneReset = findViewById(R.id.btnZoneReset)

        btnZonePlus.setOnClickListener {
            ScoreboardManager.incrementScore(zoneIndex, 1)
        }
        btnZonePlus.setOnLongClickListener {
            ScoreboardManager.incrementScore(zoneIndex, 5)
            true
        }

        btnZoneMinus.setOnClickListener {
            ScoreboardManager.decrementScore(zoneIndex, 1)
        }

        btnZoneReset.setOnClickListener { v ->
            showQuickMenu(v)
        }

        tvZoneBadge.setOnClickListener {
            showRenameDialog()
        }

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

    private fun animateScorePop() {
        tvZoneScore.animate().cancel()
        tvZoneScore.scaleX = 1.35f
        tvZoneScore.scaleY = 1.35f
        tvZoneScore.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(220)
            .start()
    }

    private fun showRenameDialog() {
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val input = EditText(context).apply {
            setText(ScoreboardManager.getGroupName(zoneIndex))
            setSelection(text.length)
            hint = "Group or student name"
            setSingleLine(true)
        }
        val wrapper = FrameLayout(context).apply {
            setPadding(pad, (8 * density).toInt(), pad, 0)
            addView(input)
        }
        AlertDialog.Builder(context)
            .setTitle("Rename ${ScoreboardManager.getGroupName(zoneIndex)}")
            .setView(wrapper)
            .setPositiveButton("Save") { _, _ ->
                ScoreboardManager.setGroupName(zoneIndex, input.text.toString())
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showQuickMenu(anchor: View) {
        val popup = PopupMenu(context, anchor)
        val name = ScoreboardManager.getGroupName(zoneIndex)
        popup.menu.add(0, 1, 0, "+5 Points to $name")
        popup.menu.add(0, 2, 1, "Rename $name")
        popup.menu.add(0, 3, 2, "Reset $name (0)")
        popup.menu.add(0, 4, 3, "Reset All Groups")
        popup.menu.add(0, 5, 4, "Switch to Unified Board")
        popup.menu.add(0, 6, 5, "Hide Scoreboard")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> ScoreboardManager.incrementScore(zoneIndex, 5)
                2 -> showRenameDialog()
                3 -> ScoreboardManager.resetScore(zoneIndex)
                4 -> ScoreboardManager.resetAllScores()
                5 -> {
                    ScoreboardManager.setScoreboardMode(ScoreboardMode.UNIFIED)
                    onSwitchToUnifiedRequested?.invoke()
                }
                6 -> {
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
                        x = (event.rawX + dX).coerceIn(bounds.minX, bounds.maxX)
                        y = (event.rawY + dY).coerceIn(bounds.minY, bounds.maxY)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (!isDragging) {
                        if (v == tvZoneBadge) {
                            showRenameDialog()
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
        llZoneScoreboardRoot.setOnTouchListener(dragTouchListener)
    }

    fun updateZoneDisplay() {
        val density = resources.displayMetrics.density
        val zoneColor = ScoreboardManager.zoneColors.getOrElse(zoneIndex) { Color.GRAY }
        val isLeader = ScoreboardManager.isLeader(zoneIndex)

        val badgeBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 8f * density
            setColor(zoneColor)
        }
        tvZoneBadge.background = badgeBg
        tvZoneBadge.text = ScoreboardManager.getGroupName(zoneIndex)

        val rootBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 14f * density
            setColor(Color.parseColor("#F20B132B"))
            setStroke(
                ((if (isLeader) 1.75f else 1.2f) * density).toInt().coerceAtLeast(2),
                if (isLeader) Color.parseColor("#FBBF24") else zoneColor
            )
        }
        llZoneScoreboardRoot.background = rootBg

        ivZoneLeader.visibility = if (isLeader) View.VISIBLE else View.GONE
        tvZoneScore.text = ScoreboardManager.getScore(zoneIndex).toString()
    }
}
