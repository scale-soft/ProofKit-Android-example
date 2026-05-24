package net.scalesoft.proofkitsample.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpCenter
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable
fun VerificationResultCard(json: String, modifier: Modifier = Modifier) {
    val parsed = runCatching { JSONObject(json) }.getOrNull()

    val status              = parsed?.optString("status")             ?: "unknown"
    val message             = parsed?.optString("message")            ?: ""
    val isSignatureValid    = parsed?.optBoolean("isSignatureValid")   ?: false
    val isHashMatch         = parsed?.optBoolean("isHashMatch")        ?: false
    val isKeyRegistered     = parsed?.optBoolean("isKeyRegistered")    ?: false
    val isDeviceAttested    = parsed?.optBoolean("isDeviceAttested")   ?: false
    val isTimestampVerified = parsed?.optBoolean("isTimestampVerified") ?: false
    val isLocationVerified  = parsed?.optBoolean("isLocationVerified") ?: false
    val fingerprint         = parsed?.optString("publicKeyFingerprint") ?: ""
    val reasons = parsed?.optJSONArray("reasons")?.let { arr ->
        (0 until arr.length()).map { arr.getString(it) }
    } ?: emptyList()

    val (statusColor, statusIcon, statusLabel) = when (status) {
        "fullyVerified"     -> Triple(Color(0xFF2E7D32), Icons.Default.VerifiedUser,    "Fully Verified")
        "partiallyVerified" -> Triple(Color(0xFFE65100), Icons.Default.Warning,         "Partially Verified")
        "tampered"          -> Triple(Color(0xFFC62828), Icons.Default.GppBad,          "Tampered")
        "unrecognizedSigner"-> Triple(Color(0xFFC62828), Icons.AutoMirrored.Filled.HelpCenter, "Unknown Signer")
        "noSignature"       -> Triple(Color(0xFF546E7A), Icons.Default.Lock,            "No Signature")
        else                -> Triple(Color(0xFF546E7A), Icons.Default.Shield,          status)
    }

    Surface(
        modifier      = modifier.fillMaxWidth(),
        shape         = MaterialTheme.shapes.large,
        color         = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Status banner
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = statusColor.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(statusIcon, contentDescription = null, tint = statusColor,
                        modifier = Modifier.size(28.dp))
                    Column {
                        Text(statusLabel, style = MaterialTheme.typography.titleSmall,
                            color = statusColor)
                        if (message.isNotEmpty()) {
                            Text(message, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Check list
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CheckRow("Signature Valid",     isSignatureValid)
                CheckRow("Content Hash Match",  isHashMatch)
                CheckRow("Key Registered",      isKeyRegistered)
                CheckRow("Device Attested",     isDeviceAttested)
                CheckRow("Timestamp Verified",  isTimestampVerified)
                CheckRow("Location Verified",   isLocationVerified)
            }

            // Fingerprint
            if (fingerprint.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Key, contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        fingerprint,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Reasons
            if (reasons.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Details", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    reasons.forEach { reason ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall)
                            Text(reason, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckRow(label: String, value: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (value) Icons.Default.CheckCircle else Icons.Default.Cancel,
            contentDescription = null,
            tint = if (value) Color(0xFF2E7D32) else Color(0xFFC62828),
            modifier = Modifier.size(18.dp)
        )
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
