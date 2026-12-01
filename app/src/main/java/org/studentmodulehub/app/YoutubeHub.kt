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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private const val PERFECTZA_CHANNEL = "https://www.youtube.com/@perfectza"
private const val PERFECTZA_VIDEOS = "https://www.youtube.com/@perfectza/videos"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YoutubeHubScreen(featuredVideoUrl: String, onOpenChannel: () -> Unit) {
    val context = LocalContext.current
    PageHeader("PerfectZA · UNISA Student Videos", "Watch study guidance, assignment support and exam preparation from the PerfectZA channel.")
    if (featuredVideoUrl.isNotBlank()) {
        Text("FEATURED VIDEO", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(220.dp),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webChromeClient = WebChromeClient()
                    webViewClient = WebViewClient()
                    val id = Regex("(?:v=|youtu\\.be/)([A-Za-z0-9_-]{11})").find(featuredVideoUrl)?.groupValues?.get(1)
                    loadUrl(if (id != null) "https://www.youtube.com/embed/$id" else PERFECTZA_CHANNEL)
                }
            },
            update = { }
        )
    }
    Text("LATEST UPLOADS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Text("The channel's Videos page lists your newest uploads automatically. Refresh the page to see new videos after publishing.", style = MaterialTheme.typography.bodySmall)
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(560.dp),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                loadUrl(PERFECTZA_VIDEOS)
            }
        },
        update = { view -> if (view.url != PERFECTZA_VIDEOS) view.loadUrl(PERFECTZA_VIDEOS) }
    )
    OutlinedButton(onClick=onOpenChannel, modifier=Modifier.fillMaxWidth()) { Text("Open PerfectZA on YouTube") }
}
