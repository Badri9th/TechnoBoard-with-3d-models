package com.techno.whiteboard.ui

import android.view.View
import com.techno.whiteboard.MainActivity
import com.techno.whiteboard.R

object FloatingWindowBoundsHelper {
    data class Bounds(val minX: Float, val maxX: Float, val minY: Float, val maxY: Float)

    fun computeSafeBounds(view: View, effectiveW: Float, effectiveH: Float): Bounds {
        val dm = view.resources.displayMetrics
        val margin = 6f * dm.density
        val parentView = view.parent as? View
        val container = (view.context as? android.app.Activity)?.findViewById<View>(R.id.flFloatingTimerContainer)
        val host = parentView ?: container
        val loc = IntArray(2)
        host?.getLocationOnScreen(loc)
        val hostLeft = if (loc[0] > 0) loc[0] else 0
        val hostTop = if (loc[1] > 0) loc[1] else 0

        // In local coordinates of host (which start at 0), width and height are host.width and host.height.
        val parentW = if (host != null && host.width > 0) host.width.toFloat() else dm.widthPixels.toFloat()
        val parentH = if (host != null && host.height > 0) host.height.toFloat() else dm.heightPixels.toFloat()

        val baseW = if (view.width > 0) view.width.toFloat() else (effectiveW.takeIf { it > 0 } ?: (100f * dm.density))
        val baseH = if (view.height > 0) view.height.toFloat() else (effectiveH.takeIf { it > 0 } ?: (36f * dm.density))
        val requiredW = if (effectiveW > 0) effectiveW else baseW
        val requiredH = if (effectiveH > 0) effectiveH else baseH

        var minX = margin
        var maxX = (parentW - requiredW - margin).coerceAtLeast(minX)
        var minY = margin
        var maxY = (parentH - requiredH - margin).coerceAtLeast(minY)

        val root = view.rootView
        val activity = view.context as? MainActivity
        val tbSide = activity?.currentToolbarSide ?: "left"

        if (root != null) {
            // 1. Global Side/Top Vertical Toolbar (FULL SCREEN MODE)
            val globalToolbar = root.findViewById<View>(R.id.llGlobalToolbar)
            if (globalToolbar != null && globalToolbar.visibility == View.VISIBLE && globalToolbar.width > 0) {
                val tbScaleX = if (globalToolbar.scaleX > 0) globalToolbar.scaleX else 1.0f
                val tbWidth = globalToolbar.width * tbScaleX
                val isDockedLeft = (globalToolbar.x + tbWidth / 2f) < (dm.widthPixels / 2f)

                if (isDockedLeft) {
                    val tbRight = globalToolbar.x + tbWidth
                    // Only apply if global toolbar intersects host on screen
                    if (hostLeft < tbRight) {
                        val localTbRight = tbRight - hostLeft
                        minX = (localTbRight + margin).coerceIn(margin, (parentW - requiredW).coerceAtLeast(margin))
                    }
                } else {
                    val tbLeft = globalToolbar.x + globalToolbar.width * (1f - tbScaleX)
                    if (hostLeft + parentW > tbLeft) {
                        val localTbLeft = tbLeft - hostLeft
                        maxX = (localTbLeft - requiredW - margin).coerceIn(minX, (parentW - requiredW).coerceAtLeast(minX))
                    }
                }
            }

            // 2. Top Split Toolbar (SPLIT MODE)
            val splitToolbar = root.findViewById<View>(R.id.llSplitTopToolbar)
            if (splitToolbar != null && splitToolbar.visibility == View.VISIBLE && splitToolbar.height > 0) {
                val tbScaleY = if (splitToolbar.scaleY > 0) splitToolbar.scaleY else 1.0f
                val tbBottom = splitToolbar.y + (splitToolbar.height * tbScaleY)
                val localTbBottom = tbBottom - hostTop
                if (localTbBottom > 0) {
                    minY = (localTbBottom + margin).coerceIn(margin, (parentH - requiredH).coerceAtLeast(margin))
                }
            }

            // 3. Unified Bottom Toolbar (FULL CANVAS & UNIFIED SPLIT MODE)
            val bottomToolbar = root.findViewById<View>(R.id.llUnifiedBottomToolbar)
            if (bottomToolbar != null && bottomToolbar.visibility == View.VISIBLE && bottomToolbar.height > 0 && bottomToolbar.y > 0) {
                val tbScaleY = if (bottomToolbar.scaleY > 0) bottomToolbar.scaleY else 1.0f
                val tbTop = bottomToolbar.y - (bottomToolbar.height * (tbScaleY - 1f)).coerceAtLeast(0f)
                val localTbTop = tbTop - hostTop
                if (localTbTop > 0 && localTbTop < parentH) {
                    maxY = (localTbTop - requiredH - (8f * dm.density)).coerceAtLeast(minY)
                }
            } else {
                // Check if there is an in-zone split toolbar (SEPARATE TOOLBARS SPLIT MODE)
                val zoneToolbar = parentView?.findViewById<View>(R.id.splitToolbarScroll)
                if (zoneToolbar != null && zoneToolbar.visibility == View.VISIBLE && zoneToolbar.height > 0 && zoneToolbar.y > 0) {
                    val tbTop = zoneToolbar.y
                    maxY = (tbTop - requiredH - (8f * dm.density)).coerceAtLeast(minY)
                } else {
                    // Fallback safe bottom margin
                    val reservedBottom = 54f * dm.density
                    maxY = (parentH - requiredH - reservedBottom).coerceAtLeast(minY)
                }
            }
        }

        if (maxX < minX) maxX = minX
        if (maxY < minY) maxY = minY
        return Bounds(minX, maxX, minY, maxY)
    }
}
