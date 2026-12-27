package com.techno.whiteboard.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import com.techno.whiteboard.R

data class SettingsDropdownItem(
    val key: String,
    val label: String,
    val swatchColor: Int? = null,
    val patternIconRes: Int? = null
)

/**
 * Sleek dark-glass dropdown menu for Settings triggers (replaces stock Android Spinner).
 * Shows live surface color swatches + mini pattern previews + active checkmark.
 */
object SettingsDropdownHelper {

    fun show(
        context: Context,
        anchor: View,
        items: List<SettingsDropdownItem>,
        selectedKey: String,
        onSelected: (SettingsDropdownItem) -> Unit
    ): PopupWindow {
        val density = context.resources.displayMetrics.density
        val inflater = LayoutInflater.from(context)

        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_side_popover_panel)
            val p = (6 * density).toInt()
            setPadding(p, p, p, p)
        }

        val popupWidth = anchor.width.coerceAtLeast((200 * density).toInt())
        val popup = PopupWindow(
            panel,
            popupWidth,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 28f * density
        }

        for (item in items) {
            val isSelected = item.key == selectedKey
            val row = inflater.inflate(R.layout.item_side_popover_row, panel, false).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (36 * density).toInt()
                ).apply {
                    topMargin = (1 * density).toInt()
                    bottomMargin = (1 * density).toInt()
                }
            }
            val iconBox = row.findViewById<View>(R.id.flSidePopoverIconBox)
            val ivIcon = row.findViewById<ImageView>(R.id.ivSidePopoverIcon)
            val tvTitle = row.findViewById<TextView>(R.id.tvSidePopoverTitle)
            val ivCheck = row.findViewById<ImageView>(R.id.ivSidePopoverCheck)

            row.setBackgroundResource(
                if (isSelected) R.drawable.bg_side_popover_row_active
                else R.drawable.bg_side_popover_row
            )

            // Render live surface swatch + pattern preview inside icon box
            iconBox.background = GradientDrawable().apply {
                setColor(item.swatchColor ?: Color.parseColor("#1E293B"))
                cornerRadius = 6f * density
                setStroke((1 * density).toInt().coerceAtLeast(1), Color.parseColor("#64748B"))
            }
            if (item.patternIconRes != null) {
                ivIcon.visibility = View.VISIBLE
                ivIcon.setImageResource(item.patternIconRes)
                val lum = item.swatchColor?.let {
                    (Color.red(it) * 299 + Color.green(it) * 587 + Color.blue(it) * 114) / 1000
                } ?: 0
                ivIcon.setColorFilter(if (lum > 160) Color.parseColor("#475569") else Color.parseColor("#CBD5E1"))
            } else {
                ivIcon.visibility = View.GONE
            }

            tvTitle.text = item.label
            tvTitle.textSize = 11.5f
            tvTitle.setTextColor(if (isSelected) Color.WHITE else Color.parseColor("#E2E8F0"))
            ivCheck.visibility = if (isSelected) View.VISIBLE else View.GONE

            row.setOnClickListener {
                popup.dismiss()
                onSelected(item)
            }
            panel.addView(row)
        }

        panel.alpha = 0f
        panel.translationY = -4f * density
        popup.showAsDropDown(anchor, 0, (4 * density).toInt())
        panel.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(140L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        return popup
    }
}
