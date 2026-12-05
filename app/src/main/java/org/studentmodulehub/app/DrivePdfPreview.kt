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
    var loading by remember(pdf.id, folderId) { mutableStateOf(true) }
    var accessReady by remember(pdf.id, folderId) { mutableStateOf(false) }
    var loadError by remember(pdf.id, folderId) { mutableStateOf("") }
    var retryCount by remember(pdf.id, folderId) { mutableIntStateOf(0) }

    LaunchedEffect(pdf.id, folderId, retryCount) {
        loading = true
        loadError = ""
        pages = emptyList()
        try {
            backend.currentAccessToken()
            accessReady = true
            pages = withContext(Dispatchers.IO) {
                val cache = File(context.cacheDir, "pdf-preview-source").apply { mkdirs() }
                val safeId = drivePdfPreviewCacheKey(pdf.id, folderId)
                val source = File(cache, "$safeId.pdf")
                backend.ensureDrivePdfPreviewSource(pdf.id, folderId, source)
                val descriptor = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
                try {
                    val renderer = PdfRenderer(descriptor)
                    try {
                        val pageCount = minOf(3, renderer.pageCount)
                        check(pageCount > 0) { "This PDF has no pages." }
                        val rendered = ArrayList<Bitmap>(pageCount)
                        for (index in 0 until pageCount) {
                            val page = renderer.openPage(index)
                            try {
                                val scale = minOf(720f / page.width.toFloat(), 1800f / page.height.toFloat())
                                val targetWidth = (page.width * scale).toInt().coerceAtLeast(1)
                                val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)
                                val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.RGB_565)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                rendered.add(bitmap)
                            } finally {
                                page.close()
                            }
                        }
                        rendered
                    } finally {
                        renderer.close()
                    }
                } finally {
                    descriptor.close()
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
