package net.scalesoft.proofkitsample.ui

import android.Manifest
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.view.OrientationEventListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import net.scalesoft.proofkitsample.AppState

private val REQUIRED_PERMISSIONS = arrayOf(
    Manifest.permission.CAMERA,
    Manifest.permission.RECORD_AUDIO
)

@Composable
fun CameraPreviewScreen(appState: AppState, onDismiss: () -> Unit) {
    val context        = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // ── Lock to portrait so the layout never rotates (icons counter-rotate instead) ──
    val activity = context as? Activity
    DisposableEffect(Unit) {
        val previous = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose {
            activity?.requestedOrientation = previous
        }
    }

    // ── Permissions ────────────────────────────────────────────────────────────
    var permissionsGranted by remember {
        mutableStateOf(REQUIRED_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        })
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms -> permissionsGranted = perms.values.all { it } }

    // ── Camera state ───────────────────────────────────────────────────────────
    var cameraReady      by remember { mutableStateOf(false) }
    var errorMessage     by remember { mutableStateOf("") }
    var isCapturing      by remember { mutableStateOf(false) }
    var isRecording      by remember { mutableStateOf(false) }
    var isPhotoMode      by remember { mutableStateOf(true) }
    var recordingSeconds by remember { mutableStateOf(0) }

    // ── Flash: 0 = off, 1 = on, 2 = auto ──────────────────────────────────────
    var flashMode by remember { mutableStateOf(0) }

    // ── Quality ────────────────────────────────────────────────────────────────
    val qualityOptions = listOf("max", "veryHigh", "high")
    var currentQuality by remember { mutableStateOf(appState.cameraConfig.quality) }

    // ── Zoom ───────────────────────────────────────────────────────────────────
    var currentZoom by remember { mutableStateOf(1f) }
    var zoomMin     by remember { mutableStateOf(1f) }
    var zoomMax     by remember { mutableStateOf(1f) }

    // Candidates; each is only shown if the device's zoom range contains it.
    val zoomPresets = remember(zoomMin, zoomMax) {
        listOf(0.5f, 1f, 2f, 3f).filter { preset ->
            preset >= zoomMin - 0.05f && preset <= zoomMax + 0.05f
        }.ifEmpty { listOf(1f) }
    }

    // ── Icon counter-rotation (icons stay upright while layout locks to portrait) ──
    // We accumulate a float so animateFloatAsState always takes the short arc.
    var iconRotationTarget by remember { mutableStateOf(0f) }
    DisposableEffect(context) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val snapped = when {
                    orientation < 45 || orientation >= 315 -> 0
                    orientation < 135  -> 90
                    orientation < 225  -> 180
                    else               -> 270
                }
                // Counter-rotate so icons remain visually upright
                val target  = (-snapped.toFloat() + 360f) % 360f
                val current = iconRotationTarget
                val diff    = ((target - current) % 360f + 360f) % 360f
                iconRotationTarget = current + if (diff > 180f) diff - 360f else diff
            }
        }
        if (listener.canDetectOrientation()) listener.enable()
        onDispose { listener.disable() }
    }
    val iconRot by animateFloatAsState(
        targetValue   = iconRotationTarget,
        animationSpec = tween(300, easing = LinearOutSlowInEasing),
        label         = "icon_rotation"
    )

    // ── Recording timer ────────────────────────────────────────────────────────
    LaunchedEffect(isRecording) {
        if (!isRecording) return@LaunchedEffect
        recordingSeconds = 0
        while (isRecording) { delay(1000); recordingSeconds++ }
    }

    // ── Zoom range — populated once camera is ready ────────────────────────────
    // Small delay lets CameraX post the initial ZoomState value to its LiveData.
    LaunchedEffect(cameraReady) {
        if (!cameraReady) return@LaunchedEffect
        delay(150)
        val (min, max) = appState.cameraHandler.getZoomRange()
        zoomMin = min
        zoomMax = max
    }

    // ── Camera initialisation ──────────────────────────────────────────────────
    // Keyed on lifecycleOwner too so a re-bind happens if it ever changes.
    LaunchedEffect(permissionsGranted, lifecycleOwner) {
        if (!permissionsGranted) return@LaunchedEffect
        appState.cameraHandler.initialize(
            config    = appState.cameraConfig,
            owner     = lifecycleOwner,
            onSuccess = { cameraReady = true },
            onError   = { errorMessage = it.message ?: "Camera failed to start" }
        )
    }
    DisposableEffect(Unit) {
        if (!permissionsGranted) permLauncher.launch(REQUIRED_PERMISSIONS)
        onDispose { appState.disposeCamera() }
    }

    // ── Root ───────────────────────────────────────────────────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {

        // Camera preview
        if (permissionsGranted && errorMessage.isEmpty()) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).also { pv ->
                        pv.scaleType = PreviewView.ScaleType.FILL_CENTER
                        appState.cameraHandler.setSurfaceProvider(pv.surfaceProvider)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Error overlay
        if (errorMessage.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(Icons.Default.ErrorOutline, null,
                    tint     = Color.Red,
                    modifier = Modifier.size(48.dp))
                Text(errorMessage, color = Color.White,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }

        // Permission denied overlay
        if (!permissionsGranted) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(Icons.Default.CameraAlt, null,
                    tint     = Color.White,
                    modifier = Modifier.size(64.dp))
                Text("Camera & Microphone Access Required",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium)
                Button(onClick = { permLauncher.launch(REQUIRED_PERMISSIONS) }) {
                    Text("Grant Permissions")
                }
            }
        }

        // ── Top-left column: Close → Flash → Quality ───────────────────────────
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 4.dp, top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Close / back — only shown when showCloseButton is enabled in config
            if (appState.cameraConfig.showCloseButton) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close",
                        tint     = Color.White,
                        modifier = Modifier
                            .size(24.dp)
                            .rotateIcon(iconRot)
                    )
                }
            }

            // Flash (cycles off → on → auto → off)
            IconButton(onClick = {
                flashMode = (flashMode + 1) % 3
                appState.cameraHandler.setFlash(
                    when (flashMode) { 1 -> "on"; 2 -> "auto"; else -> "off" }
                )
            }) {
                Icon(
                    imageVector = when (flashMode) {
                        1    -> Icons.Default.FlashOn
                        2    -> Icons.Default.FlashAuto
                        else -> Icons.Default.FlashOff
                    },
                    contentDescription = "Flash",
                    tint     = if (flashMode > 0) Color.Yellow else Color.White,
                    modifier = Modifier
                        .size(24.dp)
                        .rotateIcon(iconRot)
                )
            }

            // Quality label — tappable to cycle, only shown when allowQualityChange
            if (appState.cameraConfig.allowQualityChange) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.50f))
                        .clickable {
                            val next = qualityOptions[
                                (qualityOptions.indexOf(currentQuality) + 1) % qualityOptions.size
                            ]
                            currentQuality = next
                            appState.cameraHandler.changeQuality(next, lifecycleOwner, {}, {})
                        }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (currentQuality) {
                            "veryHigh" -> "1080p"
                            "high"     -> "720p"
                            else       -> "MAX"
                        },
                        color    = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.rotateIcon(iconRot)
                    )
                }
            }
        }

        // ── Top-right: Photo / Video toggle ───────────────────────────────────
        if (appState.cameraConfig.allowVideo && !isRecording) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(end = 8.dp, top = 14.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.50f)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModeChip(Icons.Default.PhotoCamera, isPhotoMode,  "Photo", iconRot) { isPhotoMode = true  }
                ModeChip(Icons.Default.Videocam,    !isPhotoMode, "Video", iconRot) { isPhotoMode = false }
            }
        }

        // ── Top-center: Recording indicator ───────────────────────────────────
        if (isRecording) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 14.dp),
                shape = RoundedCornerShape(4.dp),
                color = Color.Red.copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    Box(Modifier
                        .size(8.dp)
                        .background(Color.White, CircleShape))
                    Text(
                        formatDuration(recordingSeconds),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // ── Bottom controls ────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Zoom presets (hidden during recording)
            if (!isRecording) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    zoomPresets.forEach { preset ->
                        val selected = currentZoom in (preset - 0.05f)..(preset + 0.05f)
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) Color.White.copy(alpha = 0.9f)
                                    else Color.Black.copy(alpha = 0.50f)
                                )
                                .clickable {
                                    currentZoom = preset
                                    appState.cameraHandler.setZoomRatio(preset)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text     = formatZoom(preset),
                                color    = if (selected) Color.Black else Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier.rotateIcon(iconRot)
                            )
                        }
                    }
                }
            }

            // Shutter row: [spacer] [ShutterButton] [FlipButton]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 40.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                // Left spacer mirrors the flip button to keep shutter centred
                Spacer(Modifier.size(56.dp))

                // Shutter
                ShutterButton(
                    isPhotoMode = isPhotoMode,
                    isRecording = isRecording,
                    isCapturing = isCapturing,
                    cameraReady = cameraReady && permissionsGranted
                ) {
                    if (isPhotoMode) {
                        isCapturing = true
                        appState.cameraHandler.capturePhoto(
                            includeLocation = appState.cameraConfig.includeLocation,
                            deviceId        = appState.deviceId
                        ) { filePath, bundleJson, error ->
                            isCapturing = false
                            if (error != null) {
                                errorMessage = error.message ?: "Capture failed"
                            } else if (filePath != null && bundleJson != null) {
                                appState.addCapture(filePath, bundleJson, "photo")
                                onDismiss()
                            }
                        }
                    } else {
                        if (!isRecording) {
                            appState.cameraHandler.startRecording(
                                includeLocation = appState.cameraConfig.includeLocation,
                                deviceId        = appState.deviceId
                            )
                            isRecording = true
                        } else {
                            isRecording = false
                            appState.cameraHandler.stopRecording { filePath, bundleJson, error ->
                                if (error != null) {
                                    errorMessage = error.message ?: "Recording failed"
                                } else if (filePath != null && bundleJson != null) {
                                    appState.addCapture(filePath, bundleJson, "video")
                                    onDismiss()
                                }
                            }
                        }
                    }
                }

                // Flip camera (bottom-right)
                IconButton(
                    onClick  = {
                        currentZoom = 1f
                        appState.cameraHandler.switchCamera(
                            onSuccess = {
                                // Front camera may have a different zoom range
                                val (min, max) = appState.cameraHandler.getZoomRange()
                                zoomMin = min
                                zoomMax = max
                            },
                            onError = {}
                        )
                    },
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        Icons.Default.Cameraswitch,
                        contentDescription = "Flip camera",
                        tint     = Color.White,
                        modifier = Modifier
                            .size(30.dp)
                            .rotateIcon(iconRot)
                    )
                }
            }
        }
    }
}

// ── Helpers ────────────────────────────────────────────────────────────────────

private fun Modifier.rotateIcon(degrees: Float): Modifier =
    this.graphicsLayer { rotationZ = degrees }

@Composable
private fun ModeChip(
    icon:               ImageVector,
    selected:           Boolean,
    contentDescription: String,
    rotation:           Float,
    onClick:            () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .background(if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector        = icon,
            contentDescription = contentDescription,
            tint               = if (selected) Color.White else Color.White.copy(alpha = 0.50f),
            modifier           = Modifier
                .size(22.dp)
                .rotateIcon(rotation)
        )
    }
}

@Composable
private fun ShutterButton(
    isPhotoMode: Boolean,
    isRecording: Boolean,
    isCapturing: Boolean,
    cameraReady: Boolean,
    onClick:     () -> Unit
) {
    val innerColor = when {
        isRecording  -> Color.Red
        !isPhotoMode -> Color.Red.copy(alpha = 0.85f)
        else         -> Color.White
    }
    // Become a rounded square (stop symbol) while recording
    val innerShape = if (isRecording) RoundedCornerShape(10.dp) else CircleShape

    Box(
        modifier         = Modifier.size(80.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer ring
        Box(
            modifier = Modifier
                .size(80.dp)
                .border(3.dp, Color.White.copy(alpha = 0.85f), CircleShape)
        )
        // Inner fill
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(innerShape)
                .background(
                    if (cameraReady && !isCapturing) innerColor
                    else innerColor.copy(alpha = 0.4f)
                )
                .clickable(enabled = cameraReady && !isCapturing, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (isCapturing) {
                CircularProgressIndicator(
                    modifier    = Modifier.size(28.dp),
                    color       = if (isPhotoMode) Color.Black else Color.White,
                    strokeWidth = 3.dp
                )
            }
        }
    }
}

private fun formatZoom(zoom: Float): String {
    val i = zoom.toInt()
    return if (zoom == i.toFloat()) "${i}×" else "${zoom}×"
}

private fun formatDuration(seconds: Int): String =
    "%02d:%02d".format(seconds / 60, seconds % 60)
