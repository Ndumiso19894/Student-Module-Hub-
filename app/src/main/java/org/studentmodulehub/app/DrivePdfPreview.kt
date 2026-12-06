package org.studentmodulehub.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File

/**
 * Lightweight hand-off screen. Document rendering is delegated to Android apps;
 * Studymate does not bundle or run a native PDF rendering engine.
 */
@Composable
fun ViewerScreen(
    entry: Screen,
    backend: Backend,
    onBack: () -> Unit,
    onSaveToDevice: (File) -> Unit,
    onDownloaded: (File) -> Unit
) {
    val localFile = entry.localPdfPath?.let(::File)
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(entry.label.ifBlank { localFile?.name ?: entry.viewer?.name.orEmpty() }, style = MaterialTheme.typography.titleLarge)
        Text(
            "Studymate uses the apps installed on your device to open documents. Download a file first, then choose Open with.",
            style = MaterialTheme.typography.bodyMedium
        )
        if (localFile?.isFile == true) {
            Button(onClick = { onSaveToDevice(localFile) }) { Text("Open with") }
        }
        TextButton(onClick = onBack) { Text("Back to materials") }
    }
}
