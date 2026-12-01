package org.studentmodulehub.app

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import org.json.JSONObject

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DrivePdfPreviewScreen(
    pdf: DriveFolderPdf,
    folderId: String,
    backend: Backend,
    onBack: () -> Unit,
    onDownload: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var accessToken by remember(pdf.id) { mutableStateOf<String?>(null) }
    var loadError by remember(pdf.id) { mutableStateOf("") }

    LaunchedEffect(pdf.id) {
        try {
            accessToken = backend.currentAccessToken()
        } catch (error: Exception) {
            loadError = error.message ?: "Sign in again to preview this PDF."
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Document preview", style = MaterialTheme.typography.headlineMedium)
        Text(pdf.name, style = MaterialTheme.typography.titleMedium)
        Text("Review the first three pages before downloading. The preview uses secure, temporary page requests and does not add the PDF to My Files.", style = MaterialTheme.typography.bodySmall)
        if (loadError.isNotBlank()) {
            Text(loadError, color = MaterialTheme.colorScheme.error)
        } else if (accessToken == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Preparing secure preview…")
        } else {
            val url = BuildConfig.SUPABASE_URL.trimEnd('/') +
                "/functions/v1/drive-materials?action=preview_pdf&file_id=" +
                android.net.Uri.encode(pdf.id) + "&folder_id=" + android.net.Uri.encode(folderId)
            val html = remember(pdf.id, folderId, accessToken) {
                buildThreePagePreviewHtml(url, BuildConfig.SUPABASE_ANON_KEY, accessToken!!)
            }
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(560.dp),
                factory = {
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        webViewClient = WebViewClient()
                        loadDataWithBaseURL("https://cdnjs.cloudflare.com/ajax/libs/pdf.js/4.10.38/", html, "text/html", "UTF-8", null)
                    }
                },
                update = { }
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick=onBack, modifier=Modifier.weight(1f)) { Text("Back to materials") }
            Button(onClick=onDownload, modifier=Modifier.weight(1f), enabled=accessToken != null) { Text("Download PDF") }
        }
    }
}

private fun buildThreePagePreviewHtml(url: String, apiKey: String, accessToken: String): String {
    val safeUrl = JSONObject.quote(url)
    val safeKey = JSONObject.quote(apiKey)
    val safeToken = JSONObject.quote("Bearer $accessToken")
    return """
<!doctype html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>
body{font-family:Arial,sans-serif;background:#f4f7fc;color:#172554;margin:0;padding:12px}
#status{font-size:14px;color:#475569;padding:8px 2px}
.page{background:#fff;border-radius:12px;padding:8px;margin:0 0 14px;box-shadow:0 2px 10px #17255418}
.page h3{font-size:13px;color:#2563eb;margin:4px 4px 8px}
canvas{display:block;width:100%;height:auto}
#error{color:#b42318;white-space:pre-wrap;font-size:13px}
</style>
</head>
<body>
<div id="status">Loading secure document preview…</div>
<div id="pages"></div>
<div id="error"></div>
<script type="module">
import * as pdfjsLib from 'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/4.10.38/pdf.min.mjs';
pdfjsLib.GlobalWorkerOptions.workerSrc = 'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/4.10.38/pdf.worker.min.mjs';
const pdfUrl = $safeUrl;
const headers = { apikey: $safeKey, Authorization: $safeToken };
try {
  const task = pdfjsLib.getDocument({
    url: pdfUrl,
    httpHeaders: headers,
    rangeChunkSize: 65536,
    disableAutoFetch: true,
    disableStream: true
  });
  const pdf = await task.promise;
  const count = Math.min(pdf.numPages, 3);
  document.getElementById('status').textContent = 'Previewing ' + count + ' of ' + pdf.numPages + ' pages';
  for (let pageNumber = 1; pageNumber <= count; pageNumber++) {
    const page = await pdf.getPage(pageNumber);
    const viewport = page.getViewport({ scale: 1.15 });
    const wrap = document.createElement('section');
    wrap.className = 'page';
    const heading = document.createElement('h3');
    heading.textContent = 'Page ' + pageNumber;
    const canvas = document.createElement('canvas');
    canvas.width = Math.ceil(viewport.width);
    canvas.height = Math.ceil(viewport.height);
    wrap.appendChild(heading);
    wrap.appendChild(canvas);
    document.getElementById('pages').appendChild(wrap);
    await page.render({ canvasContext: canvas.getContext('2d'), viewport }).promise;
  }
  if (pdf.numPages < 3) {
    document.getElementById('status').textContent += ' · This document has fewer than three pages';
  }
} catch (error) {
  document.getElementById('status').textContent = 'Preview could not be loaded';
  document.getElementById('error').textContent = String(error && error.message ? error.message : error);
}
</script>
</body>
</html>
""".trimIndent()
}
