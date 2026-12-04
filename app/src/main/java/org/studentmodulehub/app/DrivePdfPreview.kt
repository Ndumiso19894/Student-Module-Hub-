package org.studentmodulehub.app

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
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
    var accessToken by remember(pdf.id) { mutableStateOf<String?>(null) }
    var loadError by remember(pdf.id) { mutableStateOf("") }

    LaunchedEffect(pdf.id) {
        try {
            accessToken = backend.currentAccessToken()
        } catch (_: Exception) {
            loadError = "Your session may have expired. Sign in again and retry the preview."
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Document preview", style = MaterialTheme.typography.headlineMedium)
        Text(pdf.name, style = MaterialTheme.typography.titleMedium)
        Text("Scroll through the preview below. Download the PDF if you need to save a copy.", style = MaterialTheme.typography.bodySmall)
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
                buildPdfPreviewHtml(url, BuildConfig.SUPABASE_ANON_KEY, accessToken!!)
            }
            key(pdf.id, folderId) {
                AndroidView(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    factory = {
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.loadsImagesAutomatically = true
                            webChromeClient = WebChromeClient()
                            webViewClient = WebViewClient()
                            loadDataWithBaseURL(
                                "https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/",
                                html,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    },
                    update = { }
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Back to materials") }
            Button(onClick = onDownload, modifier = Modifier.weight(1f), enabled = accessToken != null) { Text("Download PDF") }
        }
    }
}

private fun buildPdfPreviewHtml(url: String, apiKey: String, accessToken: String): String {
    val safeUrl = JSONObject.quote(url)
    val safeKey = JSONObject.quote(apiKey)
    val safeToken = JSONObject.quote("Bearer $accessToken")
    return """
<!doctype html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>
*{box-sizing:border-box}body{font-family:Arial,sans-serif;background:#F3F5F8;color:#071B35;margin:0;padding:12px}
#status{font-size:14px;color:#526174;padding:8px 2px} .page{background:#fff;border-radius:10px;padding:8px;margin:0 0 14px;box-shadow:0 1px 5px #071B3518}
.page h3{font-size:13px;color:#167D8D;margin:4px 4px 8px}canvas{display:block;width:100%;height:auto}
#error{color:#b42318;white-space:pre-wrap;font-size:13px}
</style>
<script src="https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.min.js"></script>
</head>
<body>
<div id="status">Loading document preview…</div><div id="pages"></div><div id="error"></div>
<script>
(async function(){
 const status=document.getElementById('status'), errorBox=document.getElementById('error');
 try {
  if(!window.pdfjsLib) throw new Error('The preview component could not be loaded. Check your internet connection.');
  pdfjsLib.GlobalWorkerOptions.workerSrc='https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.worker.min.js';
  const response=await fetch($safeUrl,{headers:{apikey:$safeKey,Authorization:$safeToken}});
  if(!response.ok) throw new Error(response.status===401?'Your session has expired. Sign in again.':'The document could not be retrieved. Please try again or download it.');
  const bytes=new Uint8Array(await response.arrayBuffer());
  if(!bytes.length) throw new Error('This PDF appears to be empty.');
  const pdf=await pdfjsLib.getDocument({data:bytes}).promise;
  status.textContent='Previewing '+pdf.numPages+' page'+(pdf.numPages===1?'':'s');
  for(let n=1;n<=pdf.numPages;n++){
   const page=await pdf.getPage(n), viewport=page.getViewport({scale:1.25});
   const wrap=document.createElement('section');wrap.className='page';
   const heading=document.createElement('h3');heading.textContent='Page '+n;
   const canvas=document.createElement('canvas'),ctx=canvas.getContext('2d');
   const ratio=Math.min(window.devicePixelRatio||1,2);
   canvas.width=Math.ceil(viewport.width*ratio);canvas.height=Math.ceil(viewport.height*ratio);
   canvas.style.width='100%';canvas.style.height='auto';
   wrap.appendChild(heading);wrap.appendChild(canvas);document.getElementById('pages').appendChild(wrap);
   await page.render({canvasContext:ctx,viewport:page.getViewport({scale:1.25*ratio})}).promise;
  }
 } catch(e) {
  status.textContent='Preview unavailable';
  errorBox.textContent=e && e.message ? e.message : 'We could not display this PDF. Please download it and try again.';
 }
})();
</script>
</body></html>
""".trimIndent()
}
