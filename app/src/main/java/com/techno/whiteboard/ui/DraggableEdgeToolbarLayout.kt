package com.techno.whiteboard.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.ImageButton
import android.widget.LinearLayout
import kotlin.math.hypot

/**
 * Floating global toolbar container that supports moving when the user clicks & holds
 * anywhere on the toolbar/edges (220ms) or drags from the perimeter/handle edges, while
 * preventing stray touches inside the toolbar from leaking onto the canvas behind it.
 */
class DraggableEdgeToolbarLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    var onDragEndListener: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val holdHandler = Handler(Looper.getMainLooper())
    private val holdTimeoutMs = 220L

    private var downRawX = 0f
    private var downRawY = 0f
    private var initialViewX = 0f
    private var initialViewY = 0f
    private var startedOnEdge = false
    private var isDragging = false
    private var isHoldArmed = false

    private val holdRunnable = Runnable {
        if (!isDragging) {
            isHoldArmed = true
            isDragging = true
            parent?.requestDisallowInterceptTouchEvent(true)
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            alpha = 0.88f
        }
    }

    init {
        isClickable = true
        isFocusable = true
    }

    internal fun isTouchInEdgeZone(localX: Float, localY: Float): Boolean {
        // Check clickable child buttons FIRST so top/bottom icons (Split, Background, Collapse)
        // are never swallowed by the vertical edge drag zone.
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.VISIBLE && child is ImageButton && child.isClickable) {
                if (localX >= child.left && localX <= child.right &&
                    localY >= child.top && localY <= child.bottom
                ) {
                    return false
                }
            }
        }
        val d = resources.displayMetrics.density
        val sideEdgePx = 7f * d
        val verticalEdgePx = 12f * d
        if (localX <= sideEdgePx || localX >= width - sideEdgePx) return true
        if (localY <= verticalEdgePx || localY >= height - verticalEdgePx) return true
        return true
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = ev.rawX
                downRawY = ev.rawY
                initialViewX = x
                initialViewY = y
                isDragging = false
                isHoldArmed = false
                startedOnEdge = isTouchInEdgeZone(ev.x, ev.y)
                holdHandler.removeCallbacks(holdRunnable)
                holdHandler.postDelayed(holdRunnable, holdTimeoutMs)
                // If user touched outer border/handle directly, handle drag without clicking children
                return startedOnEdge
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging || isHoldArmed) return true
                val dist = hypot(ev.rawX - downRawX, ev.rawY - downRawY)
                if (dist > touchSlop) {
                    holdHandler.removeCallbacks(holdRunnable)
                    if (startedOnEdge) {
                        isDragging = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                holdHandler.removeCallbacks(holdRunnable)
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                initialViewX = x
                initialViewY = y
                isDragging = false
                isHoldArmed = false
                startedOnEdge = isTouchInEdgeZone(event.x, event.y)
                holdHandler.removeCallbacks(holdRunnable)
                holdHandler.postDelayed(holdRunnable, holdTimeoutMs)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!isDragging && (isHoldArmed || startedOnEdge) && hypot(dx, dy) > touchSlop) {
                    holdHandler.removeCallbacks(holdRunnable)
                    isDragging = true
                    alpha = 0.88f
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (isDragging) {
                    val parentView = parent as? View
                    val maxX = ((parentView?.width ?: resources.displayMetrics.widthPixels) - width)
                        .toFloat().coerceAtLeast(0f)
                    val maxY = ((parentView?.height ?: resources.displayMetrics.heightPixels) - height)
                        .toFloat().coerceAtLeast(0f)
                    x = (initialViewX + dx).coerceIn(0f, maxX)
                    y = (initialViewY + dy).coerceIn(0f, maxY)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                holdHandler.removeCallbacks(holdRunnable)
                alpha = 1.0f
                val wasDragging = isDragging
                isDragging = false
                isHoldArmed = false
                startedOnEdge = false
                if (wasDragging) {
                    onDragEndListener?.invoke()
                }
                return true
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        holdHandler.removeCallbacks(holdRunnable)
    }
}
