package net.scalesoft.proofkitsample

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import net.scalesoft.proofkit.MediaMetadataHandler
import net.scalesoft.proofkit.NativeCameraHandler
import net.scalesoft.proofkit.NativeCryptoHandler
import net.scalesoft.proofkit.NativeSigningHandler
import net.scalesoft.proofkit.ProofKit
import net.scalesoft.proofkit.ProofKitCameraConfig
import net.scalesoft.proofkitsample.data.CaptureRecord
import org.json.JSONArray

class AppState(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("proofkit_demo", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_API_KEY  = "demo_api_key"
        private const val KEY_BASE_URL = "demo_base_url"
        private const val KEY_CAPTURES = "demo_captures"
        private const val DEFAULT_URL  = "https://proofkit.scalesoft.net/api/v1"
    }

    // ── Persisted config ───────────────────────────────────────────────────────
    var apiKey  by mutableStateOf(prefs.getString(KEY_API_KEY,  "")          ?: "")
    var baseUrl by mutableStateOf(prefs.getString(KEY_BASE_URL, DEFAULT_URL) ?: DEFAULT_URL)

    // ── Camera config ──────────────────────────────────────────────────────────
    var cameraConfig by mutableStateOf(ProofKitCameraConfig())

    // ── SDK status ─────────────────────────────────────────────────────────────
    var isConfigured    by mutableStateOf(false);       private set
    var publicKeyHex    by mutableStateOf("");           private set
    var deviceId        by mutableStateOf("");           private set
    var pendingTelemetry by mutableStateOf(0);          private set

    // ── Registration results ───────────────────────────────────────────────────
    var registrationJson by mutableStateOf(""); private set
    var certificateJson  by mutableStateOf(""); private set

    // ── Captures ───────────────────────────────────────────────────────────────
    var captures by mutableStateOf<List<CaptureRecord>>(emptyList()); private set

    // ── Camera overlay visibility (survives rotation because it lives in ViewModel) ─
    var showCamera by mutableStateOf(false)

    // ── Busy flag ──────────────────────────────────────────────────────────────
    var isBusy by mutableStateOf(false); private set

    // ── Camera handler (lazy, recreated per camera session) ───────────────────
    private var _cameraHandler: NativeCameraHandler? = null
    val cameraHandler: NativeCameraHandler
        get() = _cameraHandler ?: createCameraHandler().also { _cameraHandler = it }

    init {
        loadCaptures()
        if (apiKey.isNotEmpty()) {
            val err = ProofKit.configure(getApplication(), apiKey, baseUrl)
            if (err == null) {
                isConfigured = true
                refreshIdentity()
            }
        }
    }

    // ── Configure ──────────────────────────────────────────────────────────────

    fun configure(): String? {
        val err = ProofKit.configure(getApplication(), apiKey, baseUrl)
        if (err != null) return err
        isConfigured = true
        prefs.edit()
            .putString(KEY_API_KEY,  apiKey)
            .putString(KEY_BASE_URL, baseUrl)
            .apply()
        refreshIdentity()
        return null
    }

    fun refreshIdentity() {
        runCatching {
            val bytes = ProofKit.getPublicKey()
            publicKeyHex = bytes.joinToString(":") { "%02x".format(it) }
        }
        deviceId         = ProofKit.deviceId ?: ""
        pendingTelemetry = ProofKit.pendingTelemetryCount()
    }

    // ── Registration ───────────────────────────────────────────────────────────

    suspend fun registerDevice(): String {
        isBusy = true
        return try {
            val json = ProofKit.registerDevice()
            registrationJson = json
            deviceId = ProofKit.deviceId ?: ""
            json
        } finally {
            isBusy = false
        }
    }

    suspend fun issueCertificate(): String {
        isBusy = true
        return try {
            val json = ProofKit.issueCertificate()
            certificateJson = json
            json
        } finally {
            isBusy = false
        }
    }

    // ── Captures ───────────────────────────────────────────────────────────────

    fun addCapture(filePath: String, bundleJson: String, mediaType: String) {
        captures = listOf(CaptureRecord.create(filePath, bundleJson, mediaType)) + captures
        saveCaptures()
    }

    fun updateVerification(id: String, json: String) {
        captures = captures.map { if (it.id == id) it.copy(verificationJson = json) else it }
        saveCaptures()
    }

    fun deleteCapture(id: String) {
        captures.find { it.id == id }?.let { java.io.File(it.filePath).delete() }
        captures = captures.filter { it.id != id }
        saveCaptures()
    }

    // ── Camera ─────────────────────────────────────────────────────────────────

    fun openCamera()  { showCamera = true }
    fun closeCamera() { disposeCamera(); showCamera = false }

    fun disposeCamera() {
        _cameraHandler?.disposeCamera()
        _cameraHandler = null
    }

    private fun createCameraHandler(): NativeCameraHandler {
        val ctx      = getApplication<Application>()
        val crypto   = NativeCryptoHandler(ctx)
        val metadata = MediaMetadataHandler(ctx)
        val signer   = NativeSigningHandler(ctx, crypto, metadata)
        return NativeCameraHandler(ctx, signer)
    }

    // ── Persistence ────────────────────────────────────────────────────────────

    private fun saveCaptures() {
        val arr = JSONArray()
        captures.forEach { arr.put(CaptureRecord.toJson(it)) }
        prefs.edit().putString(KEY_CAPTURES, arr.toString()).apply()
    }

    private fun loadCaptures() {
        val json = prefs.getString(KEY_CAPTURES, null) ?: return
        val arr  = runCatching { JSONArray(json) }.getOrNull() ?: return
        val list = (0 until arr.length()).mapNotNull {
            runCatching { CaptureRecord.fromJson(arr.getJSONObject(it)) }.getOrNull()
        }
        captures = list
    }
}
