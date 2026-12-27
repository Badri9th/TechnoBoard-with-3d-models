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
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import com.techno.whiteboard.R

data class SidePopoverOption(
    val title: String,
    val iconRes: Int,
    val iconTint: Int = Color.parseColor("#CBD5E1"),
    val badgeText: String? = null,
    val isSelected: Boolean = false,
    val isDanger: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Renders sleek, modern obsidian glass flyout popovers anchored directly beside a tapped
 * side-toolbar icon, with a directional pointer arrow, screen-edge clamping, and clean
 * active-state lifecycle callbacks.
 */
object SideToolbarPopoverHelper {

    fun showList(
        context: Context,
        anchor: View,
        headerTitle: String,
        options: List<SidePopoverOption>,
        dockedLeft: Boolean,
        widthDp: Int = 188,
        onDismiss: (() -> Unit)? = null
    ): PopupWindow {
        val inflater = LayoutInflater.from(context)
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val density = context.resources.displayMetrics.density
        var popupRef: PopupWindow? = null

        for (opt in options) {
            val row = inflater.inflate(R.layout.item_side_popover_row, list, false)
            val iconBox = row.findViewById<View>(R.id.flSidePopoverIconBox)
            val ivIcon = row.findViewById<ImageView>(R.id.ivSidePopoverIcon)
            val tvTitle = row.findViewById<TextView>(R.id.tvSidePopoverTitle)
            val tvBadge = row.findViewById<TextView>(R.id.tvSidePopoverBadge)
            val ivCheck = row.findViewById<ImageView>(R.id.ivSidePopoverCheck)

            row.setBackgroundResource(
                when {
                    opt.isDanger -> R.drawable.bg_side_popover_row_danger
                    opt.isSelected -> R.drawable.bg_side_popover_row_active
                    else -> R.drawable.bg_side_popover_row
                }
            )
            iconBox.background = GradientDrawable().apply {
                setColor(
                    when {
                        opt.isDanger -> Color.parseColor("#2EEF4444")
                        opt.isSelected -> Color.parseColor("#2E38BDF8")
                        else -> Color.parseColor("#1AFFFFFF")
                    }
                )
                cornerRadius = 7f * density
            }
            ivIcon.setImageResource(opt.iconRes)
            ivIcon.setColorFilter(
                when {
                    opt.isDanger -> Color.parseColor("#F87171")
                    opt.isSelected -> Color.parseColor("#38BDF8")
                    else -> opt.iconTint
                }
            )
            tvTitle.text = opt.title
            tvTitle.setTextColor(
                when {
                    opt.isDanger -> Color.parseColor("#FCA5A5")
                    opt.isSelected -> Color.WHITE
                    else -> Color.parseColor("#E2E8F0")
                }
            )

            if (!opt.badgeText.isNullOrBlank()) {
                tvBadge.text = opt.badgeText
                tvBadge.background = GradientDrawable().apply {
                    setColor(Color.parseColor("#1FFFFFFF"))
                    cornerRadius = 5f * density
                }
                tvBadge.visibility = View.VISIBLE
            } else {
                tvBadge.visibility = View.GONE
            }
            ivCheck.visibility = if (opt.isSelected) View.VISIBLE else View.GONE

            row.setOnClickListener {
                popupRef?.dismiss()
                opt.onClick()
            }
            list.addView(row)
        }

        val popup = showCustom(
            context = context,
            anchor = anchor,
            headerTitle = headerTitle,
            contentView = list,
            dockedLeft = dockedLeft,
            cardWidthDp = widthDp,
            onDismiss = onDismiss
        )
        popupRef = popup
        return popup
    }

    fun showCustom(
        context: Context,
        anchor: View,
        headerTitle: String,
        contentView: View,
        dockedLeft: Boolean,
        cardWidthDp: Int = 224,
        onDismiss: (() -> Unit)? = null
    ): PopupWindow {
        val dm = context.resources.displayMetrics
        val density = dm.density
        val inflater = LayoutInflater.from(context)
        val root = inflater.inflate(R.layout.popup_side_popover, null)

        val card = root.findViewById<LinearLayout>(R.id.llPopoverCard)
        val tvHeader = root.findViewById<TextView>(R.id.tvPopoverHeader)
        val flContent = root.findViewById<FrameLayout>(R.id.flPopoverContent)
        val arrowLeft = root.findViewById<ImageView>(R.id.ivPopoverArrowLeft)
        val arrowRight = root.findViewById<ImageView>(R.id.ivPopoverArrowRight)

        val cardWidthPx = (cardWidthDp * density).toInt().coerceAtMost((dm.widthPixels * 0.82f).toInt())
        card.layoutParams = (card.layoutParams as LinearLayout.LayoutParams).apply {
            width = cardWidthPx
        }
        tvHeader.text = headerTitle.uppercase()
        flContent.removeAllViews()
        flContent.addView(contentView)

        val arrowW = (8 * density).toInt()
        val arrowH = (14 * density).toInt()
        if (dockedLeft) {
            arrowLeft.visibility = View.VISIBLE
            arrowRight.visibility = View.GONE
        } else {
            arrowLeft.visibility = View.GONE
            arrowRight.visibility = View.VISIBLE
        }

        val totalW = cardWidthPx + arrowW
        val popupWindow = PopupWindow(
            root,
            totalW,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 24f * density
            setOnDismissListener { onDismiss?.invoke() }
        }

        root.measure(
            View.MeasureSpec.makeMeasureSpec(totalW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupH = root.measuredHeight
        val anchorRect = Rect()
        val gotRect = anchor.getGlobalVisibleRect(anchorRect)
        val gap = (10 * density).toInt()
        val margin = (10 * density).toInt()

        val targetX: Int
        val targetY: Int
        if (gotRect) {
            targetX = if (dockedLeft) {
                (anchorRect.right + gap).coerceAtMost((dm.widthPixels - totalW - margin).coerceAtLeast(margin))
            } else {
                (anchorRect.left - totalW - gap).coerceAtLeast(margin)
            }
            val rawY = anchorRect.centerY() - (popupH / 2)
            targetY = rawY.coerceIn(margin, (dm.heightPixels - popupH - margin).coerceAtLeast(margin))

            val arrowTop = (anchorRect.centerY() - targetY - arrowH / 2)
                .coerceIn((12 * density).toInt(), (popupH - arrowH - (12 * density).toInt()).coerceAtLeast((12 * density).toInt()))
            val activeArrow = if (dockedLeft) arrowLeft else arrowRight
            activeArrow.layoutParams = (activeArrow.layoutParams as LinearLayout.LayoutParams).apply {
                topMargin = arrowTop
            }
        } else {
            targetX = margin
            targetY = margin
        }

        root.alpha = 0f
        root.translationX = if (dockedLeft) (-8f * density) else (8f * density)
        popupWindow.showAtLocation(anchor.rootView, Gravity.NO_GRAVITY, targetX, targetY)
        root.animate()
            .alpha(1f)
            .translationX(0f)
            .setDuration(150L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        return popupWindow
    }

    /**
     * Anchors a sleek obsidian glass popover directly beneath a top-toolbar icon with a crisp
     * upward-pointing arrow aligned to the tapped button and screen-edge clamping.
     */
    fun showBelowTopBar(
        context: Context,
        anchor: View,
        headerTitle: String,
        contentView: View,
        cardWidthDp: Int = 236,
        onDismiss: (() -> Unit)? = null
    ): PopupWindow {
        val dm = context.resources.displayMetrics
        val density = dm.density
        val cardWidthPx = (cardWidthDp * density).toInt().coerceAtMost((dm.widthPixels * 0.88f).toInt())

        val wrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val arrowW = (14 * density).toInt()
        val arrowH = (8 * density).toInt()
        val arrowUp = ImageView(context).apply {
            setImageResource(R.drawable.ic_popover_arrow_up)
            layoutParams = LinearLayout.LayoutParams(arrowW, arrowH)
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_side_popover_panel)
            val p = (10 * density).toInt()
            setPadding(p, (8 * density).toInt(), p, p)
            layoutParams = LinearLayout.LayoutParams(cardWidthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val tvHeader = TextView(context).apply {
            text = headerTitle.uppercase()
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 9.5f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            setPadding((2 * density).toInt(), 0, 0, (7 * density).toInt())
        }
        card.addView(tvHeader)
        card.addView(contentView)
        wrapper.addView(arrowUp)
        wrapper.addView(card)

        val popupWindow = PopupWindow(
            wrapper,
            cardWidthPx,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 24f * density
            setOnDismissListener { onDismiss?.invoke() }
        }

        wrapper.measure(
            View.MeasureSpec.makeMeasureSpec(cardWidthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupH = wrapper.measuredHeight
        val anchorRect = Rect()
        val gotRect = anchor.getGlobalVisibleRect(anchorRect)
        val margin = (10 * density).toInt()
        val gap = (6 * density).toInt()

        val targetX: Int
        val targetY: Int
        if (gotRect) {
            targetX = (anchorRect.centerX() - cardWidthPx / 2)
                .coerceIn(margin, (dm.widthPixels - cardWidthPx - margin).coerceAtLeast(margin))
            targetY = (anchorRect.bottom + gap)
                .coerceIn(margin, (dm.heightPixels - popupH - margin).coerceAtLeast(margin))
            val arrowLeft = (anchorRect.centerX() - targetX - arrowW / 2)
                .coerceIn((14 * density).toInt(), (cardWidthPx - arrowW - (14 * density).toInt()).coerceAtLeast((14 * density).toInt()))
            arrowUp.layoutParams = (arrowUp.layoutParams as LinearLayout.LayoutParams).apply {
                leftMargin = arrowLeft
            }
        } else {
            targetX = margin
            targetY = margin
        }

        wrapper.alpha = 0f
        wrapper.translationY = -7f * density
        popupWindow.showAtLocation(anchor.rootView, Gravity.NO_GRAVITY, targetX, targetY)
        wrapper.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(140L)
            .setInterpolator(DecelerateInterpolator())
            .start()
        return popupWindow
    }
}
