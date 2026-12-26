package org.studentmodulehub.app

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private const val PERFECTZA_CHANNEL = "https://www.youtube.com/@perfectza"
private const val PERFECTZA_VIDEOS = "https://www.youtube.com/@perfectza/videos"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YoutubeHubScreen(featuredVideoUrl: String, onOpenChannel: () -> Unit) {
    val context = LocalContext.current
    val featuredId = Regex("(?:v=|youtu\\.be/|embed/)([A-Za-z0-9_-]{11})")
        .find(featuredVideoUrl)?.groupValues?.get(1)
    var featuredLoading by remember(featuredId) { mutableStateOf(featuredId != null) }
    var latestLoading by remember { mutableStateOf(true) }

    PageHeader("PerfectZA · UNISA Student Videos", "Watch study guidance, assignment support and exam preparation from the PerfectZA channel.")

    if (featuredId != null) {
        Text("FEATURED VIDEO", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Box(Modifier.fillMaxWidth().height(230.dp)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = true
                    settings.allowContentAccess = false
                    settings.allowFileAccess = false
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            featuredLoading = true
                        }
                        override fun onPageFinished(view: WebView?, url: String?) {
                            featuredLoading = false
                        }
                    }
                    val html = """
                        <!doctype html><html><head>
                        <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
                        <style>html,body{margin:0;padding:0;background:#071b35;height:100%;overflow:hidden}
                        .frame{position:relative;width:100%;height:100%}
                        iframe{position:absolute;inset:0;width:100%;height:100%;border:0}</style>
                        </head><body><div class="frame">
                        <iframe src="https://www.youtube-nocookie.com/embed/$featuredId?playsinline=1&rel=0"
                        title="PerfectZA featured video" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
                        referrerpolicy="strict-origin-when-cross-origin" allowfullscreen></iframe>
                        </div></body></html>
                    """.trimIndent()
                    loadDataWithBaseURL("https://www.youtube.com/", html, "text/html", "UTF-8", null)
                }
            }
        )
        if (featuredLoading) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
        }
        OutlinedButton(onClick = {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$featuredId")))
        }, modifier = Modifier.fillMaxWidth()) { Text("Open featured video on YouTube") }
    }

    Text("LATEST UPLOADS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Text("Browse the newest videos from the PerfectZA channel.", style = MaterialTheme.typography.bodySmall)
    Box(Modifier.fillMaxWidth().height(560.dp)) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = true
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        latestLoading = true
                    }
                    override fun onPageFinished(view: WebView?, url: String?) {
                        latestLoading = false
                    }
                }
                loadUrl(PERFECTZA_VIDEOS, mapOf("Referer" to "https://www.youtube.com/"))
            }
        },
        update = { view ->
            if (view.url != PERFECTZA_VIDEOS) view.loadUrl(PERFECTZA_VIDEOS, mapOf("Referer" to "https://www.youtube.com/"))
        }
    )
    if (latestLoading) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
    }
    OutlinedButton(onClick = onOpenChannel, modifier = Modifier.fillMaxWidth()) { Text("Open PerfectZA on YouTube") }
}
