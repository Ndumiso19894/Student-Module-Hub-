package org.studentmodulehub.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import java.io.File

private val pdfRendererMutex = Mutex()

private suspend fun readStudymatePdfPageCount(source: File): Int =
    pdfRendererMutex.withLock {
        withContext(Dispatchers.IO) {
            val descriptor = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                val renderer = PdfRenderer(descriptor)
                try {
                    renderer.pageCount.also { check(it > 0) { "This PDF has no pages." } }
                } finally {
                    renderer.close()
                }
            } finally {
                descriptor.close()
            }
        }
    }

private suspend fun renderStudymatePdfPage(source: File, pageIndex: Int): Bitmap =
    pdfRendererMutex.withLock {
        withContext(Dispatchers.IO) {
            val descriptor = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                val renderer = PdfRenderer(descriptor)
                try {
                    require(pageIndex in 0 until renderer.pageCount) { "This PDF page is unavailable." }
                    val page = renderer.openPage(pageIndex)
                    try {
                        val scale = minOf(900f / page.width.toFloat(), 1350f / page.height.toFloat())
                        val width = (page.width * scale).toInt().coerceAtLeast(1)
                        val height = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        try {
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        } catch (error: Exception) {
                            bitmap.recycle()
                            throw error
                        }
                    } finally {
                        page.close()
                    }
                } finally {
                    renderer.close()
                }
            } finally {
                descriptor.close()
            }
        }
    }

@Composable
private fun StudymatePdfPage(source: File, pageIndex: Int) {
    var bitmap by remember(source.absolutePath, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(source.absolutePath, pageIndex) { mutableStateOf("") }
    var retry by remember(source.absolutePath, pageIndex) { mutableIntStateOf(0) }
    var zoom by remember(source.absolutePath, pageIndex) { mutableFloatStateOf(1f) }

    LaunchedEffect(source.absolutePath, pageIndex, retry) {
        bitmap?.let { if (!it.isRecycled) it.recycle() }
        bitmap = null
        loadError = ""
        try {
            bitmap = renderStudymatePdfPage(source, pageIndex)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            loadError = error.message?.takeIf { it.isNotBlank() }
                ?: "Android could not render this PDF page."
            android.util.Log.w("Studymate", "Could not render PDF page " + (pageIndex + 1) + ".", error)
        }
    }
    DisposableEffect(bitmap) {
        onDispose { bitmap?.let { if (!it.isRecycled) it.recycle() } }
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            "Page " + (pageIndex + 1),
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        when {
            bitmap != null && !bitmap!!.isRecycled -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    shadowElevation = 2.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = "PDF page " + (pageIndex + 1),
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(pageIndex) {
                                detectTransformGestures { _, _, zoomChange, _ ->
                                    zoom = (zoom * zoomChange).coerceIn(1f, 4f)
                                }
                            }
                            .graphicsLayer(scaleX = zoom, scaleY = zoom),
                        contentScale = ContentScale.FillWidth
                    )
                }
                if (zoom > 1f) {
                    TextButton(onClick = { zoom = 1f }) { Text("Reset zoom") }
                }
            }
            loadError.isNotBlank() -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Page failed to load: " + loadError, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { retry++ }) { Text("Tap to retry") }
            }
            else -> LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun DrivePdfPreviewScreen(
    pdf: DriveFolderPdf,
    folderId: String,
    backend: Backend,
    onBack: () -> Unit,
    onDownloaded: (File) -> Unit,
    onSaveToDevice: (File) -> Unit
) {
    val context = LocalContext.current
    var source by remember(pdf.id, folderId) { mutableStateOf<File?>(null) }
    var pageCount by remember(pdf.id, folderId) { mutableIntStateOf(0) }
    var loading by remember(pdf.id, folderId) { mutableStateOf(true) }
    var accessReady by remember(pdf.id, folderId) { mutableStateOf(false) }
    var loadError by remember(pdf.id, folderId) { mutableStateOf("") }
    var retryCount by remember(pdf.id, folderId) { mutableIntStateOf(0) }

    LaunchedEffect(pdf.id, folderId, retryCount) {
        loading = true
        loadError = ""
        source = null
        pageCount = 0
        accessReady = false
        try {
            backend.currentAccessToken()
            accessReady = true
            val downloads = File(context.filesDir, "studymate-downloads").apply { mkdirs() }
            val safeId = pdf.id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
            val safeName = pdf.name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(140)
                .ifBlank { "study-material.pdf" }
                .let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }
            val downloadedFile = File(downloads, safeId + "-" + safeName)
            backend.ensureDrivePdfPreviewSource(
                pdf.id,
                folderId,
                downloadedFile,
                forceRefresh = retryCount > 0
            )
            pageCount = readStudymatePdfPageCount(downloadedFile)
            source = downloadedFile
            onDownloaded(downloadedFile)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            android.util.Log.e("StudentModuleHub", "PDF preview failed for " + pdf.id, error)
            loadError = error.message?.takeIf { it.isNotBlank() }
                ?: "We could not download or open this PDF. Check your connection and try again."
        } finally {
            if (currentCoroutineContext().isActive) loading = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        when {
            loading -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    "Downloading and preparing your PDF…",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            loadError.isNotBlank() -> {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(loadError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { retryCount++ }) { Text("Retry download") }
                }
            }
            source != null && pageCount > 0 -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(pageCount.toString() + " pages", style = MaterialTheme.typography.labelMedium)
                    Text("Pinch a page to zoom", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items((0 until pageCount).toList(), key = { it }) { index ->
                        StudymatePdfPage(source!!, index)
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
                onClick = { source?.let(onSaveToDevice) },
                modifier = Modifier.weight(1f),
                enabled = accessReady && !loading && source?.isFile == true
            ) {
                Text("Save to device")
            }
        }
    }
}
