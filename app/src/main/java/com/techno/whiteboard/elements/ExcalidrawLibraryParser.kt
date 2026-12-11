package com.techno.whiteboard.elements

import android.content.Context
import android.graphics.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class ElementItem(
    val id: String,
    val name: String,
    val category: String,
    val previewBitmap: Bitmap,
    val is3D: Boolean = false,
    val model3DId: String? = null,
    val isImported: Boolean = false
)

object ExcalidrawLibraryParser {

    private const val MAX_DIMENSION = 320f

    fun parseLibrary(context: Context, jsonStr: String, libraryName: String): List<ElementItem> {
        val result = mutableListOf<ElementItem>()
        try {
            val trimmed = jsonStr.trim()
            if (trimmed.startsWith("{")) {
                val root = JSONObject(trimmed)
                val libraryItems = root.optJSONArray("library")
                    ?: root.optJSONArray("libraryItems")
                    ?: root.optJSONArray("elements")

                if (libraryItems != null) {
                    if (root.has("elements") && !root.has("library") && !root.has("libraryItems")) {
                        // Single diagram / composite icon
                        val bmp = renderElementsToBitmap(libraryItems)
                        if (bmp != null) {
                            result.add(
                                ElementItem(
                                    id = "excal_${libraryName}_0",
                                    name = libraryName,
                                    category = libraryName,
                                    previewBitmap = bmp,
                                    is3D = false,
                                    isImported = true
                                )
                            )
                        }
                    } else {
                        parseItemsArray(libraryItems, libraryName, result)
                    }
                }
            } else if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                parseItemsArray(arr, libraryName, result)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }

    private fun parseItemsArray(itemsArray: JSONArray, libraryName: String, result: MutableList<ElementItem>) {
        for (i in 0 until itemsArray.length()) {
            val itemObj = itemsArray.opt(i) ?: continue
            val elements = when (itemObj) {
                is JSONArray -> itemObj
                is JSONObject -> {
                    itemObj.optJSONArray("elements")
                        ?: if (itemObj.has("type")) {
                            JSONArray().apply { put(itemObj) }
                        } else JSONArray()
                }
                else -> JSONArray()
            }

            if (elements.length() > 0) {
                var name = ""
                if (itemObj is JSONObject) {
                    name = itemObj.optString("name", itemObj.optString("title", ""))
                }
                if (name.isEmpty()) {
                    // Check if any element inside has text
                    for (j in 0 until elements.length()) {
                        val el = elements.optJSONObject(j) ?: continue
                        if (el.optString("type") == "text") {
                            val text = el.optString("text", "").trim()
                            if (text.isNotEmpty()) {
                                name = text
                                break
                            }
                        }
                    }
                }
                if (name.isEmpty()) {
                    name = "$libraryName #${i + 1}"
                }

                val bmp = renderElementsToBitmap(elements)
                if (bmp != null) {
                    result.add(
                        ElementItem(
                            id = "excal_${libraryName}_$i",
                            name = name,
                            category = libraryName,
                            previewBitmap = bmp,
                            is3D = false,
                            isImported = true
                        )
                    )
                }
            }
        }
    }

    fun renderElementsToBitmap(elements: JSONArray): Bitmap? {
        if (elements.length() == 0) return null

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE
        var hasValidElement = false

        // First pass: find precise bounds of all elements
        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            if (el.optBoolean("isDeleted", false)) continue

            val x = el.optDouble("x", 0.0).toFloat()
            val y = el.optDouble("y", 0.0).toFloat()
            val w = el.optDouble("width", 0.0).toFloat()
            val h = el.optDouble("height", 0.0).toFloat()

            val points = el.optJSONArray("points")
            if (points != null && points.length() > 0) {
                for (p in 0 until points.length()) {
                    val pt = points.optJSONArray(p) ?: continue
                    val px = x + pt.optDouble(0, 0.0).toFloat()
                    val py = y + pt.optDouble(1, 0.0).toFloat()
                    minX = minOf(minX, px)
                    minY = minOf(minY, py)
                    maxX = maxOf(maxX, px)
                    maxY = maxOf(maxY, py)
                    hasValidElement = true
                }
            } else {
                val x1 = minOf(x, x + w)
                val x2 = maxOf(x, x + w)
                val y1 = minOf(y, y + h)
                val y2 = maxOf(y, y + h)
                minX = minOf(minX, x1)
                minY = minOf(minY, y1)
                maxX = maxOf(maxX, x2)
                maxY = maxOf(maxY, y2)
                hasValidElement = true
            }
        }

        if (!hasValidElement) return null

        val elW = (maxX - minX).coerceAtLeast(10f)
        val elH = (maxY - minY).coerceAtLeast(10f)

        // Scale dynamically so the bitmap tightly matches the actual aspect ratio
        val scale = minOf(MAX_DIMENSION / elW, MAX_DIMENSION / elH).coerceIn(1.0f, 6.0f)
        val padding = 8f
        val bmpW = (elW * scale + padding * 2).toInt().coerceIn(32, 900)
        val bmpH = (elH * scale + padding * 2).toInt().coerceIn(32, 900)

        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val offsetX = padding - minX * scale
        val offsetY = padding - minY * scale

        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            if (el.optBoolean("isDeleted", false)) continue

            val type = el.optString("type", "rectangle")
            val x = el.optDouble("x", 0.0).toFloat()
            val y = el.optDouble("y", 0.0).toFloat()
            val w = el.optDouble("width", 0.0).toFloat()
            val h = el.optDouble("height", 0.0).toFloat()

            val strokeColorStr = el.optString("strokeColor", "#E2E8F0")
            var strokeColor = parseHexColor(strokeColorStr, Color.parseColor("#E2E8F0"))
            val bgColorStr = el.optString("backgroundColor", "transparent")
            val hasFill = bgColorStr != "transparent" && bgColorStr.isNotEmpty()
            val fillColor = if (hasFill) parseHexColor(bgColorStr, Color.TRANSPARENT) else Color.TRANSPARENT

            // If stroke is dark (pure black or dark charcoal) AND there is no fill (or fill is transparent),
            // brighten the stroke to #F1F5F9 so it is clearly visible against the dark card and dark whiteboard!
            if (!hasFill) {
                val lum = Color.red(strokeColor) * 0.299 + Color.green(strokeColor) * 0.587 + Color.blue(strokeColor) * 0.114
                if (lum < 45.0) {
                    strokeColor = Color.parseColor("#F1F5F9")
                }
            }

            val strokeWidth = el.optDouble("strokeWidth", 2.0).toFloat().coerceIn(1.5f, 6f)

            strokePaint.color = strokeColor
            strokePaint.strokeWidth = strokeWidth
            fillPaint.color = fillColor

            val rect = RectF(minOf(x, x + w), minOf(y, y + h), maxOf(x, x + w), maxOf(y, y + h))

            when (type) {
                "rectangle" -> {
                    val roundness = el.optJSONObject("roundness")
                    if (hasFill) {
                        if (roundness != null) canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
                        else canvas.drawRect(rect, fillPaint)
                    }
                    if (roundness != null) canvas.drawRoundRect(rect, 8f, 8f, strokePaint)
                    else canvas.drawRect(rect, strokePaint)
                }
                "ellipse" -> {
                    if (hasFill) canvas.drawOval(rect, fillPaint)
                    canvas.drawOval(rect, strokePaint)
                }
                "diamond" -> {
                    val cx = (rect.left + rect.right) / 2f
                    val cy = (rect.top + rect.bottom) / 2f
                    val path = Path().apply {
                        moveTo(cx, rect.top)
                        lineTo(rect.right, cy)
                        lineTo(cx, rect.bottom)
                        lineTo(rect.left, cy)
                        close()
                    }
                    if (hasFill) canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                }
                "line", "arrow", "draw", "freedraw" -> {
                    val points = el.optJSONArray("points")
                    if (points != null && points.length() > 1) {
                        val path = Path()
                        val p0 = points.optJSONArray(0)
                        if (p0 != null) {
                            path.moveTo(x + p0.optDouble(0, 0.0).toFloat(), y + p0.optDouble(1, 0.0).toFloat())
                        }
                        for (p in 1 until points.length()) {
                            val pt = points.optJSONArray(p) ?: continue
                            path.lineTo(x + pt.optDouble(0, 0.0).toFloat(), y + pt.optDouble(1, 0.0).toFloat())
                        }
                        if (hasFill && points.length() > 2) {
                            canvas.drawPath(path, fillPaint)
                        }
                        canvas.drawPath(path, strokePaint)

                        // Arrow head for arrow
                        if (type == "arrow" && points.length() >= 2) {
                            val lastIdx = points.length() - 1
                            val pPrev = points.optJSONArray(lastIdx - 1)
                            val pLast = points.optJSONArray(lastIdx)
                            if (pPrev != null && pLast != null) {
                                val x1 = x + pPrev.optDouble(0, 0.0).toFloat()
                                val y1 = y + pPrev.optDouble(1, 0.0).toFloat()
                                val x2 = x + pLast.optDouble(0, 0.0).toFloat()
                                val y2 = y + pLast.optDouble(1, 0.0).toFloat()
                                drawArrowHead(canvas, x1, y1, x2, y2, strokePaint)
                            }
                        }
                    }
                }
                "text" -> {
                    val text = el.optString("text", "")
                    if (text.isNotEmpty()) {
                        val fontSize = el.optDouble("fontSize", 16.0).toFloat().coerceIn(12f, 32f)
                        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = strokeColor
                            textSize = fontSize
                            typeface = Typeface.DEFAULT_BOLD
                        }
                        canvas.drawText(text, x, y + fontSize, textPaint)
                    }
                }
            }
        }
        canvas.restore()

        // Auto-trim transparent outer borders for a tight, crisp bounding box
        return trimTransparentBorders(bmp, paddingPx = 4)
    }

    fun trimTransparentBorders(bitmap: Bitmap, paddingPx: Int = 4): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 4 || height <= 4) return bitmap

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val color = pixels[rowOffset + x]
                // Alpha threshold > 15
                if ((color ushr 24) > 15) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        // If entire image is empty / transparent
        if (maxX < minX || maxY < minY) {
            return bitmap
        }

        val cropLeft = (minX - paddingPx).coerceAtLeast(0)
        val cropTop = (minY - paddingPx).coerceAtLeast(0)
        val cropRight = (maxX + paddingPx).coerceAtMost(width - 1)
        val cropBottom = (maxY + paddingPx).coerceAtMost(height - 1)

        val cropW = cropRight - cropLeft + 1
        val cropH = cropBottom - cropTop + 1

        if (cropW <= 0 || cropH <= 0 || (cropW == width && cropH == height)) {
            return bitmap
        }

        return Bitmap.createBitmap(bitmap, cropLeft, cropTop, cropW, cropH)
    }

    private fun drawArrowHead(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, paint: Paint) {
        val angle = atan2(y2 - y1, x2 - x1)
        val arrowLen = 14f
        val arrowAngle = Math.PI / 6.0 // 30 degrees

        val path = Path().apply {
            moveTo(x2, y2)
            lineTo(
                (x2 - arrowLen * cos(angle - arrowAngle)).toFloat(),
                (y2 - arrowLen * sin(angle - arrowAngle)).toFloat()
            )
            moveTo(x2, y2)
            lineTo(
                (x2 - arrowLen * cos(angle + arrowAngle)).toFloat(),
                (y2 - arrowLen * sin(angle + arrowAngle)).toFloat()
            )
        }
        canvas.drawPath(path, paint)
    }

    private fun parseHexColor(colorStr: String, fallback: Int): Int {
        if (colorStr.isEmpty() || colorStr == "transparent") return Color.TRANSPARENT
        return try {
            if (colorStr.startsWith("#")) {
                when (colorStr.length) {
                    4 -> { // #fff -> #ffffff
                        val r = colorStr[1]
                        val g = colorStr[2]
                        val b = colorStr[3]
                        Color.parseColor("#$r$r$g$g$b$b")
                    }
                    5 -> { // #ffff -> #ffffffff
                        val r = colorStr[1]
                        val g = colorStr[2]
                        val b = colorStr[3]
                        val a = colorStr[4]
                        Color.parseColor("#$a$a$r$r$g$g$b$b")
                    }
                    7 -> Color.parseColor(colorStr)
                    9 -> Color.parseColor(colorStr)
                    else -> fallback
                }
            } else fallback
        } catch (e: Exception) {
            fallback
        }
    }
}
