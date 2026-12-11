package com.techno.whiteboard.ui

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import kotlin.math.abs

/**
 * A draggable floating LinearLayout for the whiteboard zoom controls.
 * Supports:
 * 1. Free dragging across the whiteboard canvas.
 * 2. Swipe-left gesture detection to hide into a compact unhide button.
 * 3. Dragging into a corner to hide.
 * 4. Pass-through clicks for child buttons (+, -, 100%, reset, collapse).
 */
class DraggableZoomLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private var touchDownX = 0f
    private var touchDownY = 0f
    private var initialX = 0f
    private var initialY = 0f
    private var isDragging = false

    var onHideRequested: (() -> Unit)? = null

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = ev.rawX
                touchDownY = ev.rawY
                initialX = x
                initialY = y
                isDragging = false
                parent?.requestDisallowInterceptTouchEvent(true)

                super.dispatchTouchEvent(ev)
                // Return true so we continue to receive MOVE and UP events
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - touchDownX
                val dy = ev.rawY - touchDownY

                if (!isDragging && (abs(dx) > 10 || abs(dy) > 10)) {
                    isDragging = true
                    // Cancel pressed state on child buttons so dragging does not trigger click
                    val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                }

                if (isDragging) {
                    val parentView = parent as? View ?: return true
                    val effectiveW = width.toFloat()
                    val effectiveH = height.toFloat()
                    val maxX = (parentView.width - effectiveW).coerceAtLeast(0f)
                    val maxY = (parentView.height - effectiveH).coerceAtLeast(0f)

                    x = (initialX + dx).coerceIn(0f, maxX)
                    y = (initialY + dy).coerceIn(0f, maxY)
                    return true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (isDragging) {
                    isDragging = false
                    val totalDx = ev.rawX - touchDownX
                    val totalDy = ev.rawY - touchDownY

                    val parentView = parent as? View
                    // Swipe left gesture
                    val isSwipeLeft = totalDx < -40f && abs(totalDx) > abs(totalDy) * 0.8f

                    // Check if released near any corner
                    val isAtCorner = if (parentView != null && parentView.width > 0 && parentView.height > 0) {
                        val nearLeft = x < 80f
                        val nearRight = x > parentView.width - width - 80f
                        val nearTop = y < 80f
                        val nearBottom = y > parentView.height - height - 80f
                        (nearLeft && nearTop) || (nearLeft && nearBottom) || (nearRight && nearTop) || (nearRight && nearBottom)
                    } else false

                    if (isSwipeLeft || isAtCorner) {
                        onHideRequested?.invoke()
                    }
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}
