package com.techno.whiteboard.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.techno.whiteboard.R

/**
 * Overlays `img_splash_logo` (square 1024x1024 drawable) and animates the user's exact
 * handwritten teal signature inside the whiteboard frame from left to right without ever
 * covering the blue border or the overlapping stylus/pencil icon.
 */
class SplashSignatureRevealView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Normalized bounds of the white board interior inside img_splash_logo.png (1024x1024)
    private val sigNormLeft = 0.3643f
    private val sigNormTop = 0.3193f
    private val sigNormRight = 0.6357f
    private val sigNormBottom = 0.4941f

    // Normalized progress of signature writing (0 = hidden, 1 = fully written)
    var revealProgress: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    // Optional pre-extracted white mask bitmap matching only the teal signature pixels
    private var maskBitmap: Bitmap? = null
    // Normalized X-to-Y centroid of teal pixels so a subtle stylus dot tracks the writing edge
    private var strokeMidYs: FloatArray? = null

    private val destRect = RectF()
    private val srcRect = Rect()
    private val dstSliceRect = RectF()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val nibGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#550EA5E9")
        style = Paint.Style.FILL
    }
    private val nibCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0D9488")
        style = Paint.Style.FILL
    }

    init {
        prepareSignatureMask()
    }

    private fun prepareSignatureMask() {
        try {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
            }
            val src = BitmapFactory.decodeResource(resources, R.drawable.img_splash_logo, opts)
                ?: return
            val w = src.width
            val h = src.height
            val l = (sigNormLeft * w).toInt().coerceIn(0, w - 1)
            val t = (sigNormTop * h).toInt().coerceIn(0, h - 1)
            val r = (sigNormRight * w).toInt().coerceIn(l + 1, w)
            val b = (sigNormBottom * h).toInt().coerceIn(t + 1, h)
            val cropW = r - l
            val cropH = b - t

            val mask = Bitmap.createBitmap(cropW, cropH, Bitmap.Config.ARGB_8888)
            val midYs = FloatArray(cropW) { -1f }

            for (cx in 0 until cropW) {
                var sumY = 0
                var count = 0
                for (cy in 0 until cropH) {
                    val px = src.getPixel(l + cx, t + cy)
                    val red = Color.red(px)
                    val green = Color.green(px)
                    val blue = Color.blue(px)
                    // Match only the teal handwritten signature (never blue board border or dark navy pencil)
                    val isTealSignature =
                        (green - red > 18) &&
                        (blue - red > 18) &&
                        (blue > 95) &&
                        (red < 210) &&
                        (blue - green < 45)
                    if (isTealSignature) {
                        mask.setPixel(cx, cy, Color.WHITE)
                        sumY += cy
                        count++
                    }
                }
                if (count > 0) {
                    midYs[cx] = (sumY.toFloat() / count) / cropH.toFloat()
                }
            }
            // Fill any empty columns with the nearest valid Y so the nib glides smoothly
            var lastY = 0.5f
            for (cx in 0 until cropW) {
                if (midYs[cx] < 0f) midYs[cx] = lastY else lastY = midYs[cx]
            }

            maskBitmap = mask
            strokeMidYs = midYs
            src.recycle()
        } catch (_: Throwable) {
            maskBitmap = null
            strokeMidYs = null
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val mask = maskBitmap ?: return
        if (revealProgress >= 0.999f || width <= 0 || height <= 0) return

        val mW = mask.width
        val mH = mask.height
        val sigL = width * sigNormLeft
        val sigT = height * sigNormTop
        val sigR = width * sigNormRight
        val sigB = height * sigNormBottom
        val sigW = sigR - sigL
        val sigH = sigB - sigT

        val startCol = (mW * revealProgress).toInt().coerceIn(0, mW)
        if (startCol < mW) {
            srcRect.set(startCol, 0, mW, mH)
            dstSliceRect.set(sigL + sigW * revealProgress, sigT, sigR, sigB)
            canvas.drawBitmap(mask, srcRect, dstSliceRect, paint)
        }

        // Draw subtle teal stylus nib tracking the writing edge while drawing
        if (revealProgress in 0.02f..0.98f) {
            val midYs = strokeMidYs
            val colIdx = startCol.coerceIn(0, mW - 1)
            val nibX = sigL + sigW * revealProgress
            val nibY = sigT + sigH * (midYs?.get(colIdx) ?: 0.5f)
            val rGlow = (sigH * 0.085f).coerceIn(5f, 14f)
            val rCore = (rGlow * 0.48f).coerceIn(2.5f, 6.5f)
            canvas.drawCircle(nibX, nibY, rGlow, nibGlowPaint)
            canvas.drawCircle(nibX, nibY, rCore, nibCorePaint)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        // Keep bitmap lightweight; allow GC if view is detached permanently
    }
}
