package net.scalesoft.proofkitsample.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import net.scalesoft.proofkit.ProofKit
import net.scalesoft.proofkitsample.AppState
import net.scalesoft.proofkitsample.ui.components.JsonCard
import net.scalesoft.proofkitsample.ui.components.VerificationResultCard
import java.io.File

@Composable
fun VerifyScreen(appState: AppState) {
    val context  = LocalContext.current
    val scope    = rememberCoroutineScope()

    var importedFilePath  by remember { mutableStateOf<String?>(null) }
    var verificationJson  by remember { mutableStateOf("") }
    var metadataJson      by remember { mutableStateOf("") }
    var showMetadata      by remember { mutableStateOf(false) }
    var isVerifying       by remember { mutableStateOf(false) }
    var errorMessage      by remember { mutableStateOf("") }
    var showError         by remember { mutableStateOf(false) }

    // Launcher for image/video picker
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ext   = context.contentResolver.getType(uri)
            ?.substringAfterLast('/') ?: "jpg"
        val dest  = File(context.filesDir, "import_verify.$ext")
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            importedFilePath = dest.absolutePath
            verificationJson = ""
            metadataJson     = ""
        }.onFailure {
            errorMessage = "Failed to import file: ${it.message}"
            showError    = true
        }
    }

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
                    Text("Configure the SDK in the Setup tab first.",
                        color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }

        // ── Source picker ─────────────────────────────────────────────────────
        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Source File", style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary)

                OutlinedButton(
                    onClick  = { fileLauncher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Photo, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Pick Photo from Library")
                }

                OutlinedButton(
                    onClick  = { fileLauncher.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Import from Files")
                }

                if (importedFilePath != null) {
                    Text(
                        File(importedFilePath!!).name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // ── Preview ───────────────────────────────────────────────────────────
        importedFilePath?.let { path ->
            val lower = path.lowercase()
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".png") || lower.endsWith(".heic")) {
                Card {
                    AsyncImage(
                        model              = File(path),
                        contentDescription = "Imported file",
                        contentScale       = ContentScale.Fit,
                        modifier           = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                    )
                }
            }
        }

        // ── Actions ───────────────────────────────────────────────────────────
        if (importedFilePath != null) {
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                isVerifying = true
                                runCatching {
                                    ProofKit.verify(importedFilePath!!)
                                }.fold(
                                    onSuccess = { verificationJson = it },
                                    onFailure = {
                                        errorMessage = it.message ?: "Verification failed"
                                        showError    = true
                                    }
                                )
                                isVerifying = false
                            }
                        },
                        enabled  = !isVerifying && appState.isConfigured,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isVerifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp), strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(if (isVerifying) "Verifying…" else "Verify Authenticity")
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching {
                                metadataJson  = ProofKit.extractMetadata(importedFilePath!!) ?: "{}"
                                showMetadata  = true
                            }.onFailure {
                                errorMessage  = it.message ?: "Extraction failed"
                                showError     = true
                            }
                        },
                        enabled  = appState.isConfigured,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ManageSearch, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Extract Metadata Only")
                    }
                }
            }
        }

        // ── Verification result ───────────────────────────────────────────────
        if (verificationJson.isNotEmpty()) {
            Text("Verification Result", style = MaterialTheme.typography.titleSmall)
            VerificationResultCard(json = verificationJson)

            Text("Raw JSON", style = MaterialTheme.typography.titleSmall)
            JsonCard(verificationJson)
        }

        // ── Metadata sheet ────────────────────────────────────────────────────
        if (showMetadata) {
            AlertDialog(
                onDismissRequest = { showMetadata = false },
                title = { Text("Embedded Metadata") },
                text  = {
                    Column(modifier = Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                        JsonCard(metadataJson.ifEmpty { "{}" })
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showMetadata = false }) { Text("Done") }
                }
            )
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showError) {
        AlertDialog(
            onDismissRequest = { showError = false },
            title   = { Text("Error") },
            text    = { Text(errorMessage) },
            confirmButton = {
                TextButton(onClick = { showError = false }) { Text("OK") }
            }
        )
    }
}
