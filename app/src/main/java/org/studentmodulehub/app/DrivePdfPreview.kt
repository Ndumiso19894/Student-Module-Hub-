package org.studentmodulehub.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private fun renderStudymatePdfPages(source: File): List<Bitmap> {
    val descriptor = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
    val rendered = ArrayList<Bitmap>()
    try {
        val renderer = PdfRenderer(descriptor)
        try {
            val pageCount = minOf(3, renderer.pageCount)
            check(pageCount > 0) { "This PDF has no pages." }
            for (index in 0 until pageCount) {
                val page = renderer.openPage(index)
                try {
                    val scale = minOf(720f / page.width.toFloat(), 1800f / page.height.toFloat())
                    val targetWidth = (page.width * scale).toInt().coerceAtLeast(1)
                    val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.RGB_565)
                    try {
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        rendered.add(bitmap)
                    } catch (error: Exception) {
                        bitmap.recycle()
                        throw error
                    }
                } finally {
                    page.close()
                }
            }
            return rendered
        } catch (error: Exception) {
            rendered.forEach { if (!it.isRecycled) it.recycle() }
            throw error
        } finally {
            renderer.close()
        }
    } finally {
        descriptor.close()
    }
}

@Composable
fun DrivePdfPreviewScreen(
    pdf: DriveFolderPdf,
    folderId: String,
    backend: Backend,
    onBack: () -> Unit,
    onDownload: () -> Unit
) {
    val context = LocalContext.current
    var pages by remember(pdf.id, folderId) { mutableStateOf<List<Bitmap>>(emptyList()) }
    DisposableEffect(pdf.id, folderId) {
        onDispose {
            pages.forEach { if (!it.isRecycled) it.recycle() }
        }
    }
    var loading by remember(pdf.id, folderId) { mutableStateOf(true) }
    var accessReady by remember(pdf.id, folderId) { mutableStateOf(false) }
    var loadError by remember(pdf.id, folderId) { mutableStateOf("") }
    var retryCount by remember(pdf.id, folderId) { mutableIntStateOf(0) }

    LaunchedEffect(pdf.id, folderId, retryCount) {
        loading = true
        loadError = ""
        pages.forEach { if (!it.isRecycled) it.recycle() }
        pages = emptyList()
        accessReady = false
        try {
            backend.currentAccessToken()
            accessReady = true
            pages = withContext(Dispatchers.IO) {
                val cache = studymateCacheDirectory(context, "pdf-preview-source")
                val safeId = drivePdfPreviewCacheKey(pdf.id, folderId)
                val source = File(cache, "$safeId.pdf")
                backend.ensureDrivePdfPreviewSource(pdf.id, folderId, source)
                try {
                    renderStudymatePdfPages(source)
                } catch (cachedError: Exception) {
                    // A cached PDF can have a valid header and EOF marker but
                    // still be unreadable by Android PdfRenderer. Evict it,
                    // download a clean copy once, then retry the renderer.
                    source.delete()
                    backend.ensureDrivePdfPreviewSource(pdf.id, folderId, source, forceRefresh = true)
                    try {
                        renderStudymatePdfPages(source)
                    } catch (freshError: Exception) {
                        throw java.io.IOException(
                            "This PDF could not be rendered on this device. Download it to open it in a PDF reader.",
                            freshError
                        )
                    }
                }
            }
        } catch (error: Exception) {
            android.util.Log.e("StudentModuleHub", "PDF preview failed for ${pdf.id}", error)
            loadError = error.message?.takeIf { it.isNotBlank() }
                ?: "We could not display this PDF. Check your connection and try again, or download the document."
        } finally {
            loading = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        when {
            loading -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    "Preparing the first pages of this document…",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            loadError.isNotBlank() -> {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(loadError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { retryCount++ }) { Text("Retry preview") }
                }
            }
            else -> {
                Text(
                    "Preview pages: ${pages.size}. Scroll to read",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(pages) { index, bitmap ->
                        Column {
                            Text(
                                "Page ${index + 1}",
                                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                shadowElevation = 2.dp,
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "PDF page ${index + 1}",
                                    modifier = Modifier.fillMaxWidth(),
                                    contentScale = ContentScale.FillWidth
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                Text("Back to materials")
            }
            Button(
                onClick = onDownload,
                modifier = Modifier.weight(1f),
                enabled = accessReady && !loading
            ) {
                Text("Download PDF")
            }
        }
    }
}
