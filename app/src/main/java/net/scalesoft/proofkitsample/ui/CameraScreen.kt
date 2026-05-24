package net.scalesoft.proofkitsample.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import net.scalesoft.proofkitsample.AppState
import net.scalesoft.proofkitsample.ui.components.JsonCard
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CameraScreen(appState: AppState, onOpenCamera: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── Not configured warning ────────────────────────────────────────────
        if (!appState.isConfigured) {
            Card(colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            )) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer)
                    Text(
                        "Go to Setup and configure the SDK with your API key first.",
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        // ── Camera Configuration ──────────────────────────────────────────────
        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Camera Configuration", style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary)

                // Quality selector
                Text("Quality", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("max" to "MAX", "veryHigh" to "1080p", "high" to "720p")
                        .forEachIndexed { index, (value, label) ->
                            SegmentedButton(
                                shape    = SegmentedButtonDefaults.itemShape(index, 3),
                                onClick  = { appState.cameraConfig = appState.cameraConfig.copy(quality = value) },
                                selected = appState.cameraConfig.quality == value
                            ) { Text(label) }
                        }
                }

                SwitchRow("Include GPS Location", appState.cameraConfig.includeLocation) {
                    appState.cameraConfig = appState.cameraConfig.copy(includeLocation = it)
                }
                SwitchRow("Allow Video Recording", appState.cameraConfig.allowVideo) {
                    appState.cameraConfig = appState.cameraConfig.copy(allowVideo = it)
                }
                SwitchRow("Allow Quality Change", appState.cameraConfig.allowQualityChange) {
                    appState.cameraConfig = appState.cameraConfig.copy(allowQualityChange = it)
                }
                SwitchRow("Show Close Button", appState.cameraConfig.showCloseButton) {
                    appState.cameraConfig = appState.cameraConfig.copy(showCloseButton = it)
                }

                Text(
                    "These values are passed to NativeCameraHandler.initialize() on each launch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ── Launch camera ─────────────────────────────────────────────────────
        Card {
            Column(modifier = Modifier.padding(16.dp)) {
                Button(
                    onClick  = onOpenCamera,
                    enabled  = appState.isConfigured,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Camera, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Camera", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        // ── Last capture preview ──────────────────────────────────────────────
        val lastCapture = appState.captures.firstOrNull()
        if (lastCapture != null) {
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Last Capture", style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary)

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (lastCapture.mediaType == "photo" && lastCapture.fileExists) {
                            AsyncImage(
                                model    = File(lastCapture.filePath),
                                contentDescription = "Last capture",
                                modifier = Modifier.size(64.dp)
                            )
                        } else {
                            Surface(
                                modifier  = Modifier.size(64.dp),
                                shape     = MaterialTheme.shapes.small,
                                color     = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.VideoFile, contentDescription = null,
                                        modifier = Modifier.size(32.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp))
                                Text("Signed & saved",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                                    .format(Date(lastCapture.capturedAt)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                File(lastCapture.filePath).name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    var showBundle by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = { showBundle = !showBundle },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(if (showBundle) "Hide Signature Bundle" else "Show Signature Bundle",
                            style = MaterialTheme.typography.labelMedium)
                    }
                    if (showBundle) {
                        JsonCard(lastCapture.bundleJson)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
