package com.techno.whiteboard.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import com.techno.whiteboard.R

data class TopDropdownOption(
    val title: String,
    val subtitle: String? = null,
    val iconRes: Int? = null,
    val iconTint: Int = Color.parseColor("#38BDF8"),
    val dotColor: Int? = null,
    val badgeText: String? = null,
    val badgeColor: Int = Color.parseColor("#38BDF8"),
    val isSelected: Boolean = false,
    val isDanger: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Renders cohesive, modern dark glass dropdown menus for the Top Toolbar (and sidebar split/score triggers),
 * handling screen-edge clamping and scaled parent view anchoring cleanly.
 */
object TopToolbarDropdownHelper {

    fun show(
        context: Context,
        anchor: View,
        headerTitle: String,
        options: List<TopDropdownOption>,
        widthDp: Int = 216,
        sidewaysFromLeft: Boolean? = null
    ) {
        val dm = context.resources.displayMetrics
        val density = dm.density
        val inflater = LayoutInflater.from(context)
        val root = inflater.inflate(R.layout.popup_top_dropdown, null)

        val tvHeader = root.findViewById<TextView>(R.id.tvDropdownHeader)
        tvHeader.text = headerTitle.uppercase()

        val container = root.findViewById<LinearLayout>(R.id.llDropdownItems)
        val menuWidthPx = (widthDp * density).toInt()
        val popupWindow = PopupWindow(
            root,
            menuWidthPx,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 22f * density
        }

        for (opt in options) {
            val row = inflater.inflate(R.layout.item_top_dropdown_row, container, false)
            val iconBox = row.findViewById<View>(R.id.flDropdownIconContainer)
            val ivIcon = row.findViewById<ImageView>(R.id.ivDropdownIcon)
            val viewDot = row.findViewById<View>(R.id.viewDropdownDot)
            val tvTitle = row.findViewById<TextView>(R.id.tvDropdownTitle)
            val tvSubtitle = row.findViewById<TextView>(R.id.tvDropdownSubtitle)
            val tvBadge = row.findViewById<TextView>(R.id.tvDropdownBadge)
            val ivCheck = row.findViewById<ImageView>(R.id.ivDropdownCheck)

            when {
                opt.isDanger -> {
                    row.setBackgroundResource(R.drawable.bg_side_popover_row_danger)
                }
                opt.isSelected -> {
                    row.setBackgroundResource(R.drawable.bg_side_popover_row_active)
                }
                else -> {
                    row.setBackgroundResource(R.drawable.bg_side_popover_row)
                }
            }

            // Icon / color dot container styling
            val iconBgColor = when {
                opt.isDanger -> Color.parseColor("#2EEF4444")
                opt.isSelected -> Color.parseColor("#2E38BDF8")
                else -> Color.parseColor("#1AFFFFFF")
            }
            iconBox.background = GradientDrawable().apply {
                setColor(iconBgColor)
                cornerRadius = 7f * density
            }

            if (opt.dotColor != null) {
                ivIcon.visibility = View.GONE
                viewDot.visibility = View.VISIBLE
                viewDot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(opt.dotColor)
                    setStroke((1.5f * density).toInt().coerceAtLeast(1), Color.WHITE)
                }
            } else if (opt.iconRes != null) {
                viewDot.visibility = View.GONE
                ivIcon.visibility = View.VISIBLE
                ivIcon.setImageResource(opt.iconRes)
                ivIcon.setColorFilter(if (opt.isDanger) Color.parseColor("#EF4444") else opt.iconTint)
            } else {
                iconBox.visibility = View.GONE
            }

            tvTitle.text = opt.title
            tvTitle.setTextColor(
                when {
                    opt.isDanger -> Color.parseColor("#F87171")
                    opt.isSelected -> Color.parseColor("#FFFFFF")
                    else -> Color.parseColor("#E2E8F0")
                }
            )

            if (!opt.subtitle.isNullOrBlank()) {
                tvSubtitle.text = opt.subtitle
                tvSubtitle.visibility = View.VISIBLE
            } else {
                tvSubtitle.visibility = View.GONE
            }

            if (!opt.badgeText.isNullOrBlank()) {
                tvBadge.text = opt.badgeText
                tvBadge.setTextColor(opt.badgeColor)
                tvBadge.background = GradientDrawable().apply {
                    setColor(Color.argb(38, Color.red(opt.badgeColor), Color.green(opt.badgeColor), Color.blue(opt.badgeColor)))
                    cornerRadius = 6f * density
                }
                tvBadge.visibility = View.VISIBLE
            } else {
                tvBadge.visibility = View.GONE
            }

            ivCheck.visibility = if (opt.isSelected) View.VISIBLE else View.GONE

            row.setOnClickListener {
                popupWindow.dismiss()
                opt.onClick()
            }
            container.addView(row)
        }

        root.measure(
            View.MeasureSpec.makeMeasureSpec(menuWidthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val menuH = root.measuredHeight
        val anchorRect = Rect()
        val gotRect = anchor.getGlobalVisibleRect(anchorRect)
        val margin = (10 * density).toInt()
        val gap = (8 * density).toInt()
        val screenW = dm.widthPixels
        val screenH = dm.heightPixels

        if (!gotRect) {
            popupWindow.showAsDropDown(anchor, 0, gap)
            return
        }

        val targetX: Int
        val targetY: Int
        if (sidewaysFromLeft != null) {
            targetX = if (sidewaysFromLeft) {
                (anchorRect.right + gap).coerceIn(margin, (screenW - menuWidthPx - margin).coerceAtLeast(margin))
            } else {
                (anchorRect.left - menuWidthPx - gap).coerceIn(margin, (screenW - menuWidthPx - margin).coerceAtLeast(margin))
            }
            targetY = anchorRect.top.coerceIn(margin, (screenH - menuH - margin).coerceAtLeast(margin))
        } else {
            targetX = (anchorRect.centerX() - menuWidthPx / 2)
                .coerceIn(margin, (screenW - menuWidthPx - margin).coerceAtLeast(margin))
            targetY = (anchorRect.bottom + gap)
                .coerceIn(margin, (screenH - menuH - margin).coerceAtLeast(margin))
        }

        root.alpha = 0f
        root.translationY = -6f * density
        popupWindow.showAtLocation(anchor, Gravity.NO_GRAVITY, targetX, targetY)
        root.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(140L)
            .setInterpolator(android.view.animation.DecelerateInterpolator())
            .start()
    }
}
