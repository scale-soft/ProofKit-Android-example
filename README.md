# ProofKit Android SDK

ProofKit is a native Android SDK that lets any app capture photos and videos with a cryptographic proof of authenticity baked in at the moment of capture. Any third party can later verify that the file was not altered, was produced by a registered device, and carries a server-verified timestamp.

This repository contains the runnable demo app (`ProofKitAndroidexample`) that exercises every SDK surface. The SDK itself ships as an AAR via Maven.

---

## Table of Contents

- [Requirements](#requirements)
- [Installation](#installation)
- [AndroidManifest permissions](#androidmanifest-permissions)
- [Quick start](#quick-start)
- [SDK reference](#sdk-reference)
  - [Configuration](#configuration)
  - [Device registration](#device-registration)
  - [Camera capture](#camera-capture)
  - [Signing a file](#signing-a-file)
  - [Verifying a file](#verifying-a-file)
  - [Extracting metadata](#extracting-metadata)
  - [Device identity](#device-identity)
  - [Diagnostics](#diagnostics)
  - [Error types](#error-types)
- [Demo app walkthrough](#demo-app-walkthrough)

---

## Requirements

- Android API 24+ (Android 7.0 Nougat)
- Kotlin 1.9+
- Android Studio Hedgehog or later
- A ProofKit API key (format: `cpk_…`) — obtain one from [scalesoft.net](https://scalesoft.net)

---

## Installation

Add the dependency to your app's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("net.scalesoft.proofkit:proofkit:1.0.0")
}
```

Or in Groovy `build.gradle`:

```groovy
dependencies {
    implementation 'net.scalesoft.proofkit:proofkit:1.0.0'
}
```

Make sure your project's `settings.gradle.kts` includes Maven Central:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
```

---

## AndroidManifest permissions

Add the following permissions to your app's `AndroidManifest.xml`. ProofKit will fail silently or throw at runtime without the ones it needs.

| Permission | When required |
|------------|--------------|
| `android.permission.CAMERA` | Always — camera capture |
| `android.permission.RECORD_AUDIO` | When `allowVideo = true` (default) |
| `android.permission.ACCESS_FINE_LOCATION` | When `includeLocation = true` |
| `android.permission.ACCESS_COARSE_LOCATION` | When `includeLocation = true` |
| `android.permission.INTERNET` | Always — timestamp and registration calls |

```xml
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.RECORD_AUDIO" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.INTERNET" />
```

`CAMERA` and `RECORD_AUDIO` are runtime permissions — request them before calling `NativeCameraHandler.initialize()`.

---

## Quick start

```kotlin
import net.scalesoft.proofkit.ProofKit

// 1. Configure once at app startup (e.g. in Application.onCreate or your root Activity)
val error = ProofKit.configure(context, apiKey = "cpk_your_key_here")
if (error != null) Log.e("ProofKit", "Config error: $error")

// 2. Register the device on first launch (suspend — call from a coroutine)
ProofKit.registerDevice()

// 3. Build a camera handler and initialize it
val cameraHandler = NativeCameraHandler(context, NativeSigningHandler(context))
cameraHandler.initialize(
    config    = ProofKitCameraConfig(),
    owner     = lifecycleOwner,
    onSuccess = { /* camera ready — bind PreviewView */ },
    onError   = { e -> Log.e("ProofKit", e.message ?: "Camera failed") }
)
```

---

## SDK reference

### Configuration

```kotlin
fun configure(
    context: Context,
    apiKey: String,
    baseUrl: String = "https://proofkit.scalesoft.net/api/v1",
    certRenewalWindowDays: Int = 5
): String?
```

**Call once** before any other ProofKit API, typically in `Application.onCreate()` or at the top of your root Activity/Composable.

- `apiKey` — your `cpk_`-prefixed key. Returns an error string if the key is empty or has the wrong format; returns `null` on success.
- `baseUrl` — override only if you run a private ProofKit backend.
- `certRenewalWindowDays` — days before certificate expiry to trigger automatic background renewal. Set to `0` to disable.
- Triggers an async flush of any offline-queued telemetry in the background.

```kotlin
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val error = ProofKit.configure(this, apiKey = "cpk_...")
        if (error != null) Log.e("ProofKit", "Configuration failed: $error")
    }
}
```

**Parameters:**

| Parameter | Default | Description |
|-----------|---------|-------------|
| `baseUrl` | `"https://proofkit.scalesoft.net/api/v1"` | Override only if using a private ProofKit backend |
| `certRenewalWindowDays` | `5` | Days before certificate expiry to trigger automatic background renewal. Set to `0` to disable. |

---

### Device registration

Every device must be registered with the ProofKit backend once before capture. The resulting device certificate is stored by the SDK and embedded in every `SignatureBundle` automatically.

#### `registerDevice()`

```kotlin
suspend fun registerDevice(): String
```

Registers the device's Ed25519 public key with the backend. Returns a JSON string:

```json
{
  "deviceId": "550e8400-e29b-41d4-a716-446655440000",
  "keyFingerprint": "ab:cd:ef:...",
  "isNew": true,
  "certificate": { … }
}
```

Stores the `deviceId` **and** the device certificate internally. You do **not** need to call `issueCertificate()` after registration — the server returns the certificate as part of the registration response.

**First-launch flow:**

```kotlin
viewModelScope.launch {
    runCatching { ProofKit.registerDevice() }.fold(
        onSuccess = { json -> Log.d("ProofKit", "Registered: $json") },
        onFailure = { e  -> Log.e("ProofKit", "Registration failed: ${e.message}") }
    )
}
```

#### `issueCertificate()`

```kotlin
suspend fun issueCertificate(): String
```

Explicitly renews the server-signed device certificate. You normally **do not need to call this** — the SDK calls it automatically in the background when the certificate is within the renewal window configured in `configure(certRenewalWindowDays = …)`.

Call it manually only if you want to force an immediate renewal (e.g. after detecting `certificate_status: "expired"` in a `SignatureBundle`).

---

### Camera capture

ProofKit provides `NativeCameraHandler`, a CameraX-backed capture handler that runs the full capture → signing pipeline. Pair it with a `PreviewView` to display the live feed.

#### Building a `NativeCameraHandler`

```kotlin
val crypto   = NativeCryptoHandler(context)
val metadata = MediaMetadataHandler(context)
val signer   = NativeSigningHandler(context, crypto, metadata)
val cameraHandler = NativeCameraHandler(context, signer)
```

#### `initialize(config, owner, onSuccess, onError)`

```kotlin
fun initialize(
    config: ProofKitCameraConfig,
    owner: LifecycleOwner,
    onSuccess: () -> Unit,
    onError: (Exception) -> Unit
)
```

Binds CameraX to the given `LifecycleOwner`. Call `setSurfaceProvider()` first (or immediately after) to attach a `PreviewView`.

**Jetpack Compose usage:**

```kotlin
val lifecycleOwner = LocalLifecycleOwner.current

AndroidView(
    factory = { ctx ->
        PreviewView(ctx).also { pv ->
            pv.scaleType = PreviewView.ScaleType.FILL_CENTER
            cameraHandler.setSurfaceProvider(pv.surfaceProvider)
        }
    },
    modifier = Modifier.fillMaxSize()
)

LaunchedEffect(Unit) {
    cameraHandler.initialize(
        config    = ProofKitCameraConfig(includeLocation = true),
        owner     = lifecycleOwner,
        onSuccess = { /* camera ready */ },
        onError   = { e -> /* handle */ }
    )
}
```

#### `ProofKitCameraConfig`

All properties have sensible defaults.

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `quality` | `String` | `"max"` | Quality preset: `"max"` (device native), `"veryHigh"` (1080p), `"high"` (720p) |
| `includeLocation` | `Boolean` | `false` | Embed GPS coordinate in the `SignatureBundle`. Requires location permission. |
| `allowVideo` | `Boolean` | `true` | Enable video recording in addition to photo capture. Set to `false` for photo-only. |
| `allowQualityChange` | `Boolean` | `true` | Signal that the host UI should offer quality-change controls. |
| `showCloseButton` | `Boolean` | `false` | Signal that the host UI should display a close/dismiss button. |

```kotlin
// Named parameters (recommended)
val config = ProofKitCameraConfig(
    quality         = "veryHigh",
    includeLocation = true,
    allowVideo      = true,
    showCloseButton = true
)

// copy() for incremental changes
val updated = config.copy(quality = "high")
```

#### `capturePhoto(includeLocation, deviceId, callback)`

```kotlin
fun capturePhoto(
    includeLocation: Boolean,
    deviceId: String,
    callback: CaptureCallback
)
```

`CaptureCallback` is a single-abstract-method (SAM) interface:

```kotlin
fun interface CaptureCallback {
    fun onResult(filePath: String?, bundleJson: String?, error: Exception?)
}
```

```kotlin
cameraHandler.capturePhoto(
    includeLocation = config.includeLocation,
    deviceId        = ProofKit.deviceId ?: ""
) { filePath, bundleJson, error ->
    if (error != null) {
        Log.e("ProofKit", "Capture failed: ${error.message}")
    } else if (filePath != null && bundleJson != null) {
        // Save or display the signed file
    }
}
```

#### `startRecording(includeLocation, deviceId)` / `stopRecording(callback)`

```kotlin
fun startRecording(includeLocation: Boolean, deviceId: String)
fun stopRecording(callback: CaptureCallback)
```

```kotlin
// Start
cameraHandler.startRecording(
    includeLocation = config.includeLocation,
    deviceId        = ProofKit.deviceId ?: ""
)

// Stop (e.g. when the user taps the shutter button again)
cameraHandler.stopRecording { filePath, bundleJson, error ->
    if (error != null) {
        Log.e("ProofKit", "Recording failed: ${error.message}")
    } else if (filePath != null && bundleJson != null) {
        // Save or display the signed video
    }
}
```

#### Other camera controls

| Method | Description |
|--------|-------------|
| `setSurfaceProvider(provider)` | Attach a `PreviewView.surfaceProvider` for live preview |
| `setFlash(mode)` | Set flash: `"on"`, `"off"`, or `"auto"` |
| `switchCamera(onSuccess, onError)` | Toggle between front and rear cameras |
| `changeQuality(quality, owner, onSuccess, onError)` | Change quality mid-session (rebinds CameraX) |
| `setZoomRatio(ratio)` | Set zoom as an absolute ratio (e.g. `1f`, `2f`) |
| `getZoomRange()` | Returns `Pair<Float, Float>` (min, max) for the active camera |
| `disposeCamera()` | Release all camera resources; call in `onDestroy` or on screen dismissal |

---

### Signing a file

```kotlin
suspend fun sign(filePath: String): String
```

Signs an existing file and returns the `SignatureBundle` JSON. Only PDF files are accepted; use the camera callback for photos and videos.

```kotlin
val bundleJson = ProofKit.sign("/path/to/document.pdf")
```

The file is **not modified**. The bundle contains the SHA-256 hash of the original bytes; embed it alongside the document yourself if needed.

Throws `ProofKitException.UnsupportedFileType` for non-PDF input, and `ProofKitException.NotConfigured` if `configure()` was never called.

---

### Verifying a file

```kotlin
suspend fun verify(filePath: String): String
```

Runs the full verification pipeline on a signed media file and returns a JSON result string.

```kotlin
val resultJson = ProofKit.verify(filePath)
```

**Pipeline steps:**
1. Extract embedded `SignatureBundle` from the file
2. Verify the Ed25519 signature
3. Re-hash the raw file content and compare with the stored hash
4. Look up the public key against the backend to confirm the device is registered
5. Verify the server-issued device certificate offline

**Result shape:**

```json
{
  "status":               "fullyVerified",
  "message":              "File is fully verified.",
  "reasons":              ["Signature valid", "Hash matches", "..."],
  "isSignatureValid":     true,
  "isHashMatch":          true,
  "isKeyRegistered":      true,
  "isDeviceAttested":     true,
  "isTimestampVerified":  true,
  "isLocationVerified":   false,
  "publicKeyFingerprint": "ab:cd:ef:01:23:45:67:89",
  "bundleJson":           "{...}"
}
```

**Status values:**

| Status | Meaning |
|--------|---------|
| `fullyVerified` | Signature valid + hash matches + device registered + platform attested |
| `partiallyVerified` | Signature valid and hash matches, but attestation unavailable |
| `unrecognizedSigner` | Signature valid but the key is not registered in the backend |
| `tampered` | Hash mismatch — file bytes changed after signing |
| `noSignature` | No ProofKit metadata found in the file |

---

### Extracting metadata

```kotlin
fun extractMetadata(filePath: String): String?
```

Extracts the raw `SignatureBundle` JSON embedded in a file **without** making any network requests. Returns `null` if the file has no ProofKit metadata.

```kotlin
val bundleJson = ProofKit.extractMetadata(filePath)
if (bundleJson != null) {
    Log.d("ProofKit", "Embedded bundle: $bundleJson")
}
```

Useful for displaying provenance information instantly, before the full async `verify()` call completes.

---

### Device identity

#### `getPublicKey()`

```kotlin
fun getPublicKey(): ByteArray
```

Returns the raw 32-byte Ed25519 public key for this device, generating it if it does not exist. The private key never leaves the device Keystore.

```kotlin
val keyBytes = ProofKit.getPublicKey()
val hex = keyBytes.joinToString(":") { "%02x".format(it) }
Log.d("ProofKit", "Public key: $hex")
```

#### `deviceId`

```kotlin
val deviceId: String?
```

The device ID assigned by the backend after `registerDevice()`. `null` if the device has not been registered yet.

---

### Diagnostics

#### `pendingTelemetryCount()`

```kotlin
fun pendingTelemetryCount(): Int
```

Returns the number of captures that were recorded while the device was offline and have not yet been flushed to the server. These are automatically flushed on the next `configure()` call.

```kotlin
val pending = ProofKit.pendingTelemetryCount()
if (pending > 0) {
    Log.d("ProofKit", "$pending offline capture(s) pending sync")
}
```

#### `sdkVersion`

```kotlin
const val sdkVersion: String   // e.g. "1.0.0"
```

---

### Error types

#### `ProofKitException`

A sealed class thrown by all ProofKit API methods.

| Subclass | Description |
|----------|-------------|
| `NotConfigured` | `configure()` was not called before a signing or verification call |
| `NoPublicKey` | No device public key is available |
| `SigningFailed(cause)` | The signing pipeline failed with an underlying cause |
| `VerificationFailed(reason)` | The verification pipeline failed with a descriptive reason |
| `NetworkError(code, body)` | HTTP error response from the backend |
| `InvalidApiKey(detail)` | The API key was rejected by the backend |
| `MetadataError(detail)` | Failed to read or write metadata in the media file |
| `UnsupportedFileType(extension)` | `sign()` received a file that is not a PDF |
| `AttestationUnavailable` | Google Play Integrity is not available on this device (non-fatal for signing) |

```kotlin
runCatching { ProofKit.verify(filePath) }.fold(
    onSuccess = { json -> /* handle result */ },
    onFailure = { e ->
        when (e) {
            is ProofKitException.NotConfigured   -> { /* prompt user to configure */ }
            is ProofKitException.NetworkError    -> { /* show offline message */ }
            is ProofKitException.VerificationFailed -> { /* show failure reason */ }
            else -> { /* generic error */ }
        }
    }
)
```

---

## Demo app walkthrough

The `ProofKitAndroidexample` app has four tabs:

### Setup tab
- Enter your `cpk_…` API key and (optionally) a custom base URL
- Tap **Configure SDK** — this calls `ProofKit.configure()`
- View the device's public key fingerprint and device ID once configured; tap **Refresh** to update
- Register the device with **Register Device** and **Issue Certificate** — required before the first capture
- The registration and certificate responses are shown inline as expandable formatted JSON cards

### Camera tab
- Configure all `ProofKitCameraConfig` options via live controls (quality segmented buttons, GPS, video, quality change, close button)
- Tap **Open Camera** to launch the signed camera full-screen
- The camera overlay features a shutter button (photo or video), flash toggle (off/on/auto), front/rear camera flip, zoom presets, a recording timer, and a quality badge
- After capture, a thumbnail and the signature bundle JSON are displayed beneath the controls

### Captures tab
- Lists every signed photo and video produced in this session with a badge count on the tab icon
- Each row shows a thumbnail, media type, capture time, filename, and a verification status icon if already verified
- Tap any row to open the detail view: full media preview, file metadata, **Verify Authenticity** button, and the raw `SignatureBundle` JSON
- Tap the delete icon on a row (confirmed via dialog) to remove the record and the file from disk

### Verify tab
- Pick any image from the device gallery with **Pick Photo from Library**, or import any file with **Import from Files**
- Tap **Verify Authenticity** to run `ProofKit.verify()` — shows a structured result card with per-step pass/fail indicators and the raw JSON below
- Tap **Extract Metadata Only** to run `ProofKit.extractMetadata()` without a network call — shows the raw embedded bundle in a dialog
