package com.techno.whiteboard.elements

import android.content.Context
import android.graphics.*
import android.net.Uri
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

object ElementsManager {

    private const val THUMB_SIZE = 160

    fun getBuiltIn3DModels(): List<ElementItem> {
        return listOf(
            ElementItem("3d_cube", "Cube", "Geometric 3D", create3DThumb("cube", Color.parseColor("#3B82F6")), is3D = true, model3DId = "cube"),
            ElementItem("3d_sphere", "Sphere", "Geometric 3D", create3DThumb("sphere", Color.parseColor("#10B981")), is3D = true, model3DId = "sphere"),
            ElementItem("3d_cylinder", "Cylinder", "Geometric 3D", create3DThumb("cylinder", Color.parseColor("#F59E0B")), is3D = true, model3DId = "cylinder"),
            ElementItem("3d_cone", "Cone", "Geometric 3D", create3DThumb("cone", Color.parseColor("#EC4899")), is3D = true, model3DId = "cone"),
            ElementItem("3d_torus", "Torus", "Geometric 3D", create3DThumb("torus", Color.parseColor("#8B5CF6")), is3D = true, model3DId = "torus"),
            ElementItem("3d_pyramid", "Pyramid", "Geometric 3D", create3DThumb("pyramid", Color.parseColor("#06B6D4")), is3D = true, model3DId = "pyramid"),
            ElementItem("3d_torus_knot", "Torus Knot", "Math 3D", create3DThumb("torus_knot", Color.parseColor("#F43F5E")), is3D = true, model3DId = "torus_knot"),
            ElementItem("3d_axes", "3D Axes (XYZ)", "Math 3D", create3DThumb("axes_3d", Color.parseColor("#E2E8F0")), is3D = true, model3DId = "axes_3d"),
            ElementItem("3d_dna", "DNA Helix", "Science 3D", create3DThumb("dna", Color.parseColor("#38BDF8")), is3D = true, model3DId = "dna"),
            ElementItem("3d_atom", "Atom", "Science 3D", create3DThumb("atom", Color.parseColor("#F59E0B")), is3D = true, model3DId = "atom"),
            ElementItem("3d_earth", "Earth", "Science 3D", create3DThumb("earth", Color.parseColor("#1E40AF")), is3D = true, model3DId = "earth")
        )
    }

    fun getBuiltInIcons(): List<ElementItem> {
        val list = mutableListOf<ElementItem>()

        // 1. Education & Classroom
        list.add(ElementItem("icon_trophy", "Trophy", "Education", drawIconTrophy()))
        list.add(ElementItem("icon_star", "Star", "Education", drawIconStar()))
        list.add(ElementItem("icon_lightbulb", "Idea Bulb", "Education", drawIconLightbulb()))
        list.add(ElementItem("icon_clock", "Clock", "Education", drawIconClock()))
        list.add(ElementItem("icon_check", "Checkmark", "Education", drawIconCheck()))
        list.add(ElementItem("icon_warning", "Warning", "Education", drawIconWarning()))
        list.add(ElementItem("icon_question", "Question", "Education", drawIconQuestion()))
        list.add(ElementItem("icon_sticky_yellow", "Yellow Sticky", "Education", drawStickyNote(Color.parseColor("#FDE047"))))
        list.add(ElementItem("icon_sticky_blue", "Blue Sticky", "Education", drawStickyNote(Color.parseColor("#38BDF8"))))
        list.add(ElementItem("icon_sticky_pink", "Pink Sticky", "Education", drawStickyNote(Color.parseColor("#F472B6"))))

        // 2. Diagrams & Flowchart
        list.add(ElementItem("icon_process", "Process Box", "Diagrams", drawFlowchartProcess()))
        list.add(ElementItem("icon_decision", "Decision", "Diagrams", drawFlowchartDecision()))
        list.add(ElementItem("icon_database", "Database", "Diagrams", drawFlowchartDatabase()))
        list.add(ElementItem("icon_cloud", "Cloud Service", "Diagrams", drawFlowchartCloud()))
        list.add(ElementItem("icon_server", "Server", "Diagrams", drawFlowchartServer()))
        list.add(ElementItem("icon_document", "Document", "Diagrams", drawFlowchartDocument()))
        list.add(ElementItem("icon_arrow_right", "Arrow Right", "Diagrams", drawIconArrowRight()))

        // 3. Science & Math
        list.add(ElementItem("icon_flask", "Flask / Lab", "Science & Math", drawIconFlask()))
        list.add(ElementItem("icon_atom_2d", "Atom 2D", "Science & Math", drawIconAtom()))
        list.add(ElementItem("icon_magnet", "Magnet", "Science & Math", drawIconMagnet()))
        list.add(ElementItem("icon_pi", "Pi Symbol", "Science & Math", drawIconPi()))
        list.add(ElementItem("icon_axes_2d", "2D Graph Axes", "Science & Math", drawIconAxes2D()))
        list.add(ElementItem("icon_sqrt", "Square Root", "Science & Math", drawIconSqrt()))

        // Trim all transparent borders so icons have tight, clean bounding boxes
        return list.map { it.copy(previewBitmap = ExcalidrawLibraryParser.trimTransparentBorders(it.previewBitmap, 4)) }
    }

    private const val PREFS_NAME = "elements_prefs"
    private const val KEY_DELETED_LIBS = "deleted_libraries"

    fun formatLibraryName(rawName: String): String {
        return rawName.replace('_', ' ').replace('-', ' ')
            .split(" ").filter { it.isNotEmpty() }
            .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
    }

    fun getDeletedLibraries(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_DELETED_LIBS, emptySet())?.map { it.lowercase() }?.toSet() ?: emptySet()
    }

    fun deleteLibrary(context: Context, libraryName: String): Boolean {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val deletedSet = prefs.getStringSet(KEY_DELETED_LIBS, emptySet())?.toMutableSet() ?: mutableSetOf()
            val cleanName = libraryName.trim().lowercase()
            deletedSet.add(cleanName)
            deletedSet.add(cleanName.replace(" ", "-"))
            deletedSet.add(cleanName.replace(" ", "_"))
            deletedSet.add(cleanName.replace(" ", ""))
            prefs.edit().putStringSet(KEY_DELETED_LIBS, deletedSet).apply()

            val dir = File(context.filesDir, "elements_libraries")
            if (dir.exists()) {
                dir.listFiles()?.forEach { file ->
                    val fBase = file.nameWithoutExtension.lowercase()
                    val fNorm = formatLibraryName(file.nameWithoutExtension).lowercase()
                    if (fBase == cleanName || fNorm == cleanName ||
                        fBase.replace('-', ' ') == cleanName ||
                        fBase.replace('_', ' ') == cleanName) {
                        file.delete()
                    }
                }
            }
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }

    fun getImportedCategories(context: Context): List<String> {
        val items = loadImportedLibraries(context)
        return items.map { it.category }.distinct().sorted()
    }

    fun loadImportedLibraries(context: Context): List<ElementItem> {
        val list = mutableListOf<ElementItem>()
        val loadedLibNames = mutableSetOf<String>()
        val deletedSet = getDeletedLibraries(context)

        // 1. User-imported libraries in app files dir
        val dir = File(context.filesDir, "elements_libraries")
        if (!dir.exists()) dir.mkdirs()

        dir.listFiles()?.forEach { file ->
            if (file.isFile && (file.extension.equals("excalidrawlib", true) || file.extension.equals("json", true))) {
                try {
                    val libName = formatLibraryName(file.nameWithoutExtension)
                    if (!deletedSet.contains(libName.lowercase()) &&
                        !deletedSet.contains(file.nameWithoutExtension.lowercase())) {
                        val json = file.readText()
                        val items = ExcalidrawLibraryParser.parseLibrary(context, json, libName)
                        list.addAll(items)
                        loadedLibNames.add(file.name.lowercase())
                        loadedLibNames.add(file.nameWithoutExtension.lowercase())
                        loadedLibNames.add(libName.lowercase())
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        // 2. Bundled built-in libraries in assets/elements_libraries
        try {
            val assetFiles = context.assets.list("elements_libraries")
            assetFiles?.forEach { assetName ->
                if (assetName.endsWith(".excalidrawlib", true) || assetName.endsWith(".json", true)) {
                    val baseName = assetName.substringBeforeLast('.')
                    val libName = formatLibraryName(baseName)
                    if (!loadedLibNames.contains(assetName.lowercase()) &&
                        !loadedLibNames.contains(baseName.lowercase()) &&
                        !loadedLibNames.contains(libName.lowercase()) &&
                        !deletedSet.contains(libName.lowercase()) &&
                        !deletedSet.contains(baseName.lowercase())) {
                        try {
                            val json = context.assets.open("elements_libraries/$assetName").bufferedReader().use { it.readText() }
                            val items = ExcalidrawLibraryParser.parseLibrary(context, json, libName)
                            list.addAll(items)
                            loadedLibNames.add(assetName.lowercase())
                            loadedLibNames.add(baseName.lowercase())
                            loadedLibNames.add(libName.lowercase())
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return list
    }

    fun importLibraryFromUri(context: Context, uri: Uri): String? {
        return try {
            val dir = File(context.filesDir, "elements_libraries")
            if (!dir.exists()) dir.mkdirs()

            var name = "imported_lib_${System.currentTimeMillis()}.excalidrawlib"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        val dName = cursor.getString(nameIdx)
                        if (!dName.isNullOrEmpty()) {
                            name = dName
                        }
                    }
                }
            }

            if (!name.endsWith(".excalidrawlib", ignoreCase = true) && !name.endsWith(".json", ignoreCase = true)) {
                name = "$name.excalidrawlib"
            }

            val targetFile = File(dir, name)
            context.contentResolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            finalizeImportedLibraryFile(context, targetFile)?.first
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Saves a downloaded Excalidraw JSON/excalidrawlib payload locally, parses its elements,
     * clears any prior delete mark, and returns (categoryName, parsedItems) or null if invalid.
     */
    fun importLibraryFromJson(
        context: Context,
        rawFileNameBase: String,
        jsonStr: String
    ): Pair<String, List<ElementItem>>? {
        return try {
            val safeBase = rawFileNameBase
                .lowercase()
                .replace(Regex("""[^a-z0-9_-]"""), "_")
                .trim('_')
                .ifEmpty { "excalidraw_pack_${System.currentTimeMillis()}" }
            val dir = File(context.filesDir, "elements_libraries")
            if (!dir.exists()) dir.mkdirs()

            val targetFile = File(dir, "$safeBase.excalidrawlib")
            targetFile.writeText(jsonStr)
            finalizeImportedLibraryFile(context, targetFile)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun finalizeImportedLibraryFile(
        context: Context,
        targetFile: File
    ): Pair<String, List<ElementItem>>? {
        val json = targetFile.readText()
        val formattedLibName = formatLibraryName(targetFile.nameWithoutExtension)
        val parsed = ExcalidrawLibraryParser.parseLibrary(context, json, formattedLibName)
        if (parsed.isEmpty()) {
            targetFile.delete()
            return null
        }

        // Unmark from deleted if previously deleted
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val deletedSet = prefs.getStringSet(KEY_DELETED_LIBS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (deletedSet.isNotEmpty()) {
            val toRemove = deletedSet.filter {
                it == formattedLibName.lowercase() ||
                    it == targetFile.nameWithoutExtension.lowercase() ||
                    it == targetFile.name.lowercase()
            }
            if (toRemove.isNotEmpty()) {
                deletedSet.removeAll(toRemove.toSet())
                prefs.edit().putStringSet(KEY_DELETED_LIBS, deletedSet).apply()
            }
        }
        return Pair(formattedLibName, parsed)
    }

    // --- Helper Thumbnail Generators ---

    private fun create3DThumb(type: String, color: Int): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        val cx = THUMB_SIZE / 2f
        val cy = THUMB_SIZE / 2f

        when (type) {
            "cube" -> {
                val path = Path().apply {
                    // Isometric cube
                    moveTo(cx, cy - 45)
                    lineTo(cx + 40, cy - 22)
                    lineTo(cx + 40, cy + 25)
                    lineTo(cx, cy + 48)
                    lineTo(cx - 40, cy + 25)
                    lineTo(cx - 40, cy - 22)
                    close()
                    moveTo(cx, cy + 3)
                    lineTo(cx, cy + 48)
                    moveTo(cx, cy + 3)
                    lineTo(cx + 40, cy - 22)
                    moveTo(cx, cy + 3)
                    lineTo(cx - 40, cy - 22)
                }
                canvas.drawPath(path, paint)
                canvas.drawPath(path, stroke)
            }
            "sphere", "earth" -> {
                canvas.drawCircle(cx, cy, 42f, paint)
                canvas.drawCircle(cx, cy, 42f, stroke)
                val ring = RectF(cx - 42, cy - 14, cx + 42, cy + 14)
                canvas.drawOval(ring, stroke)
            }
            "cylinder" -> {
                val body = RectF(cx - 30, cy - 28, cx + 30, cy + 35)
                canvas.drawRect(body, paint)
                val top = RectF(cx - 30, cy - 42, cx + 30, cy - 14)
                val bot = RectF(cx - 30, cy + 20, cx + 30, cy + 48)
                canvas.drawOval(top, paint)
                canvas.drawOval(bot, paint)
                canvas.drawOval(top, stroke)
                canvas.drawOval(bot, stroke)
                canvas.drawLine(cx - 30, cy - 28, cx - 30, cy + 35, stroke)
                canvas.drawLine(cx + 30, cy - 28, cx + 30, cy + 35, stroke)
            }
            "cone", "pyramid" -> {
                val path = Path().apply {
                    moveTo(cx, cy - 45)
                    lineTo(cx + 40, cy + 35)
                    lineTo(cx - 40, cy + 35)
                    close()
                }
                canvas.drawPath(path, paint)
                canvas.drawPath(path, stroke)
                val base = RectF(cx - 40, cy + 25, cx + 40, cy + 45)
                canvas.drawOval(base, stroke)
            }
            "torus", "torus_knot" -> {
                val outer = RectF(cx - 45, cy - 45, cx + 45, cy + 45)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 24f
                canvas.drawOval(outer, paint)
                stroke.strokeWidth = 2f
                canvas.drawOval(outer, stroke)
            }
            "axes_3d" -> {
                val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#EF4444"); strokeWidth = 5f; style = Paint.Style.STROKE }
                val green = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#10B981"); strokeWidth = 5f; style = Paint.Style.STROKE }
                val blue = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#38BDF8"); strokeWidth = 5f; style = Paint.Style.STROKE }
                // X (down-left)
                canvas.drawLine(cx, cy, cx - 45, cy + 30, red)
                // Y (up)
                canvas.drawLine(cx, cy, cx, cy - 50, green)
                // Z (down-right)
                canvas.drawLine(cx, cy, cx + 45, cy + 30, blue)
                canvas.drawCircle(cx, cy, 6f, stroke)
            }
            "dna" -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; strokeWidth = 4f; style = Paint.Style.STROKE }
                for (i in -4..4) {
                    val y = cy + i * 11
                    val w = (Math.sin(i * 0.8) * 32).toFloat()
                    canvas.drawCircle(cx + w, y, 5f, paint)
                    canvas.drawCircle(cx - w, y, 5f, stroke)
                    canvas.drawLine(cx - w, y, cx + w, y, p)
                }
            }
            "atom" -> {
                canvas.drawCircle(cx, cy, 14f, paint)
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; strokeWidth = 3f; style = Paint.Style.STROKE }
                val r1 = RectF(cx - 45, cy - 16, cx + 45, cy + 16)
                canvas.drawOval(r1, ring)
                canvas.save()
                canvas.rotate(60f, cx, cy)
                canvas.drawOval(r1, ring)
                canvas.rotate(60f, cx, cy)
                canvas.drawOval(r1, ring)
                canvas.restore()
            }
            else -> {
                canvas.drawCircle(cx, cy, 38f, paint)
                canvas.drawCircle(cx, cy, 38f, stroke)
            }
        }
        return bmp
    }

    private fun drawIconTrophy(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B"); style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBBF24"); style = Paint.Style.STROKE; strokeWidth = 3f }
        val cx = THUMB_SIZE / 2f
        val cy = THUMB_SIZE / 2f

        // Cup body
        val cup = Path().apply {
            moveTo(cx - 32, cy - 35)
            lineTo(cx + 32, cy - 35)
            lineTo(cx + 25, cy + 5)
            quadTo(cx, cy + 25, cx - 25, cy + 5)
            close()
        }
        canvas.drawPath(cup, gold)
        canvas.drawPath(cup, stroke)

        // Handles
        val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBBF24"); style = Paint.Style.STROKE; strokeWidth = 4f }
        val leftH = RectF(cx - 48, cy - 30, cx - 25, cy - 5)
        canvas.drawArc(leftH, 90f, 180f, false, handlePaint)
        val rightH = RectF(cx + 25, cy - 30, cx + 48, cy - 5)
        canvas.drawArc(rightH, 270f, 180f, false, handlePaint)

        // Stem & Base
        canvas.drawRect(cx - 6, cy + 18, cx + 6, cy + 36, gold)
        canvas.drawRoundRect(RectF(cx - 28, cy + 36, cx + 28, cy + 48), 4f, 4f, gold)
        return bmp
    }

    private fun drawIconStar(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FACC15"); style = Paint.Style.FILL }
        val cx = THUMB_SIZE / 2f
        val cy = THUMB_SIZE / 2f
        val rOut = 48f
        val rIn = 22f

        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) rOut else rIn
            val angle = i * Math.PI / 5.0 - Math.PI / 2.0
            val x = (cx + r * cos(angle)).toFloat()
            val y = (cy + r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, paint)
        return bmp
    }

    private fun drawIconLightbulb(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val yellow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047"); style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CA8A04"); style = Paint.Style.STROKE; strokeWidth = 4f }
        val cx = THUMB_SIZE / 2f
        val cy = THUMB_SIZE / 2f - 6

        canvas.drawCircle(cx, cy, 32f, yellow)
        canvas.drawCircle(cx, cy, 32f, stroke)
        canvas.drawRect(cx - 16, cy + 22, cx + 16, cy + 42, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8") })
        canvas.drawRoundRect(RectF(cx - 10, cy + 42, cx + 10, cy + 48), 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B") })
        return bmp
    }

    private fun drawIconClock(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8"); style = Paint.Style.STROKE; strokeWidth = 5f }
        val cx = THUMB_SIZE / 2f
        val cy = THUMB_SIZE / 2f
        canvas.drawCircle(cx, cy, 44f, p)
        canvas.drawLine(cx, cy, cx, cy - 25, p)
        canvas.drawLine(cx, cy, cx + 20, cy, p)
        canvas.drawCircle(cx, cy, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8") })
        return bmp
    }

    private fun drawIconCheck(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val green = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#10B981"); style = Paint.Style.FILL }
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 7f; strokeCap = Paint.Cap.ROUND }
        val cx = THUMB_SIZE / 2f
        val cy = THUMB_SIZE / 2f

        canvas.drawCircle(cx, cy, 44f, green)
        val path = Path().apply {
            moveTo(cx - 20, cy)
            lineTo(cx - 5, cy + 16)
            lineTo(cx + 22, cy - 14)
        }
        canvas.drawPath(path, white)
        return bmp
    }

    private fun drawIconWarning(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val orange = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B"); style = Paint.Style.FILL }
        val black = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A"); style = Paint.Style.STROKE; strokeWidth = 6f; strokeCap = Paint.Cap.ROUND }
        val cx = THUMB_SIZE / 2f
        val cy = THUMB_SIZE / 2f

        val path = Path().apply {
            moveTo(cx, cy - 44)
            lineTo(cx + 46, cy + 38)
            lineTo(cx - 46, cy + 38)
            close()
        }
        canvas.drawPath(path, orange)
        canvas.drawLine(cx, cy - 16, cx, cy + 12, black)
        canvas.drawCircle(cx, cy + 24, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") })
        return bmp
    }

    private fun drawIconQuestion(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val blue = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3B82F6"); style = Paint.Style.FILL }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 62f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        val cx = THUMB_SIZE / 2f
        val cy = THUMB_SIZE / 2f

        canvas.drawCircle(cx, cy, 44f, blue)
        canvas.drawText("?", cx, cy + 22, textPaint)
        return bmp
    }

    private fun drawStickyNote(color: Int): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
        val fold = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#000000"); alpha = 35; style = Paint.Style.FILL }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.parseColor("#000000"); alpha = 40; strokeWidth = 3f }

        val rect = RectF(20f, 20f, 140f, 140f)
        canvas.drawRoundRect(rect, 8f, 8f, paint)

        // Horizontal note lines
        canvas.drawLine(35f, 50f, 125f, 50f, line)
        canvas.drawLine(35f, 75f, 125f, 75f, line)
        canvas.drawLine(35f, 100f, 100f, 100f, line)

        // Folded bottom-right corner
        val foldPath = Path().apply {
            moveTo(115f, 140f)
            lineTo(140f, 115f)
            lineTo(115f, 115f)
            close()
        }
        canvas.drawPath(foldPath, fold)
        return bmp
    }

    private fun drawFlowchartProcess(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8"); style = Paint.Style.STROKE; strokeWidth = 4f }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 16f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }

        val rect = RectF(18f, 40f, 142f, 120f)
        canvas.drawRoundRect(rect, 8f, 8f, fill)
        canvas.drawRoundRect(rect, 8f, 8f, stroke)
        canvas.drawText("Process", 80f, 85f, textPaint)
        return bmp
    }

    private fun drawFlowchartDecision(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B"); style = Paint.Style.STROKE; strokeWidth = 4f }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 15f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }

        val path = Path().apply {
            moveTo(80f, 25f)
            lineTo(145f, 80f)
            lineTo(80f, 135f)
            lineTo(15f, 80f)
            close()
        }
        canvas.drawPath(path, fill)
        canvas.drawPath(path, stroke)
        canvas.drawText("Decision", 80f, 85f, textPaint)
        return bmp
    }

    private fun drawFlowchartDatabase(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#10B981"); style = Paint.Style.STROKE; strokeWidth = 4f }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); style = Paint.Style.FILL }

        val r1 = RectF(30f, 25f, 130f, 65f)
        val r2 = RectF(30f, 60f, 130f, 100f)
        val r3 = RectF(30f, 95f, 130f, 135f)

        canvas.drawRect(30f, 45f, 130f, 115f, fill)
        canvas.drawOval(r1, stroke)
        canvas.drawOval(r2, stroke)
        canvas.drawOval(r3, stroke)
        canvas.drawLine(30f, 45f, 30f, 115f, stroke)
        canvas.drawLine(130f, 45f, 130f, 115f, stroke)
        return bmp
    }

    private fun drawFlowchartCloud(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8"); style = Paint.Style.STROKE; strokeWidth = 4f }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); style = Paint.Style.FILL }

        val path = Path().apply {
            moveTo(50f, 110f)
            lineTo(110f, 110f)
            arcTo(RectF(95f, 80f, 135f, 110f), 90f, -180f, false)
            arcTo(RectF(75f, 50f, 115f, 90f), 0f, -180f, false)
            arcTo(RectF(35f, 65f, 75f, 105f), 220f, -180f, false)
            close()
        }
        canvas.drawPath(path, fill)
        canvas.drawPath(path, stroke)
        return bmp
    }

    private fun drawFlowchartServer(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#8B5CF6"); style = Paint.Style.STROKE; strokeWidth = 4f }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#10B981") }

        val r1 = RectF(25f, 30f, 135f, 70f)
        val r2 = RectF(25f, 85f, 135f, 125f)
        canvas.drawRoundRect(r1, 6f, 6f, fill)
        canvas.drawRoundRect(r1, 6f, 6f, stroke)
        canvas.drawCircle(45f, 50f, 5f, dot)
        canvas.drawLine(65f, 50f, 115f, 50f, stroke)

        canvas.drawRoundRect(r2, 6f, 6f, fill)
        canvas.drawRoundRect(r2, 6f, 6f, stroke)
        canvas.drawCircle(45f, 105f, 5f, dot)
        canvas.drawLine(65f, 105f, 115f, 105f, stroke)
        return bmp
    }

    private fun drawFlowchartDocument(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0"); style = Paint.Style.STROKE; strokeWidth = 4f }

        val path = Path().apply {
            moveTo(35f, 25f)
            lineTo(95f, 25f)
            lineTo(125f, 55f)
            lineTo(125f, 135f)
            lineTo(35f, 135f)
            close()
        }
        canvas.drawPath(path, fill)
        canvas.drawPath(path, stroke)
        canvas.drawLine(95f, 25f, 95f, 55f, stroke)
        canvas.drawLine(95f, 55f, 125f, 55f, stroke)
        canvas.drawLine(50f, 75f, 110f, 75f, stroke)
        canvas.drawLine(50f, 95f, 110f, 95f, stroke)
        return bmp
    }

    private fun drawIconArrowRight(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8"); style = Paint.Style.STROKE; strokeWidth = 8f; strokeCap = Paint.Cap.ROUND }

        val path = Path().apply {
            moveTo(25f, 80f)
            lineTo(125f, 80f)
            moveTo(95f, 50f)
            lineTo(125f, 80f)
            lineTo(95f, 110f)
        }
        canvas.drawPath(path, stroke)
        return bmp
    }

    private fun drawIconFlask(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#06B6D4"); alpha = 120; style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8"); style = Paint.Style.STROKE; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND }

        val path = Path().apply {
            moveTo(65f, 25f)
            lineTo(95f, 25f)
            moveTo(70f, 25f)
            lineTo(70f, 60f)
            lineTo(30f, 125f)
            quadTo(80f, 145f, 130f, 125f)
            lineTo(90f, 60f)
            lineTo(90f, 25f)
        }
        val liquid = Path().apply {
            moveTo(48f, 95f)
            quadTo(80f, 85f, 112f, 95f)
            lineTo(130f, 125f)
            quadTo(80f, 145f, 30f, 125f)
            close()
        }
        canvas.drawPath(liquid, fill)
        canvas.drawPath(path, stroke)
        return bmp
    }

    private fun drawIconAtom(): Bitmap {
        return create3DThumb("atom", Color.parseColor("#38BDF8"))
    }

    private fun drawIconMagnet(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444"); style = Paint.Style.STROKE; strokeWidth = 18f }
        val blue = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3B82F6"); style = Paint.Style.STROKE; strokeWidth = 18f }

        val r = RectF(35f, 30f, 125f, 120f)
        canvas.drawArc(r, 180f, 90f, false, red)
        canvas.drawLine(35f, 75f, 35f, 125f, red)
        canvas.drawArc(r, 270f, 90f, false, blue)
        canvas.drawLine(125f, 75f, 125f, 125f, blue)
        return bmp
    }

    private fun drawIconPi(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            textSize = 90f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.SERIF
        }
        canvas.drawText("π", 80f, 110f, textPaint)
        return bmp
    }

    private fun drawIconAxes2D(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0"); style = Paint.Style.STROKE; strokeWidth = 4f }
        val arrow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8"); style = Paint.Style.STROKE; strokeWidth = 4f }

        // Axes
        canvas.drawLine(25f, 135f, 25f, 25f, stroke)
        canvas.drawLine(25f, 135f, 135f, 135f, stroke)

        // Arrow heads
        canvas.drawLine(25f, 25f, 18f, 38f, arrow)
        canvas.drawLine(25f, 25f, 32f, 38f, arrow)
        canvas.drawLine(135f, 135f, 122f, 128f, arrow)
        canvas.drawLine(135f, 135f, 122f, 142f, arrow)

        // Wave curve on graph
        val wave = Path().apply {
            moveTo(25f, 120f)
            quadTo(55f, 40f, 85f, 85f)
            quadTo(115f, 130f, 135f, 50f)
        }
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EC4899"); style = Paint.Style.STROKE; strokeWidth = 4f }
        canvas.drawPath(wave, wavePaint)
        return bmp
    }

    private fun drawIconSqrt(): Bitmap {
        val bmp = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#10B981"); style = Paint.Style.STROKE; strokeWidth = 6f; strokeCap = Paint.Cap.ROUND }

        val path = Path().apply {
            moveTo(25f, 90f)
            lineTo(40f, 90f)
            lineTo(55f, 130f)
            lineTo(78f, 35f)
            lineTo(135f, 35f)
        }
        canvas.drawPath(path, stroke)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 40f; typeface = Typeface.DEFAULT_BOLD }
        canvas.drawText("x", 90f, 95f, textPaint)
        return bmp
    }
}
