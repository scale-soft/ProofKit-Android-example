package net.scalesoft.proofkitsample.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import net.scalesoft.proofkit.ProofKit
import net.scalesoft.proofkitsample.AppState
import net.scalesoft.proofkitsample.data.CaptureRecord
import net.scalesoft.proofkitsample.ui.components.JsonCard
import net.scalesoft.proofkitsample.ui.components.VerificationResultCard
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ── List screen ───────────────────────────────────────────────────────────────

@Composable
fun CapturesScreen(
    appState:       AppState,
    onCaptureClick: (CaptureRecord) -> Unit
) {
    if (appState.captures.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("No Captures Yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Signed photos and videos appear here after you use the Camera tab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        items(appState.captures, key = { it.id }) { record ->
            CaptureRow(
                record  = record,
                onClick = { onCaptureClick(record) },
                onDelete = { appState.deleteCapture(record.id) }
            )
            HorizontalDivider(modifier = Modifier.padding(start = 88.dp))
        }
    }
}

@Composable
private fun CaptureRow(record: CaptureRecord, onClick: () -> Unit, onDelete: () -> Unit) {
    val verStatus = record.verificationJson?.let { json ->
        runCatching { JSONObject(json).optString("status") }.getOrNull()
    }
    val (statusColor, statusIcon) = when (verStatus) {
        "fullyVerified"     -> Color(0xFF2E7D32) to Icons.Default.VerifiedUser
        "partiallyVerified" -> Color(0xFFE65100) to Icons.Default.Warning
        "tampered", "unrecognizedSigner" -> Color(0xFFC62828) to Icons.Default.GppBad
        else -> null to null
    }

    var showDeleteDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Thumbnail
        Surface(
            modifier = Modifier.size(56.dp),
            shape    = MaterialTheme.shapes.small,
            color    = MaterialTheme.colorScheme.surfaceVariant
        ) {
            if (record.mediaType == "photo" && record.fileExists) {
                AsyncImage(
                    model              = File(record.filePath),
                    contentDescription = null,
                    contentScale       = ContentScale.Crop,
                    modifier           = Modifier.fillMaxSize()
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (record.mediaType == "video") Icons.Default.VideoFile
                        else Icons.Default.BrokenImage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Info
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(record.mediaType.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodyMedium)
                if (statusIcon != null && statusColor != null) {
                    Icon(statusIcon, contentDescription = null,
                        tint = statusColor, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault())
                    .format(Date(record.capturedAt)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                File(record.filePath).name,
                style   = MaterialTheme.typography.labelSmall,
                color   = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            if (!record.fileExists) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(12.dp))
                    Text("File missing", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }
        }

        IconButton(onClick = { showDeleteDialog = true }) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete",
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Icon(Icons.Default.ChevronRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp))
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title   = { Text("Delete Capture?") },
            text    = { Text("The media file and its signature record will be permanently deleted.") },
            confirmButton = {
                TextButton(onClick = { showDeleteDialog = false; onDelete() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

// ── Detail screen ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureDetailScreen(
    appState: AppState,
    record:   CaptureRecord,
    onBack:   () -> Unit
) {
    val scope         = rememberCoroutineScope()
    var isVerifying   by remember { mutableStateOf(false) }
    var verifyError   by remember { mutableStateOf("") }
    var showError     by remember { mutableStateOf(false) }

    val currentRecord = appState.captures.find { it.id == record.id } ?: record

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Capture") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // ── Media preview ─────────────────────────────────────────────────
            if (record.mediaType == "photo" && record.fileExists) {
                Card {
                    AsyncImage(
                        model              = File(record.filePath),
                        contentDescription = "Captured photo",
                        contentScale       = ContentScale.Fit,
                        modifier           = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                    )
                }
            } else {
                Surface(
                    modifier  = Modifier.fillMaxWidth().height(160.dp),
                    shape     = MaterialTheme.shapes.medium,
                    color     = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.VideoFile, contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Video", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // ── Metadata ──────────────────────────────────────────────────────
            Card {
                Column(modifier = Modifier.fillMaxWidth()) {
                    MetaRow("Type",     record.mediaType.replaceFirstChar { it.uppercase() })
                    HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                    MetaRow("Captured",
                        SimpleDateFormat("MMM d, yyyy HH:mm:ss", Locale.getDefault())
                            .format(Date(record.capturedAt)))
                    HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                    MetaRow("File",     File(record.filePath).name)
                    HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                    MetaRow("Exists",   if (record.fileExists) "Yes" else "No — file deleted")
                }
            }

            // ── Verify ────────────────────────────────────────────────────────
            Button(
                onClick = {
                    scope.launch {
                        isVerifying = true
                        runCatching {
                            ProofKit.verify(record.filePath)
                        }.fold(
                            onSuccess = { json ->
                                appState.updateVerification(record.id, json)
                            },
                            onFailure = {
                                verifyError = it.message ?: "Verification failed"
                                showError   = true
                            }
                        )
                        isVerifying = false
                    }
                },
                enabled  = !isVerifying && record.fileExists,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null)
                }
                Spacer(Modifier.width(8.dp))
                Text(if (isVerifying) "Verifying…" else "Verify Authenticity")
            }

            // ── Verification result ───────────────────────────────────────────
            val verJson = currentRecord.verificationJson
            if (!verJson.isNullOrEmpty()) {
                VerificationResultCard(json = verJson)
            }

            // ── Signature bundle ──────────────────────────────────────────────
            Text("Signature Bundle", style = MaterialTheme.typography.titleSmall)
            JsonCard(record.bundleJson)

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showError) {
        AlertDialog(
            onDismissRequest = { showError = false },
            title   = { Text("Verification Error") },
            text    = { Text(verifyError) },
            confirmButton = {
                TextButton(onClick = { showError = false }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium,
            maxLines = 1)
    }
}
