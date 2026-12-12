package com.techno.whiteboard.ui

import android.app.Dialog
import android.content.Context
import android.view.View
import android.view.ViewGroup
import kotlin.math.abs
import kotlin.math.min

/**
 * Computes consistent proportional UI scaling across phones, tablets, and large 75" smartboards,
 * parses user percentage inputs, scales dialogs proportionally, and resolves left/right
 * top/middle/bottom docking zones for the floating global toolbar.
 */
object UiScaleHelper {

    private const val BASELINE_WIDTH_DP = 780f
    private const val BASELINE_HEIGHT_DP = 360f
    private const val MIN_UI_SCALE = 0.85f
    private const val MAX_UI_SCALE = 2.40f

    fun computeResponsiveScale(context: Context): Float {
        val dm = context.resources.displayMetrics
        return computeResponsiveScale(dm.widthPixels, dm.heightPixels, dm.density)
    }

    fun computeResponsiveScale(widthPx: Int, heightPx: Int, density: Float): Float {
        if (widthPx <= 0 || heightPx <= 0 || density <= 0f) return 1.0f
        val widthDp = widthPx / density
        val heightDp = heightPx / density
        val shortEdgeDp = min(widthDp, heightDp)
        val rawScale = min(widthDp / BASELINE_WIDTH_DP, heightDp / BASELINE_HEIGHT_DP)
        // Only scale UP > 1.0f on genuine tablet / smartboard displays (short edge >= 540dp);
        // keep phones (even with low override DPI like 249dpi) at 1.0f unless ultra-narrow.
        if (shortEdgeDp < 540f) {
            return rawScale.coerceIn(MIN_UI_SCALE, 1.0f)
        }
        return rawScale.coerceIn(MIN_UI_SCALE, MAX_UI_SCALE)
    }

    /**
     * Scales a base dialog size (designed at 780x360dp reference) proportionally to the display,
     * clamping safely inside the available screen bounds.
     */
    fun computeScaledDialogSizePx(
        context: Context,
        baseWidthDp: Int,
        baseHeightDp: Int,
        maxWidthFraction: Float = 0.94f,
        maxHeightFraction: Float = 0.90f
    ): Pair<Int, Int> {
        val dm = context.resources.displayMetrics
        val scale = computeResponsiveScale(dm.widthPixels, dm.heightPixels, dm.density)
        val targetW = (baseWidthDp * dm.density * scale).toInt()
            .coerceAtMost((dm.widthPixels * maxWidthFraction).toInt())
        val targetH = (baseHeightDp * dm.density * scale).toInt()
            .coerceAtMost((dm.heightPixels * maxHeightFraction).toInt())
        return Pair(targetW, targetH)
    }

    /**
     * Enlarges/shrinks a dialog's window AND scales its root child view proportionally
     * so typography, buttons, and cards maintain the same screen proportion on phones, tablets, and 75" boards.
     */
    fun applyDialogRootZoom(
        dialog: Dialog,
        baseWidthDp: Int? = null,
        baseHeightDp: Int? = null,
        maxWidthFraction: Float = 0.94f,
        maxHeightFraction: Float = 0.90f
    ) {
        val scale = computeResponsiveScale(dialog.context)
        val dm = dialog.context.resources.displayMetrics
        val contentContainer = dialog.findViewById<ViewGroup>(android.R.id.content) ?: return
        val rootChild = contentContainer.getChildAt(0) ?: return

        if (baseWidthDp != null && baseHeightDp != null) {
            val baseW = (baseWidthDp * dm.density).toInt().coerceAtLeast(1)
            val baseH = (baseHeightDp * dm.density).toInt().coerceAtLeast(1)
            val fitScale = min(
                scale,
                min((dm.widthPixels * maxWidthFraction) / baseW,
                    (dm.heightPixels * maxHeightFraction) / baseH)
            )
            val targetW = (baseW * fitScale).toInt()
            val targetH = (baseH * fitScale).toInt()
            dialog.window?.setLayout(targetW, targetH)
            if (abs(fitScale - 1f) > 0.03f) {
                rootChild.layoutParams = rootChild.layoutParams.apply {
                    width = baseW
                    height = baseH
                }
                rootChild.pivotX = 0f
                rootChild.pivotY = 0f
                rootChild.scaleX = fitScale
                rootChild.scaleY = fitScale
            }
        } else {
            if (abs(scale - 1f) <= 0.03f) return
            val unspec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            rootChild.measure(unspec, unspec)
            val measW = rootChild.measuredWidth.coerceAtLeast(1)
            val measH = rootChild.measuredHeight.coerceAtLeast(1)
            val fitScale = min(
                scale,
                min((dm.widthPixels * maxWidthFraction) / measW,
                    (dm.heightPixels * maxHeightFraction) / measH)
            )
            val targetW = (measW * fitScale).toInt()
            val targetH = (measH * fitScale).toInt()
            dialog.window?.setLayout(targetW, targetH)
            rootChild.layoutParams = rootChild.layoutParams.apply {
                width = measW
                height = measH
            }
            rootChild.pivotX = 0f
            rootChild.pivotY = 0f
            rootChild.scaleX = fitScale
            rootChild.scaleY = fitScale
        }
    }

    /**
     * Parses a user-entered percentage number (e.g. "85" or "85%") within [minVal]..[maxVal].
     * Returns null if blank or not a valid integer.
     */
    fun parseScalePercentageInput(raw: String, minVal: Int = 25, maxVal: Int = 200): Int? {
        val cleaned = raw.trim().removeSuffix("%").trim()
        val parsed = cleaned.toIntOrNull() ?: return null
        return parsed.coerceIn(minVal, maxVal)
    }

    /**
     * Resolves (horizontalSide, verticalAlign) when dropping the global toolbar:
     * side in {"left", "right"}, verticalAlign in {"top", "middle", "bottom"}.
     */
    fun resolveToolbarDock(
        centerX: Float,
        centerY: Float,
        screenWidth: Int,
        screenHeight: Int
    ): Pair<String, String> {
        val safeW = screenWidth.coerceAtLeast(1)
        val safeH = screenHeight.coerceAtLeast(1)
        val side = if (centerX < safeW / 2f) "left" else "right"
        val valign = when {
            centerY < safeH * 0.34f -> "top"
            centerY > safeH * 0.66f -> "bottom"
            else -> "middle"
        }
        return Pair(side, valign)
    }
}
