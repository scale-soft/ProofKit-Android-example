package net.scalesoft.proofkitsample.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import net.scalesoft.proofkit.ProofKit
import net.scalesoft.proofkitsample.AppState
import net.scalesoft.proofkitsample.ui.components.JsonCard

@Composable
fun SetupScreen(appState: AppState) {
    val scope = rememberCoroutineScope()
    var showApiKey by remember { mutableStateOf(false) }
    var alertTitle by remember { mutableStateOf("") }
    var alertMessage by remember { mutableStateOf("") }
    var showAlert by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── Brand header ─────────────────────────────────────────────────────
        Card {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(52.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("ProofKit SDK", style = MaterialTheme.typography.titleLarge)
                Text(
                    "v${ProofKit.sdkVersion}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ── API Configuration ─────────────────────────────────────────────────
        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("API Configuration", style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary)

                OutlinedTextField(
                    value = appState.apiKey,
                    onValueChange = { appState.apiKey = it },
                    label = { Text("API Key") },
                    placeholder = { Text("cpk_…") },
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None
                                           else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showApiKey) "Hide" else "Show"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = appState.baseUrl,
                        onValueChange = { appState.baseUrl = it },
                        label = { Text("Base URL") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        textStyle = MaterialTheme.typography.bodySmall
                    )
                    TextButton(onClick = {
                        appState.baseUrl = "https://proofkit.scalesoft.net/api/v1"
                    }) { Text("Reset") }
                }

                Button(
                    onClick = {
                        val err = appState.configure()
                        if (err != null) {
                            alertTitle   = "Configuration Failed"
                            alertMessage = err
                            showAlert    = true
                        }
                    },
                    enabled   = appState.apiKey.isNotEmpty(),
                    modifier  = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        if (appState.isConfigured) Icons.Default.CheckCircle
                        else Icons.Default.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (appState.isConfigured) "Reconfigure SDK" else "Configure SDK")
                }

                if (appState.isConfigured) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp))
                        Text("SDK configured",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // ── Device Identity ───────────────────────────────────────────────────
        if (appState.isConfigured) {
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Device Identity", style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary)

                    if (appState.publicKeyHex.isNotEmpty()) {
                        IdentityRow(
                            label    = "Public Key",
                            value    = appState.publicKeyHex.take(23) + "…"
                        )
                    }
                    if (appState.deviceId.isNotEmpty()) {
                        IdentityRow(
                            label    = "Device ID",
                            value    = appState.deviceId.take(18) + "…"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pending Telemetry", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${appState.pendingTelemetry} captures",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (appState.pendingTelemetry > 0)
                                MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    TextButton(
                        onClick = { appState.refreshIdentity() },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Refresh", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // ── Device Registration ───────────────────────────────────────────
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Device Registration", style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary)

                    ActionButton(
                        title   = if (appState.deviceId.isEmpty()) "Register Device" else "Re-register",
                        icon    = Icons.Default.PhoneAndroid,
                        isBusy  = isBusy
                    ) {
                        scope.launch {
                            isBusy = true
                            runCatching { appState.registerDevice() }.fold(
                                onSuccess = {
                                    alertTitle   = "Registration Successful"
                                    alertMessage = "Device registered. See response below."
                                },
                                onFailure = {
                                    alertTitle   = "Registration Failed"
                                    alertMessage = it.message ?: "Unknown error"
                                }
                            )
                            isBusy = false
                            showAlert = true
                        }
                    }

                    if (appState.registrationJson.isNotEmpty()) {
                        var expanded by remember { mutableStateOf(false) }
                        TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
                            Text(if (expanded) "Hide Registration Response" else "Show Registration Response",
                                style = MaterialTheme.typography.labelMedium)
                        }
                        if (expanded) JsonCard(appState.registrationJson)
                    }

                    ActionButton(
                        title  = "Issue Certificate",
                        icon   = Icons.Default.Badge,
                        isBusy = isBusy
                    ) {
                        scope.launch {
                            isBusy = true
                            runCatching { appState.issueCertificate() }.fold(
                                onSuccess = {
                                    alertTitle   = "Certificate Issued"
                                    alertMessage = "Certificate stored. See response below."
                                },
                                onFailure = {
                                    alertTitle   = "Certificate Failed"
                                    alertMessage = it.message ?: "Unknown error"
                                }
                            )
                            isBusy = false
                            showAlert = true
                        }
                    }

                    if (appState.certificateJson.isNotEmpty()) {
                        var expanded by remember { mutableStateOf(false) }
                        TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
                            Text(if (expanded) "Hide Certificate Response" else "Show Certificate Response",
                                style = MaterialTheme.typography.labelMedium)
                        }
                        if (expanded) JsonCard(appState.certificateJson)
                    }

                    Text(
                        "Register once per device. Issue a certificate after successful registration.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showAlert) {
        AlertDialog(
            onDismissRequest = { showAlert = false },
            title   = { Text(alertTitle) },
            text    = { Text(alertMessage) },
            confirmButton = {
                TextButton(onClick = { showAlert = false }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun IdentityRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ActionButton(
    title:  String,
    icon:   androidx.compose.ui.graphics.vector.ImageVector,
    isBusy: Boolean,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick  = onClick,
        enabled  = !isBusy,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isBusy) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        } else {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(title)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Default.ChevronRight, contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
