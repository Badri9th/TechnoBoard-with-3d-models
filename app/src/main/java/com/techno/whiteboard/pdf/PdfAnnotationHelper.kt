package com.techno.whiteboard.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Manages thread-safe PDF page rendering, single/two-page side-by-side display,
 * direct jump-to-page navigation, and per-page indicator state.
 */
class PdfAnnotationHelper(private val context: Context) {

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private val renderLock = Any()

    var currentPageIndex = 0
        private set
    var pageCount = 0
        private set
    var isTwoPageMode = false
        private set

    suspend fun openPdf(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        synchronized(renderLock) {
            try {
                closeInternal()
                fileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
                fileDescriptor?.let {
                    pdfRenderer = PdfRenderer(it)
                    pageCount = pdfRenderer?.pageCount ?: 0
                    currentPageIndex = 0
                    isTwoPageMode = false
                    return@withContext pageCount > 0
                }
            } catch (e: Exception) {
                e.printStackTrace()
                closeInternal()
            }
            false
        }
    }

    /**
     * Thread-safely renders the active PDF page (or two side-by-side pages when [isTwoPageMode]
     * is enabled and a second page exists) into a single high-resolution white-backed Bitmap.
     */
    suspend fun renderCurrentPage(targetWidth: Int = 1600): Bitmap? = withContext(Dispatchers.IO) {
        synchronized(renderLock) {
            val renderer = pdfRenderer ?: return@withContext null
            if (currentPageIndex < 0 || currentPageIndex >= pageCount) return@withContext null

            try {
                if (isTwoPageMode && currentPageIndex + 1 < pageCount) {
                    val gapPx = 20
                    val halfWidth = ((targetWidth - gapPx) / 2).coerceAtLeast(320)
                    val leftBmp = renderSinglePageLocked(renderer, currentPageIndex, halfWidth)
                    val rightBmp = renderSinglePageLocked(renderer, currentPageIndex + 1, halfWidth)
                    if (leftBmp != null && rightBmp != null) {
                        val outH = maxOf(leftBmp.height, rightBmp.height)
                        val outW = leftBmp.width + gapPx + rightBmp.width
                        val combined = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(combined)
                        canvas.drawColor(Color.parseColor("#CBD5E1"))
                        canvas.drawBitmap(leftBmp, 0f, (outH - leftBmp.height) / 2f, null)
                        canvas.drawBitmap(rightBmp, (leftBmp.width + gapPx).toFloat(), (outH - rightBmp.height) / 2f, null)
                        leftBmp.recycle()
                        rightBmp.recycle()
                        return@withContext combined
                    }
                    return@withContext leftBmp ?: rightBmp
                } else {
                    return@withContext renderSinglePageLocked(renderer, currentPageIndex, targetWidth.coerceAtLeast(320))
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    private fun renderSinglePageLocked(renderer: PdfRenderer, pageIndex: Int, targetWidth: Int): Bitmap? {
        if (pageIndex < 0 || pageIndex >= renderer.pageCount) return null
        val page = renderer.openPage(pageIndex)
        return try {
            val safeW = page.width.coerceAtLeast(1)
            val aspectRatio = page.height.toFloat() / safeW.toFloat()
            val targetHeight = (targetWidth * aspectRatio).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        } finally {
            page.close()
        }
    }

    fun getStepSize(): Int = if (isTwoPageMode) 2 else 1

    fun hasNextPage(): Boolean = PdfNavigationLogic.hasNextPage(currentPageIndex, pageCount, isTwoPageMode)

    fun hasPreviousPage(): Boolean = PdfNavigationLogic.hasPreviousPage(currentPageIndex)

    fun nextPage(): Boolean {
        val next = PdfNavigationLogic.computeNextPageIndex(currentPageIndex, pageCount, isTwoPageMode)
        return if (next != null) {
            currentPageIndex = next
            true
        } else false
    }

    fun previousPage(): Boolean {
        val prev = PdfNavigationLogic.computePrevPageIndex(currentPageIndex, isTwoPageMode)
        return if (prev != null) {
            currentPageIndex = prev
            true
        } else false
    }

    fun jumpToPage(oneBasedPage: Int): Boolean {
        val target = PdfNavigationLogic.computeJumpPageIndex(oneBasedPage, pageCount, isTwoPageMode)
            ?: return false
        currentPageIndex = target
        return true
    }

    fun toggleTwoPageMode(): Boolean {
        isTwoPageMode = !isTwoPageMode
        currentPageIndex = PdfNavigationLogic.alignIndexForMode(currentPageIndex, pageCount, isTwoPageMode)
        return isTwoPageMode
    }

    fun getPageIndicatorText(): String =
        PdfNavigationLogic.formatPageIndicator(currentPageIndex, pageCount, isTwoPageMode)

    fun close() {
        synchronized(renderLock) {
            closeInternal()
        }
    }

    private fun closeInternal() {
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
        isTwoPageMode = false
    }
}

/**
 * Pure Kotlin navigation math for PDF single-page and side-by-side two-page views.
 */
object PdfNavigationLogic {
    fun hasNextPage(currentIndex: Int, pageCount: Int, twoPageMode: Boolean): Boolean {
        if (pageCount <= 0) return false
        val step = if (twoPageMode) 2 else 1
        return currentIndex + step < pageCount
    }

    fun hasPreviousPage(currentIndex: Int): Boolean = currentIndex > 0

    fun computeNextPageIndex(currentIndex: Int, pageCount: Int, twoPageMode: Boolean): Int? {
        if (!hasNextPage(currentIndex, pageCount, twoPageMode)) return null
        val step = if (twoPageMode) 2 else 1
        return (currentIndex + step).coerceAtMost(pageCount - 1)
    }

    fun computePrevPageIndex(currentIndex: Int, twoPageMode: Boolean): Int? {
        if (!hasPreviousPage(currentIndex)) return null
        val step = if (twoPageMode) 2 else 1
        return (currentIndex - step).coerceAtLeast(0)
    }

    fun computeJumpPageIndex(oneBasedPage: Int, pageCount: Int, twoPageMode: Boolean): Int? {
        if (pageCount <= 0 || oneBasedPage !in 1..pageCount) return null
        val rawIdx = oneBasedPage - 1
        return if (twoPageMode) (rawIdx / 2) * 2 else rawIdx
    }

    fun alignIndexForMode(currentIndex: Int, pageCount: Int, twoPageMode: Boolean): Int {
        if (pageCount <= 0) return 0
        val clamped = currentIndex.coerceIn(0, pageCount - 1)
        return if (twoPageMode) (clamped / 2) * 2 else clamped
    }

    fun formatPageIndicator(currentIndex: Int, pageCount: Int, twoPageMode: Boolean): String {
        if (pageCount <= 0) return "Page 0 / 0"
        return if (twoPageMode && currentIndex + 1 < pageCount) {
            "Pages ${currentIndex + 1}–${currentIndex + 2} / $pageCount"
        } else {
            "Page ${currentIndex + 1} / $pageCount"
        }
    }
}
