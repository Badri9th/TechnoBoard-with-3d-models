package com.techno.whiteboard.shapes

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Manages the on-demand downloadable Shape Recognition Pack bundle.
 * Users download the pack once when enabling Shape Recognition in Settings.
 */
object ShapePackManager {

    const val PREFS_NAME = "techno_whiteboard_prefs"
    const val KEY_SHAPE_PACK_DOWNLOADED = "shape_recognition_pack_downloaded"
    const val KEY_SHAPE_PACK_VERSION = "shape_recognition_pack_version"
    const val CURRENT_PACK_VERSION = 2
    const val PACK_URL =
        "https://raw.githubusercontent.com/badrinath8/TechnoBoard-with-3d-models/main/shape_recognition_pack.json"

    data class ShapePackEntry(
        val id: String,
        val label: String,
        val category: String,
        val closed: Boolean
    )

    private const val PACK_DIR = "shape_pack"
    private const val PACK_FILE = "shape_recognition_pack.json"

    fun getLoadedShapes(context: Context): List<ShapePackEntry> {
        val file = getPackFile(context)
        if (!file.exists()) return emptyList()
        return try {
            val json = JSONObject(file.readText())
            val arr = json.optJSONArray("shapes") ?: return emptyList()
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ShapePackEntry(
                            id = obj.optString("id"),
                            label = obj.optString("label", obj.optString("id")),
                            category = obj.optString("category", "General"),
                            closed = obj.optBoolean("closed", true)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getPackPreviewSummary(): List<Pair<String, String>> = listOf(
        "Basic Lines & Arrows (13)" to "Straight Line, Dashed, Arrow, Double Arrow, Curved Arrow, Zigzag, Wave, Elbow...",
        "Polygons & Curves (24)" to "Circle, Oval, Semicircle, Triangle, Right Triangle, Square, Rectangle, Diamond, Pentagon..Decagon...",
        "Stars & Badges (12)" to "4/5/6/8-Point Star, Starburst, Heart, Shield, Ribbon, Crown, Droplet, Leaf, Cloud",
        "Flowchart & Diagram (12)" to "Process, Decision, Terminator, Data, Document, Database, Manual Input, Preparation...",
        "Math & Geometry (12)" to "2D Axes, Number Line, Angle Arc, Right Angle, Parallel/Perpendicular, Venn 2/3, Sigma, Infinity...",
        "Connectors & Brackets (11)" to "Curly Braces, Square Brackets, Parentheses, Block Arrows (L/R/U/D), Chevron",
        "Callouts & Symbols (10)" to "Speech Bubbles, Thought Bubble, Checkmark, Cross, Plus, Lightning, Warning, Info, Lock",
        "3D Wireframes & UI (6)" to "3D Cube, Cuboid, Cylinder, Cone, Sphere Grid, Pyramid"
    )

    fun getPackFile(context: Context): File {
        val dir = File(context.filesDir, PACK_DIR)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, PACK_FILE)
    }

    fun isPackDownloaded(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val flagged = prefs.getBoolean(KEY_SHAPE_PACK_DOWNLOADED, false)
        val version = prefs.getInt(KEY_SHAPE_PACK_VERSION, 1)
        val file = getPackFile(context)
        return flagged && version >= CURRENT_PACK_VERSION && file.exists() && getDownloadedShapeCount(context) >= 100
    }

    fun getDownloadedShapeCount(context: Context): Int {
        val file = getPackFile(context)
        if (!file.exists()) return 0
        return try {
            val json = JSONObject(file.readText())
            json.optJSONArray("shapes")?.length() ?: 0
        } catch (_: Exception) {
            0
        }
    }

    fun markPackInstalledFromJson(context: Context, jsonText: String): Boolean {
        return try {
            val json = JSONObject(jsonText)
            val shapes = json.optJSONArray("shapes")
            if (shapes == null || shapes.length() == 0) return false
            val version = json.optInt("version", 1)
            getPackFile(context).writeText(jsonText)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SHAPE_PACK_DOWNLOADED, true)
                .putInt(KEY_SHAPE_PACK_VERSION, version)
                .apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun downloadPack(
        context: Context,
        onProgress: (Int) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            withContext(Dispatchers.Main) { onProgress(15) }
            val conn = (URL(PACK_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 15000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext Result.failure(IllegalStateException("HTTP $code"))
            }
            withContext(Dispatchers.Main) { onProgress(55) }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            withContext(Dispatchers.Main) { onProgress(85) }
            val ok = markPackInstalledFromJson(context, body)
            if (!ok) {
                return@withContext Result.failure(IllegalStateException("Invalid shape pack format"))
            }
            withContext(Dispatchers.Main) { onProgress(100) }
            Result.success(getDownloadedShapeCount(context))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
