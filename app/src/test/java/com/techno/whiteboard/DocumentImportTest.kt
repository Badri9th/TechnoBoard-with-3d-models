package com.techno.whiteboard

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import com.techno.whiteboard.canvas.WhiteboardCanvasView
import com.techno.whiteboard.pdf.DocumentFormat
import com.techno.whiteboard.pdf.DocumentImportParser
import com.techno.whiteboard.pdf.ImportArrangeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DocumentImportTest {

    @Test
    fun detectFormatRecognizesPdfDocxXlsxCsvAndPptx() {
        assertEquals(DocumentFormat.PDF, DocumentImportParser.detectFormat("VP Direct.pdf", "application/pdf"))
        assertEquals(DocumentFormat.DOCX, DocumentImportParser.detectFormat("Notes.docx", null))
        assertEquals(DocumentFormat.XLSX, DocumentImportParser.detectFormat("Marks.xlsx", null))
        assertEquals(DocumentFormat.CSV, DocumentImportParser.detectFormat("Marks.csv", "text/csv"))
        assertEquals(DocumentFormat.PPTX, DocumentImportParser.detectFormat("Lesson.pptx", null))
    }

    @Test
    fun parseAndFormatPageRangeExpressionsWorkCorrectly() {
        assertEquals(setOf(1, 2, 3), DocumentImportParser.parsePageRangeExpression("1-3", 5))
        assertEquals(setOf(1, 3, 4, 5), DocumentImportParser.parsePageRangeExpression("1, 3-5", 5))
        assertEquals(setOf(1, 2, 3, 4), DocumentImportParser.parsePageRangeExpression("all", 4))
        assertEquals("1-3", DocumentImportParser.formatPageRangeExpression(setOf(1, 2, 3)))
        assertEquals("1, 3-4", DocumentImportParser.formatPageRangeExpression(setOf(1, 3, 4)))
    }

    @Test
    fun computeArrangeOffsetsSupportsRowGridAndStacked() {
        val widths = listOf(200f, 200f, 200f, 200f)
        val heights = listOf(300f, 300f, 300f, 300f)

        val row = DocumentImportParser.computeArrangeOffsets(widths, heights, ImportArrangeMode.ROW, 500f, 400f)
        assertEquals(4, row.size)
        assertTrue(row[1].x > row[0].x && row[2].x > row[1].x)
        assertEquals(400f, row[0].y, 0.1f)

        val grid = DocumentImportParser.computeArrangeOffsets(widths, heights, ImportArrangeMode.GRID, 500f, 400f)
        assertEquals(4, grid.size)
        assertTrue(grid[1].x > grid[0].x)
        assertTrue(grid[2].y > grid[0].y)

        val stacked = DocumentImportParser.computeArrangeOffsets(widths, heights, ImportArrangeMode.STACKED, 500f, 400f)
        assertEquals(4, stacked.size)
        assertEquals(28f, stacked[1].x - stacked[0].x, 0.1f)
        assertEquals(28f, stacked[1].y - stacked[0].y, 0.1f)
    }

    @Test
    fun parseCsvXlsxDocxAndPptxRenderValidBitmaps() {
        // 1. CSV
        val csvPages = DocumentImportParser.parseCsvToPages("Name,Score\nAlice,95\nBob,88", "Grades")
        assertEquals(1, csvPages.size)
        val csvBmp = DocumentImportParser.renderVirtualPageBitmap(csvPages[0], 600)
        assertTrue(csvBmp.width == 600 && csvBmp.height > 200)

        // 2. XLSX
        val xlsxBytes = buildZip(
            mapOf(
                "xl/sharedStrings.xml" to """<sst><si><t>Topic</t></si><si><t>Physics</t></si></sst>""",
                "xl/workbook.xml" to """<workbook><sheets><sheet name="Syllabus" sheetId="1"/></sheets></workbook>""",
                "xl/worksheets/sheet1.xml" to """<worksheet><sheetData><row><c r="A1" t="s"><v>0</v></c></row><row><c r="A2" t="s"><v>1</v></c></row></sheetData></worksheet>"""
            )
        )
        val xlsxPages = DocumentImportParser.parseXlsxToPages(ByteArrayInputStream(xlsxBytes))
        assertEquals(1, xlsxPages.size)
        assertEquals("Syllabus", xlsxPages[0].title)
        val xlsxBmp = DocumentImportParser.renderVirtualPageBitmap(xlsxPages[0], 600)
        assertTrue(xlsxBmp.width == 600 && xlsxBmp.height > 200)

        // 3. DOCX
        val docxBytes = buildZip(
            mapOf(
                "word/document.xml" to """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body><w:p><w:r><w:t>Chapter 1: Motion</w:t></w:r></w:p></w:body></w:document>"""
            )
        )
        val docxPages = DocumentImportParser.parseDocxToPages(ByteArrayInputStream(docxBytes))
        assertEquals(1, docxPages.size)
        assertTrue(docxPages[0].lines.contains("Chapter 1: Motion"))

        // 4. PPTX
        val pptxBytes = buildZip(
            mapOf(
                "ppt/slides/slide1.xml" to """<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><p:cSld><p:spTree><p:sp><p:txBody><a:p><a:r><a:t>Solar System Slides</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld></p:sld>"""
            )
        )
        val pptxPages = DocumentImportParser.parsePptxToPages(ByteArrayInputStream(pptxBytes))
        assertEquals(1, pptxPages.size)
        assertTrue(pptxPages[0].isSlide)
        val slideBmp = DocumentImportParser.renderVirtualPageBitmap(pptxPages[0], 800)
        assertEquals(800, slideBmp.width)
        assertEquals(450, slideBmp.height)
    }

    @Test
    fun addImportedDocumentPagesPlacesObjectsAndSupportsUndo() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        val canvas = WhiteboardCanvasView(ctx)
        canvas.layout(0, 0, 1200, 800)

        val pages = listOf(
            Bitmap.createBitmap(400, 560, Bitmap.Config.ARGB_8888),
            Bitmap.createBitmap(400, 560, Bitmap.Config.ARGB_8888),
            Bitmap.createBitmap(400, 560, Bitmap.Config.ARGB_8888)
        )
        canvas.addImportedDocumentPages(pages, ImportArrangeMode.ROW)

        val imgField = WhiteboardCanvasView::class.java.getDeclaredField("images").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val imagesList = imgField.get(canvas) as MutableList<*>
        assertEquals(3, imagesList.size)

        canvas.undo()
        assertEquals(0, imagesList.size)
    }

    @Test
    fun shapes2DHas3RowsAndNewDialogsInflateCleanly() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        val inflater = LayoutInflater.from(ctx)

        val shapesRoot = inflater.inflate(R.layout.dialog_shapes_customizer, null, false)
        assertNotNull(shapesRoot.findViewById<android.view.View>(R.id.tabShapeFrequent))
        assertNotNull(shapesRoot.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvShapeCatalogGrid))
        assertTrue(com.techno.whiteboard.shapes.ShapeCatalog.twoDShapes.size >= 50)
        assertTrue(com.techno.whiteboard.shapes.ShapeCatalog.lineShapes.size >= 50)
        assertTrue(com.techno.whiteboard.shapes.ShapeCatalog.threeDShapes.size >= 50)
        assertTrue(com.techno.whiteboard.shapes.ShapeCatalog.mathShapes.size >= 50)
        assertTrue(com.techno.whiteboard.shapes.ShapeCatalog.getFrequentlyUsed(ctx).isNotEmpty())

        val numRoot = inflater.inflate(R.layout.dialog_number_input, null, false)
        assertNotNull(numRoot.findViewById<TextView>(R.id.tvNumberDialogTitle))
        assertNotNull(numRoot.findViewById<TextView>(R.id.btnNumberDialogConfirm))

        val importRoot = inflater.inflate(R.layout.dialog_import_pages, null, false)
        assertNotNull(importRoot.findViewById<TextView>(R.id.btnArrangeRow))
        assertNotNull(importRoot.findViewById<TextView>(R.id.btnQualityMaximum))
        assertNotNull(importRoot.findViewById<TextView>(R.id.btnImportConfirm))
    }

    @Test
    fun importedDocumentsStartLockedWithLockMenuAboveDraw_normalImagesDoNot() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        val canvas = WhiteboardCanvasView(ctx)
        canvas.layout(0, 0, 1200, 800)

        // Normal image has NO lock option and starts unlocked
        val normalImg = com.techno.whiteboard.model.WhiteboardImage(
            bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888),
            x = 300f,
            y = 300f,
            width = 200f,
            height = 200f
        )
        assertEquals(false, normalImg.isDocumentPage)
        assertEquals(false, normalImg.isLocked)
        val normalDrawRect = normalImg.getDrawRowRect(1.0f)
        assertEquals(
            com.techno.whiteboard.model.ImageHandleType.ACTION_DRAW,
            normalImg.getHandleHit(normalDrawRect.centerX(), normalDrawRect.centerY(), 1.0f)
        )

        // Imported document pages start locked with Lock row ABOVE Draw
        canvas.addImportedDocumentPages(
            listOf(Bitmap.createBitmap(400, 560, Bitmap.Config.ARGB_8888)),
            ImportArrangeMode.ROW
        )
        val imgField = WhiteboardCanvasView::class.java.getDeclaredField("images").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val imagesList = imgField.get(canvas) as List<com.techno.whiteboard.model.WhiteboardImage>
        val docImg = imagesList.first()
        assertTrue(docImg.isDocumentPage)
        assertTrue(docImg.isLocked)

        val lockRect = docImg.getLockRowRect(1.0f)
        val drawRect = docImg.getDrawRowRect(1.0f)
        assertTrue("Lock row must be above Draw row", lockRect.bottom <= drawRect.top + 0.5f)
        assertEquals(
            com.techno.whiteboard.model.ImageHandleType.ACTION_LOCK_TOGGLE,
            docImg.getHandleHit(lockRect.centerX(), lockRect.centerY(), 1.0f)
        )
        assertEquals(
            com.techno.whiteboard.model.ImageHandleType.ACTION_DRAW,
            docImg.getHandleHit(drawRect.centerX(), drawRect.centerY(), 1.0f)
        )
        // Resize handles are disabled while locked
        val dst = docImg.getDstRect()
        assertEquals(
            com.techno.whiteboard.model.ImageHandleType.NONE,
            docImg.getHandleHit(dst.right, dst.bottom, 1.0f)
        )

        // Tap Lock toggle -> unlocks document and enables resize handles
        val t0 = android.os.SystemClock.uptimeMillis()
        val down = android.view.MotionEvent.obtain(t0, t0, android.view.MotionEvent.ACTION_DOWN, lockRect.centerX(), lockRect.centerY(), 0)
        val up = android.view.MotionEvent.obtain(t0, t0 + 20, android.view.MotionEvent.ACTION_UP, lockRect.centerX(), lockRect.centerY(), 0)
        canvas.dispatchTouchEvent(down)
        canvas.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
        assertEquals(false, docImg.isLocked)
        assertEquals(
            com.techno.whiteboard.model.ImageHandleType.BOTTOM_RIGHT,
            docImg.getHandleHit(dst.right, dst.bottom, 1.0f)
        )
    }

    private fun buildZip(files: Map<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, content) in files) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
