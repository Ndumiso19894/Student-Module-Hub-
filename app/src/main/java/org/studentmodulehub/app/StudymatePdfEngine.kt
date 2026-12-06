package org.studentmodulehub.app

import android.content.Context
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import io.legere.pdfiumandroid.PdfiumCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Studymate's PDF engine boundary.
 *
 * PDFium owns PDF parsing and page rasterisation. Android PdfRenderer is deliberately
 * not used here. All native PDF work is performed on Dispatchers.IO.
 */
internal object StudymatePdfEngine {
    suspend fun pageCount(context: Context, source: File): Int = withContext(Dispatchers.IO) {
        requireReadablePdf(source)
        openDocument<Int>(context, source) { document ->
            document.getPageCount().also { count ->
                check(count > 0) { "This PDF contains no pages." }
            }
        }
    }

    suspend fun renderPage(
        context: Context,
        source: File,
        pageIndex: Int,
        maxWidth: Int,
        maxHeight: Int
    ): Bitmap = withContext(Dispatchers.IO) {
        requireReadablePdf(source)
        require(maxWidth > 0 && maxHeight > 0) { "Invalid PDF render dimensions." }
        openDocument<Bitmap>(context, source) { document ->
            require(pageIndex in 0 until document.getPageCount()) { "This PDF page is unavailable." }
            val page = document.openPage(pageIndex)
                ?: throw IOException("PDFium could not open page ${pageIndex + 1}.")
            page.use {
                val pageSize = it.getPageSize(320)
                val scale = minOf(
                    maxWidth.toFloat() / pageSize.width.toFloat(),
                    maxHeight.toFloat() / pageSize.height.toFloat()
                )
                val width = (pageSize.width * scale).toInt().coerceAtLeast(1)
                val height = (pageSize.height * scale).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                try {
                    it.renderPageBitmap(bitmap, 0, 0, width, height)
                    bitmap
                } catch (error: Exception) {
                    bitmap.recycle()
                    throw error
                }
            }
        }
    }

    private fun <T> openDocument(context: Context, source: File, block: (io.legere.pdfiumandroid.PdfDocument) -> T): T {
        val descriptor = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            val document = PdfiumCore(context.applicationContext).newDocument(descriptor)
            return document.use(block)
        } finally {
            runCatching { descriptor.close() }
        }
    }

    private fun requireReadablePdf(source: File) {
        if (!source.isFile || source.length() < 32L) {
            throw IOException("The downloaded PDF is missing or incomplete.")
        }
        val header = ByteArray(5)
        source.inputStream().use { input ->
            if (input.read(header) != header.size || String(header, Charsets.US_ASCII) != "%PDF-") {
                throw IOException("The downloaded file is not a valid PDF.")
            }
        }
    }
}
