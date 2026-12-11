package com.techno.whiteboard.ui

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import android.widget.TextView
import androidx.appcompat.widget.TooltipCompat
import com.techno.whiteboard.R

object TooltipHelper {

    private var activePopup: PopupWindow? = null
    private val handler = Handler(Looper.getMainLooper())

    fun setupTooltip(view: View, title: String, description: String) {
        // Standard Android tooltip for hover/accessibility
        TooltipCompat.setTooltipText(view, "$title: $description")

        // Long-press interactive HUD
        view.setOnLongClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            showTooltipPopup(v, title, description)
            true
        }
    }

    fun showTooltipPopup(anchor: View, title: String, description: String) {
        activePopup?.dismiss()

        val context = anchor.context
        val inflater = LayoutInflater.from(context)
        val popupView = inflater.inflate(R.layout.layout_tooltip_hud, null)

        val tvTitle = popupView.findViewById<TextView>(R.id.tvTooltipTitle)
        val tvDesc = popupView.findViewById<TextView>(R.id.tvTooltipDesc)

        tvTitle.text = title
        tvDesc.text = description

        val popup = PopupWindow(
            popupView,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
        }

        activePopup = popup

        try {
            val location = IntArray(2)
            anchor.getLocationOnScreen(location)
            val anchorX = location[0]
            val anchorY = location[1]

            val yOffset = if (anchorY > 180) anchorY - 130 else anchorY + anchor.height + 16
            val xOffset = (anchorX - 40).coerceAtLeast(30)
            popup.showAtLocation(anchor, Gravity.TOP or Gravity.START, xOffset, yOffset)

            handler.postDelayed({
                if (popup.isShowing) {
                    try {
                        popup.dismiss()
                    } catch (_: Exception) {}
                }
            }, 3200)
        } catch (_: Exception) {}
    }
}
