package com.techno.whiteboard.elements

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.caverock.androidsvg.SVG
import kotlin.math.abs
import kotlin.math.max

/**
 * Rasterizes raw SVG XML strings into crisp transparent Bitmaps using AndroidSVG and adapts
 * dark monochrome icons for dark whiteboard backgrounds while preserving multi-color artwork.
 */
object SvgRasterizer {

    fun renderSvgToBitmap(svgXml: String, targetSizePx: Int = 256): Bitmap? {
        if (svgXml.isBlank()) return null
        return try {
            val svg = SVG.getFromString(svgXml)
            val safeSize = targetSizePx.coerceIn(32, 1024).toFloat()

            // Ensure valid document sizing even when SVGs specify "1em" or omit viewBox
            val docW = svg.documentWidth
            val docH = svg.documentHeight
            if (svg.documentViewBox == null && docW > 0f && docH > 0f) {
                svg.setDocumentViewBox(0f, 0f, docW, docH)
            }
            svg.setDocumentWidth(safeSize)
            svg.setDocumentHeight(safeSize)

            val bmp = Bitmap.createBitmap(safeSize.toInt(), safeSize.toInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            svg.renderToCanvas(canvas)
            ExcalidrawLibraryParser.trimTransparentBorders(bmp, 4)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Checks if non-transparent pixels in [bitmap] are uniformly monochrome dark.
     * Useful so black line/fill icons remain clearly visible when inserted onto Dark Theme boards.
     */
    fun isMonochromeDark(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return false
        val stepX = max(1, w / 32)
        val stepY = max(1, h / 32)
        var opaqueCount = 0
        var darkCount = 0
        var coloredCount = 0

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = bitmap.getPixel(x, y)
                val a = Color.alpha(px)
                if (a > 24) {
                    opaqueCount++
                    val r = Color.red(px)
                    val g = Color.green(px)
                    val b = Color.blue(px)
                    val maxC = maxOf(r, g, b)
                    val minC = minOf(r, g, b)
                    val lum = (r * 299 + g * 587 + b * 114) / 1000
                    if (maxC - minC > 35) {
                        coloredCount++
                    } else if (lum < 95) {
                        darkCount++
                    }
                }
                x += stepX
            }
            y += stepY
        }

        if (opaqueCount == 0) return false
        // Monochrome dark if negligible chromatic pixels and almost all opaque pixels are dark neutral
        return coloredCount == 0 && (darkCount.toFloat() / opaqueCount.toFloat()) >= 0.85f
    }

    /**
     * Returns a crisp white-tinted copy if [isDarkCanvas] is true and [bitmap] is monochrome dark,
     * preserving original anti-aliased alpha. Multi-color and bright icons are returned unchanged.
     */
    fun adaptBitmapForCanvasBackground(bitmap: Bitmap, isDarkCanvas: Boolean): Bitmap {
        if (!isDarkCanvas || !isMonochromeDark(bitmap)) return bitmap
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val a = (pixels[i] ushr 24) and 0xFF
            if (a > 0) {
                pixels[i] = (a shl 24) or 0x00FFFFFF
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    fun isColorDark(color: Int): Boolean {
        val lum = (Color.red(color) * 299 + Color.green(color) * 587 + Color.blue(color) * 114) / 1000
        return lum < 128
    }
}
