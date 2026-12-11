package com.techno.whiteboard.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PdfAnnotationHelper(private val context: Context) {

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    var currentPageIndex = 0
        private set
    var pageCount = 0
        private set

    suspend fun openPdf(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            close()
            fileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            fileDescriptor?.let {
                pdfRenderer = PdfRenderer(it)
                pageCount = pdfRenderer?.pageCount ?: 0
                currentPageIndex = 0
                return@withContext pageCount > 0
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        false
    }

    suspend fun renderCurrentPage(targetWidth: Int = 1920): Bitmap? = withContext(Dispatchers.IO) {
        val renderer = pdfRenderer ?: return@withContext null
        if (currentPageIndex < 0 || currentPageIndex >= pageCount) return@withContext null

        try {
            val page = renderer.openPage(currentPageIndex)
            val aspectRatio = page.height.toFloat() / page.width.toFloat()
            val targetHeight = (targetWidth * aspectRatio).toInt()

            val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE) // PDF white background
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            return@withContext bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun hasNextPage(): Boolean = currentPageIndex + 1 < pageCount
    fun hasPreviousPage(): Boolean = currentPageIndex > 0

    fun nextPage(): Boolean {
        if (hasNextPage()) {
            currentPageIndex++
            return true
        }
        return false
    }

    fun previousPage(): Boolean {
        if (hasPreviousPage()) {
            currentPageIndex--
            return true
        }
        return false
    }

    fun close() {
        try {
            pdfRenderer?.close()
            fileDescriptor?.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        pdfRenderer = null
        fileDescriptor = null
        pageCount = 0
        currentPageIndex = 0
    }
}
