package com.techno.whiteboard.canvas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import com.techno.whiteboard.model.DrawingPoint
import com.techno.whiteboard.model.DrawingStroke
import com.techno.whiteboard.model.PenStyle
import com.techno.whiteboard.model.ShapeType
import com.techno.whiteboard.model.ToolType
import com.techno.whiteboard.model.WhiteboardImage
import com.techno.whiteboard.model.WhiteboardText
import com.techno.whiteboard.model.SplitMode
import com.techno.whiteboard.ui.SplitBoardContainer
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Automatically saves & restores whiteboard canvas state (strokes, texts, images, split mode)
 * across app backgrounding, Recent Apps switching, and process recreation.
 */
object CanvasAutoSaveManager {

    private const val DIR_NAME = "autosave_board"
    private const val STATE_FILE = "board_state.json"

    private fun getSaveDir(context: Context): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun save(context: Context, splitBoard: SplitBoardContainer) {
        try {
            val dir = getSaveDir(context)
            val root = JSONObject()
            root.put("splitMode", splitBoard.splitMode.name)
            root.put("activeZoneIndex", splitBoard.activeZoneIndex)

            val zonesArr = JSONArray()
            val referencedImageFiles = mutableSetOf<String>()

            root.put(
                "fullScreen",
                serializeCanvasState(
                    canvas = splitBoard.getFullScreenCanvas(),
                    keyPrefix = "full",
                    dir = dir,
                    referencedImageFiles = referencedImageFiles
                )
            )

            for (z in 0 until 4) {
                zonesArr.put(
                    serializeCanvasState(
                        canvas = splitBoard.getSplitZoneCanvas(z),
                        keyPrefix = z.toString(),
                        dir = dir,
                        referencedImageFiles = referencedImageFiles
                    )
                )
            }

            root.put("zones", zonesArr)
            File(dir, STATE_FILE).writeText(root.toString())

            // Clean up stale image files no longer on any zone
            dir.listFiles()?.forEach { file ->
                if (file.name.startsWith("img_") && file.name !in referencedImageFiles) {
                    file.delete()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun restore(context: Context, splitBoard: SplitBoardContainer): Boolean {
        val dir = getSaveDir(context)
        val stateFile = File(dir, STATE_FILE)
        if (!stateFile.exists()) return false
        return try {
            val root = JSONObject(stateFile.readText())
            val modeName = root.optString("splitMode", SplitMode.FULL_SCREEN.name)
            val savedMode = runCatching { SplitMode.valueOf(modeName) }.getOrDefault(SplitMode.FULL_SCREEN)
            val activeZone = root.optInt("activeZoneIndex", 0)

            val fullObj = root.optJSONObject("fullScreen")
            val zonesArr = root.optJSONArray("zones") ?: return false

            val migratedLegacyFullScreen = fullObj == null && savedMode == SplitMode.FULL_SCREEN && zonesArr.length() > 0
            if (fullObj != null) {
                restoreCanvasState(fullObj, splitBoard.getFullScreenCanvas(), dir)
            } else if (migratedLegacyFullScreen) {
                restoreCanvasState(zonesArr.getJSONObject(0), splitBoard.getFullScreenCanvas(), dir)
            }

            for (z in 0 until minOf(4, zonesArr.length())) {
                if (migratedLegacyFullScreen && z == 0) continue
                restoreCanvasState(zonesArr.getJSONObject(z), splitBoard.getSplitZoneCanvas(z), dir)
            }

            splitBoard.setSplitMode(savedMode)
            splitBoard.setActiveZone(activeZone)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun serializeCanvasState(
        canvas: WhiteboardCanvasView,
        keyPrefix: String,
        dir: File,
        referencedImageFiles: MutableSet<String>
    ): JSONObject {
        val zoneObj = JSONObject()

        val strokesArr = JSONArray()
        for (st in canvas.strokes) {
            val sObj = JSONObject().apply {
                put("id", st.id)
                put("color", st.color)
                put("strokeWidth", st.strokeWidth.toDouble())
                put("toolType", st.toolType.name)
                put("penStyle", st.penStyle.name)
                put("shapeType", st.shapeType.name)
                if (st.customShapeId != null) put("customShapeId", st.customShapeId)
                put("isFilled", st.isFilled)
                put("fillColor", st.fillColor)
                st.startPoint?.let { sp ->
                    put("startPoint", JSONObject().apply {
                        put("x", sp.x.toDouble())
                        put("y", sp.y.toDouble())
                        put("p", sp.pressure.toDouble())
                    })
                }
                st.endPoint?.let { ep ->
                    put("endPoint", JSONObject().apply {
                        put("x", ep.x.toDouble())
                        put("y", ep.y.toDouble())
                        put("p", ep.pressure.toDouble())
                    })
                }
                val ptsArr = JSONArray()
                for (pt in st.points) {
                    ptsArr.put(JSONObject().apply {
                        put("x", pt.x.toDouble())
                        put("y", pt.y.toDouble())
                        put("p", pt.pressure.toDouble())
                    })
                }
                put("points", ptsArr)
            }
            strokesArr.put(sObj)
        }
        zoneObj.put("strokes", strokesArr)

        val textsArr = JSONArray()
        for (txt in canvas.texts) {
            textsArr.put(JSONObject().apply {
                put("id", txt.id)
                put("text", txt.text)
                put("x", txt.x.toDouble())
                put("y", txt.y.toDouble())
                put("width", txt.width.toDouble())
                put("height", txt.height.toDouble())
                put("rotation", txt.rotation.toDouble())
                put("fontSize", txt.fontSize.toDouble())
                put("color", txt.color)
            })
        }
        zoneObj.put("texts", textsArr)

        val imagesArr = JSONArray()
        for (img in canvas.images) {
            val imgFileName = "img_${keyPrefix}_${img.id}.png"
            val imgFile = File(dir, imgFileName)
            if (!imgFile.exists() && !img.bitmap.isRecycled) {
                FileOutputStream(imgFile).use { out ->
                    img.bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
            }
            referencedImageFiles.add(imgFileName)
            imagesArr.put(JSONObject().apply {
                put("id", img.id)
                put("file", imgFileName)
                put("x", img.x.toDouble())
                put("y", img.y.toDouble())
                put("width", img.width.toDouble())
                put("height", img.height.toDouble())
                put("rotation", img.rotation.toDouble())
                put("cropLeft", img.srcCropRect.left.toDouble())
                put("cropTop", img.srcCropRect.top.toDouble())
                put("cropRight", img.srcCropRect.right.toDouble())
                put("cropBottom", img.srcCropRect.bottom.toDouble())
                put("isDocumentPage", img.isDocumentPage)
                put("isLocked", img.isLocked)
            })
        }
        zoneObj.put("images", imagesArr)
        return zoneObj
    }

    private fun restoreCanvasState(
        zoneObj: JSONObject,
        canvas: WhiteboardCanvasView,
        dir: File
    ) {
        canvas.strokes.clear()
        canvas.texts.clear()
        canvas.images.clear()

        val strokesArr = zoneObj.optJSONArray("strokes")
        if (strokesArr != null) {
            for (i in 0 until strokesArr.length()) {
                val sObj = strokesArr.getJSONObject(i)
                val st = DrawingStroke(
                    id = sObj.optString("id"),
                    color = sObj.optInt("color"),
                    strokeWidth = sObj.optDouble("strokeWidth", 4.0).toFloat(),
                    toolType = runCatching { ToolType.valueOf(sObj.optString("toolType")) }.getOrDefault(ToolType.PEN),
                    penStyle = runCatching { PenStyle.valueOf(sObj.optString("penStyle")) }.getOrDefault(PenStyle.NORMAL),
                    shapeType = runCatching { ShapeType.valueOf(sObj.optString("shapeType")) }.getOrDefault(ShapeType.NONE),
                    customShapeId = sObj.optString("customShapeId", "").takeIf { it.isNotEmpty() },
                    isFilled = sObj.optBoolean("isFilled", false),
                    fillColor = sObj.optInt("fillColor", 0)
                )
                sObj.optJSONObject("startPoint")?.let { sp ->
                    st.startPoint = DrawingPoint(sp.optDouble("x").toFloat(), sp.optDouble("y").toFloat(), sp.optDouble("p", 1.0).toFloat())
                }
                sObj.optJSONObject("endPoint")?.let { ep ->
                    st.endPoint = DrawingPoint(ep.optDouble("x").toFloat(), ep.optDouble("y").toFloat(), ep.optDouble("p", 1.0).toFloat())
                }
                val ptsArr = sObj.optJSONArray("points")
                if (ptsArr != null) {
                    for (k in 0 until ptsArr.length()) {
                        val ptObj = ptsArr.getJSONObject(k)
                        st.points.add(DrawingPoint(ptObj.optDouble("x").toFloat(), ptObj.optDouble("y").toFloat(), ptObj.optDouble("p", 1.0).toFloat()))
                    }
                }
                canvas.strokes.add(st)
            }
        }

        val textsArr = zoneObj.optJSONArray("texts")
        if (textsArr != null) {
            for (i in 0 until textsArr.length()) {
                val tObj = textsArr.getJSONObject(i)
                canvas.texts.add(
                    WhiteboardText(
                        id = tObj.optString("id"),
                        text = tObj.optString("text"),
                        x = tObj.optDouble("x").toFloat(),
                        y = tObj.optDouble("y").toFloat(),
                        width = tObj.optDouble("width", 200.0).toFloat(),
                        height = tObj.optDouble("height", 60.0).toFloat(),
                        rotation = tObj.optDouble("rotation", 0.0).toFloat(),
                        fontSize = tObj.optDouble("fontSize", 28.0).toFloat(),
                        color = tObj.optInt("color")
                    )
                )
            }
        }

        val imagesArr = zoneObj.optJSONArray("images")
        if (imagesArr != null) {
            for (i in 0 until imagesArr.length()) {
                val iObj = imagesArr.getJSONObject(i)
                val imgFile = File(dir, iObj.optString("file"))
                if (imgFile.exists()) {
                    val bmp = BitmapFactory.decodeFile(imgFile.absolutePath)
                    if (bmp != null) {
                        val crop = RectF(
                            iObj.optDouble("cropLeft", 0.0).toFloat(),
                            iObj.optDouble("cropTop", 0.0).toFloat(),
                            iObj.optDouble("cropRight", 1.0).toFloat(),
                            iObj.optDouble("cropBottom", 1.0).toFloat()
                        )
                        canvas.images.add(
                            WhiteboardImage(
                                id = iObj.optString("id"),
                                bitmap = bmp,
                                x = iObj.optDouble("x").toFloat(),
                                y = iObj.optDouble("y").toFloat(),
                                width = iObj.optDouble("width").toFloat(),
                                height = iObj.optDouble("height").toFloat(),
                                rotation = iObj.optDouble("rotation", 0.0).toFloat(),
                                srcCropRect = crop,
                                isDocumentPage = iObj.optBoolean("isDocumentPage", false),
                                isLocked = iObj.optBoolean("isLocked", false)
                            )
                        )
                    }
                }
            }
        }
        canvas.invalidate()
    }
}
