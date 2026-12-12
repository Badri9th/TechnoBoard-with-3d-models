package com.techno.whiteboard.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class DocumentFormat(val label: String) {
    PDF("PDF"),
    DOCX("Word"),
    XLSX("Excel"),
    CSV("CSV"),
    PPTX("PowerPoint"),
    UNKNOWN("Document")
}

enum class ImportArrangeMode {
    ROW,
    GRID,
    STACKED
}

enum class ImportQuality(val label: String, val dpi: Int, val targetWidthPx: Int) {
    STANDARD("Standard", 150, 960),
    HIGH("High", 220, 1400),
    MAXIMUM("Maximum", 300, 1880)
}

data class DocumentPagePreview(
    val pageNumber: Int,
    val title: String,
    val thumbnail: Bitmap
)

/**
 * Multi-format document loader & renderer for PDF, Word (.docx), Excel (.xlsx / .csv),
 * and PowerPoint (.pptx) files, plus page-range & canvas-arrangement utilities.
 */
class DocumentImportSession(
    val fileName: String,
    val format: DocumentFormat,
    val uri: Uri?,
    private val pdfDescriptor: ParcelFileDescriptor? = null,
    private var pdfRenderer: PdfRenderer? = null,
    private val virtualPages: List<VirtualDocumentPage> = emptyList()
) {
    private val renderLock = Any()

    val pageCount: Int
        get() = when (format) {
            DocumentFormat.PDF -> pdfRenderer?.pageCount ?: 0
            else -> virtualPages.size
        }

    suspend fun renderThumbnail(oneBasedPage: Int, thumbWidth: Int = 220): DocumentPagePreview? =
        withContext(Dispatchers.IO) {
            val bmp = renderPageBitmap(oneBasedPage, thumbWidth) ?: return@withContext null
            val title = if (format == DocumentFormat.PDF) {
                "Page $oneBasedPage"
            } else {
                virtualPages.getOrNull(oneBasedPage - 1)?.title ?: "Page $oneBasedPage"
            }
            DocumentPagePreview(oneBasedPage, title, bmp)
        }

    suspend fun renderPageAtQuality(oneBasedPage: Int, quality: ImportQuality): Bitmap? =
        withContext(Dispatchers.IO) {
            renderPageBitmap(oneBasedPage, quality.targetWidthPx)
        }

    private fun renderPageBitmap(oneBasedPage: Int, targetWidth: Int): Bitmap? {
        val idx = oneBasedPage - 1
        if (idx < 0 || idx >= pageCount) return null
        if (format == DocumentFormat.PDF) {
            synchronized(renderLock) {
                val renderer = pdfRenderer ?: return null
                return try {
                    val page = renderer.openPage(idx)
                    try {
                        val safeW = page.width.coerceAtLeast(1)
                        val aspect = page.height.toFloat() / safeW.toFloat()
                        val targetH = (targetWidth * aspect).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(targetWidth, targetH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    } finally {
                        page.close()
                    }
                } catch (e: Exception) {
                    null
                }
            }
        } else {
            val vp = virtualPages.getOrNull(idx) ?: return null
            return DocumentImportParser.renderVirtualPageBitmap(vp, targetWidth)
        }
    }

    fun close() {
        synchronized(renderLock) {
            try {
                pdfRenderer?.close()
                pdfDescriptor?.close()
            } catch (_: Exception) {
            }
            pdfRenderer = null
        }
    }
}

sealed class VirtualDocumentPage(val title: String) {
    class TextPage(title: String, val lines: List<String>, val isSlide: Boolean = false) : VirtualDocumentPage(title)
    class TablePage(title: String, val rows: List<List<String>>) : VirtualDocumentPage(title)
}

object DocumentImportParser {

    fun detectFormat(fileName: String, mimeType: String?): DocumentFormat {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mime = mimeType?.lowercase().orEmpty()
        return when {
            ext == "pdf" || mime == "application/pdf" -> DocumentFormat.PDF
            ext == "docx" || mime.contains("wordprocessingml") -> DocumentFormat.DOCX
            ext == "xlsx" || mime.contains("spreadsheetml") -> DocumentFormat.XLSX
            ext == "csv" || mime.contains("csv") -> DocumentFormat.CSV
            ext == "pptx" || mime.contains("presentationml") -> DocumentFormat.PPTX
            else -> DocumentFormat.UNKNOWN
        }
    }

    fun parsePageRangeExpression(expr: String, totalPages: Int): Set<Int> {
        if (totalPages <= 0) return emptySet()
        val clean = expr.trim().lowercase()
        if (clean.isEmpty() || clean == "all") return (1..totalPages).toSet()
        val selected = sortedSetOf<Int>()
        for (token in clean.split(',')) {
            val part = token.trim()
            if (part.isEmpty()) continue
            if (part.contains('-')) {
                val bounds = part.split('-')
                if (bounds.size == 2) {
                    val a = bounds[0].trim().toIntOrNull()
                    val b = bounds[1].trim().toIntOrNull()
                    if (a != null && b != null) {
                        val lo = min(a, b).coerceIn(1, totalPages)
                        val hi = max(a, b).coerceIn(1, totalPages)
                        for (p in lo..hi) selected.add(p)
                    }
                }
            } else {
                val p = part.toIntOrNull()
                if (p != null && p in 1..totalPages) selected.add(p)
            }
        }
        return selected
    }

    fun formatPageRangeExpression(selectedPages: Set<Int>): String {
        if (selectedPages.isEmpty()) return ""
        val sorted = selectedPages.sorted()
        val parts = mutableListOf<String>()
        var start = sorted[0]
        var prev = sorted[0]
        for (i in 1 until sorted.size) {
            val cur = sorted[i]
            if (cur == prev + 1) {
                prev = cur
            } else {
                parts.add(if (start == prev) "$start" else "$start-$prev")
                start = cur
                prev = cur
            }
        }
        parts.add(if (start == prev) "$start" else "$start-$prev")
        return parts.joinToString(", ")
    }

    fun computeArrangeOffsets(
        widths: List<Float>,
        heights: List<Float>,
        mode: ImportArrangeMode,
        centerX: Float,
        centerY: Float
    ): List<PointF> {
        val count = widths.size
        if (count == 0) return emptyList()
        val gap = 36f
        return when (mode) {
            ImportArrangeMode.ROW -> {
                val totalW = widths.sum() + gap * (count - 1).coerceAtLeast(0)
                var curX = centerX - totalW / 2f
                widths.indices.map { i ->
                    val cx = curX + widths[i] / 2f
                    curX += widths[i] + gap
                    PointF(cx, centerY)
                }
            }
            ImportArrangeMode.GRID -> {
                val cols = ceil(sqrt(count.toDouble())).toInt().coerceIn(1, 4)
                val rows = ceil(count.toDouble() / cols).toInt()
                val maxCellW = (widths.maxOrNull() ?: 400f) + gap
                val maxCellH = (heights.maxOrNull() ?: 500f) + gap
                val totalW = cols * maxCellW - gap
                val totalH = rows * maxCellH - gap
                val startX = centerX - totalW / 2f + (widths.maxOrNull() ?: 400f) / 2f
                val startY = centerY - totalH / 2f + (heights.maxOrNull() ?: 500f) / 2f
                (0 until count).map { i ->
                    val r = i / cols
                    val c = i % cols
                    PointF(startX + c * maxCellW, startY + r * maxCellH)
                }
            }
            ImportArrangeMode.STACKED -> {
                val step = 28f
                val startOffset = -((count - 1) * step) / 2f
                (0 until count).map { i ->
                    PointF(centerX + startOffset + i * step, centerY + startOffset + i * step)
                }
            }
        }
    }

    suspend fun openDocument(context: Context, uri: Uri): DocumentImportSession? =
        withContext(Dispatchers.IO) {
            val fileName = resolveDisplayName(context, uri)
            val mime = context.contentResolver.getType(uri)
            val format = detectFormat(fileName, mime)
            when (format) {
                DocumentFormat.PDF -> {
                    val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@withContext null
                    try {
                        val renderer = PdfRenderer(pfd)
                        if (renderer.pageCount <= 0) {
                            renderer.close()
                            pfd.close()
                            return@withContext null
                        }
                        DocumentImportSession(fileName, DocumentFormat.PDF, uri, pfd, renderer)
                    } catch (_: Exception) {
                        pfd.close()
                        null
                    }
                }
                DocumentFormat.CSV -> {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: return@withContext null
                    val pages = parseCsvToPages(text, fileName)
                    if (pages.isEmpty()) null else DocumentImportSession(fileName, DocumentFormat.CSV, uri, virtualPages = pages)
                }
                DocumentFormat.XLSX -> {
                    val pages = context.contentResolver.openInputStream(uri)?.use { parseXlsxToPages(it) }.orEmpty()
                    if (pages.isEmpty()) null else DocumentImportSession(fileName, DocumentFormat.XLSX, uri, virtualPages = pages)
                }
                DocumentFormat.DOCX -> {
                    val pages = context.contentResolver.openInputStream(uri)?.use { parseDocxToPages(it) }.orEmpty()
                    if (pages.isEmpty()) null else DocumentImportSession(fileName, DocumentFormat.DOCX, uri, virtualPages = pages)
                }
                DocumentFormat.PPTX -> {
                    val pages = context.contentResolver.openInputStream(uri)?.use { parsePptxToPages(it) }.orEmpty()
                    if (pages.isEmpty()) null else DocumentImportSession(fileName, DocumentFormat.PPTX, uri, virtualPages = pages)
                }
                DocumentFormat.UNKNOWN -> null
            }
        }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Document"
    }

    fun parseCsvToPages(csvText: String, titlePrefix: String = "Sheet"): List<VirtualDocumentPage.TablePage> {
        val allRows = csvText.lines()
            .filter { it.isNotBlank() }
            .map { parseCsvLine(it) }
        if (allRows.isEmpty()) return emptyList()
        val chunked = allRows.chunked(24)
        return chunked.mapIndexed { idx, chunk ->
            val label = if (chunked.size == 1) titlePrefix else "$titlePrefix (${idx + 1})"
            VirtualDocumentPage.TablePage(label, chunk)
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    out.add(sb.toString().trim())
                    sb.setLength(0)
                }
                else -> sb.append(ch)
            }
            i++
        }
        out.add(sb.toString().trim())
        return out
    }

    fun parseXlsxToPages(input: InputStream): List<VirtualDocumentPage.TablePage> {
        val entries = readZipEntries(input)
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetNames = entries["xl/workbook.xml"]?.let { parseWorkbookSheetNames(it) } ?: emptyList()
        val sheetPaths = entries.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sortedBy { it.removePrefix("xl/worksheets/sheet").removeSuffix(".xml").toIntOrNull() ?: 999 }

        val pages = mutableListOf<VirtualDocumentPage.TablePage>()
        sheetPaths.forEachIndexed { idx, path ->
            val xmlBytes = entries[path] ?: return@forEachIndexed
            val rows = parseWorksheetRows(xmlBytes, sharedStrings)
            if (rows.isNotEmpty()) {
                val baseTitle = sheetNames.getOrNull(idx) ?: "Sheet ${idx + 1}"
                val chunks = rows.chunked(24)
                chunks.forEachIndexed { cIdx, chunk ->
                    val label = if (chunks.size == 1) baseTitle else "$baseTitle (${cIdx + 1})"
                    pages.add(VirtualDocumentPage.TablePage(label, chunk))
                }
            }
        }
        return pages
    }

    fun parseDocxToPages(input: InputStream): List<VirtualDocumentPage.TextPage> {
        val entries = readZipEntries(input)
        val docXml = entries["word/document.xml"] ?: return emptyList()
        val paragraphs = extractXmlParagraphs(docXml, paragraphTag = "p", textTag = "t")
            .ifEmpty { listOf("(Empty Word Document)") }
        val chunks = paragraphs.chunked(26)
        return chunks.mapIndexed { idx, lines ->
            VirtualDocumentPage.TextPage("Page ${idx + 1}", lines, isSlide = false)
        }
    }

    fun parsePptxToPages(input: InputStream): List<VirtualDocumentPage.TextPage> {
        val entries = readZipEntries(input)
        val slidePaths = entries.keys
            .filter { it.startsWith("ppt/slides/slide") && it.endsWith(".xml") }
            .sortedBy { it.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: 999 }

        val pages = mutableListOf<VirtualDocumentPage.TextPage>()
        slidePaths.forEachIndexed { idx, path ->
            val xml = entries[path] ?: return@forEachIndexed
            val lines = extractXmlParagraphs(xml, paragraphTag = "p", textTag = "t")
                .ifEmpty { listOf("Slide ${idx + 1}") }
            pages.add(VirtualDocumentPage.TextPage("Slide ${idx + 1}", lines, isSlide = true))
        }
        return pages
    }

    private fun readZipEntries(input: InputStream): Map<String, ByteArray> {
        val map = LinkedHashMap<String, ByteArray>()
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    map[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inSi = false
        var inT = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> { inSi = true; sb.setLength(0) }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inSi && inT) sb.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inT = false
                    "si" -> { inSi = false; list.add(sb.toString()) }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorkbookSheetNames(xmlBytes: ByteArray): List<String> {
        val names = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "sheet") {
                val name = parser.getAttributeValue(null, "name")
                if (!name.isNullOrBlank()) names.add(name)
            }
            event = parser.next()
        }
        return names
    }

    private fun parseWorksheetRows(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var currentRow = mutableListOf<Pair<Int, String>>()
        var cellCol = 0
        var cellType = ""
        var inValue = false
        var inInlineText = false
        val valBuf = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRow = mutableListOf()
                    "c" -> {
                        val ref = parser.getAttributeValue(null, "r").orEmpty()
                        cellCol = parseColumnIndex(ref, currentRow.size)
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        valBuf.setLength(0)
                    }
                    "v" -> inValue = true
                    "t" -> inInlineText = true
                }
                XmlPullParser.TEXT -> if (inValue || inInlineText) valBuf.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inValue = false
                    "t" -> inInlineText = false
                    "c" -> {
                        val raw = valBuf.toString().trim()
                        val resolved = if (cellType == "s") {
                            val idx = raw.toIntOrNull()
                            if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                        } else raw
                        currentRow.add(Pair(cellCol, resolved))
                    }
                    "row" -> {
                        if (currentRow.isNotEmpty()) {
                            val maxCol = (currentRow.maxOfOrNull { it.first } ?: 0).coerceAtMost(11)
                            val rowArr = MutableList(maxCol + 1) { "" }
                            for ((col, text) in currentRow) {
                                if (col in 0..maxCol) rowArr[col] = text
                            }
                            if (rowArr.any { it.isNotBlank() }) rows.add(rowArr)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun parseColumnIndex(cellRef: String, fallbackCol: Int): Int {
        val letters = cellRef.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return fallbackCol
        var col = 0
        for (ch in letters) {
            col = col * 26 + (ch - 'A' + 1)
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun extractXmlParagraphs(xmlBytes: ByteArray, paragraphTag: String, textTag: String): List<String> {
        val lines = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inParagraph = false
        var inText = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val local = parser.name.substringAfter(':')
                    if (local == paragraphTag) {
                        inParagraph = true
                        sb.setLength(0)
                    } else if (inParagraph && local == textTag) {
                        inText = true
                    }
                }
                XmlPullParser.TEXT -> if (inParagraph && inText) sb.append(parser.text)
                XmlPullParser.END_TAG -> {
                    val local = parser.name.substringAfter(':')
                    if (local == textTag) {
                        inText = false
                    } else if (local == paragraphTag) {
                        inParagraph = false
                        val text = sb.toString().trim()
                        if (text.isNotEmpty()) lines.add(text)
                    }
                }
            }
            event = parser.next()
        }
        return lines
    }

    fun renderVirtualPageBitmap(page: VirtualDocumentPage, targetWidth: Int): Bitmap {
        val w = targetWidth.coerceIn(180, 2000)
        return when (page) {
            is VirtualDocumentPage.TablePage -> {
                val colCount = (page.rows.maxOfOrNull { it.size } ?: 1).coerceIn(1, 10)
                val rowCount = page.rows.size.coerceAtLeast(1)
                val headerH = (w * 0.07f).coerceAtLeast(18f)
                val rowH = (w * 0.045f).coerceAtLeast(14f)
                val pad = w * 0.03f
                val h = (pad * 2 + headerH + rowH * rowCount).toInt().coerceIn((w * 0.65f).toInt(), (w * 1.45f).toInt())
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(Color.WHITE)

                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#0F172A")
                    textSize = (w * 0.028f).coerceAtLeast(9f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(page.title, pad, pad + headerH * 0.6f, titlePaint)

                val tableTop = pad + headerH
                val tableW = w - pad * 2
                val colW = tableW / colCount
                val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = (w * 0.020f).coerceAtLeast(7f)
                    typeface = Typeface.SANS_SERIF
                }
                val bgPaint = Paint()
                val borderPaint = Paint().apply {
                    color = Color.parseColor("#CBD5E1")
                    strokeWidth = (w * 0.0015f).coerceAtLeast(1f)
                    style = Paint.Style.STROKE
                }

                for (r in 0 until min(rowCount, 24)) {
                    val y = tableTop + r * rowH
                    bgPaint.color = when {
                        r == 0 -> Color.parseColor("#1E293B")
                        r % 2 == 1 -> Color.parseColor("#F8FAFC")
                        else -> Color.WHITE
                    }
                    canvas.drawRect(pad, y, pad + tableW, y + rowH, bgPaint)
                    canvas.drawRect(pad, y, pad + tableW, y + rowH, borderPaint)
                    cellPaint.color = if (r == 0) Color.WHITE else Color.parseColor("#1E293B")
                    cellPaint.typeface = if (r == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT

                    val row = page.rows[r]
                    for (c in 0 until colCount) {
                        val x = pad + c * colW
                        canvas.drawLine(x, y, x, y + rowH, borderPaint)
                        val cellText = row.getOrNull(c).orEmpty()
                        if (cellText.isNotEmpty()) {
                            val clipped = cellText.take(18)
                            canvas.drawText(clipped, x + w * 0.008f, y + rowH * 0.68f, cellPaint)
                        }
                    }
                }
                bmp
            }
            is VirtualDocumentPage.TextPage -> {
                val h = if (page.isSlide) (w * 9f / 16f).toInt() else (w * 1.414f).toInt()
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(Color.WHITE)

                val pad = w * 0.06f
                if (page.isSlide) {
                    val accent = Paint().apply { color = Color.parseColor("#0284C7") }
                    canvas.drawRect(0f, 0f, w.toFloat(), (w * 0.018f).coerceAtLeast(4f), accent)
                }

                val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#0F172A")
                    textSize = (w * if (page.isSlide) 0.036f else 0.026f).coerceAtLeast(9f)
                    typeface = Typeface.SANS_SERIF
                }
                val body = page.lines.joinToString("\n\n")
                val layout = StaticLayout.Builder
                    .obtain(body, 0, body.length, textPaint, (w - pad * 2).toInt().coerceAtLeast(40))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.25f)
                    .build()
                canvas.save()
                canvas.translate(pad, pad)
                layout.draw(canvas)
                canvas.restore()
                bmp
            }
        }
    }
}
