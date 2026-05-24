package net.scalesoft.proofkitsample.data

import org.json.JSONObject
import java.io.File
import java.util.UUID

data class CaptureRecord(
    val id: String,
    val filePath: String,
    val bundleJson: String,
    val capturedAt: Long,
    val mediaType: String,
    val verificationJson: String? = null
) {
    val fileExists: Boolean get() = File(filePath).exists()

    val parsedBundle: JSONObject? get() = runCatching { JSONObject(bundleJson) }.getOrNull()

    companion object {
        fun create(filePath: String, bundleJson: String, mediaType: String) = CaptureRecord(
            id          = UUID.randomUUID().toString(),
            filePath    = filePath,
            bundleJson  = bundleJson,
            capturedAt  = System.currentTimeMillis(),
            mediaType   = mediaType
        )

        fun fromJson(obj: JSONObject) = CaptureRecord(
            id               = obj.getString("id"),
            filePath         = obj.getString("filePath"),
            bundleJson       = obj.getString("bundleJson"),
            capturedAt       = obj.getLong("capturedAt"),
            mediaType        = obj.getString("mediaType"),
            verificationJson = obj.optString("verificationJson").takeIf { it.isNotEmpty() }
        )

        fun toJson(r: CaptureRecord) = JSONObject().apply {
            put("id",          r.id)
            put("filePath",    r.filePath)
            put("bundleJson",  r.bundleJson)
            put("capturedAt",  r.capturedAt)
            put("mediaType",   r.mediaType)
            r.verificationJson?.let { put("verificationJson", it) }
        }
    }
}
