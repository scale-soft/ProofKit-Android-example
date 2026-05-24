package net.scalesoft.proofkitsample

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import net.scalesoft.proofkitsample.data.CaptureRecord
import net.scalesoft.proofkitsample.ui.*
import net.scalesoft.proofkitsample.ui.theme.ProofKitAndroidexampleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appState: AppState = viewModel()
            ProofKitAndroidexampleTheme {
                MainScreen(appState)
            }
        }
    }
}

private enum class Tab { Setup, Camera, Captures, Verify }

@Composable
fun MainScreen(appState: AppState) {
    var selectedTab   by remember { mutableStateOf(Tab.Setup) }
    var captureDetail by remember { mutableStateOf<CaptureRecord?>(null) }

    // Clear capture detail when leaving Captures tab
    LaunchedEffect(selectedTab) {
        if (selectedTab != Tab.Captures) captureDetail = null
    }

    // Back-press: close camera overlay, or pop capture detail
    BackHandler(enabled = appState.showCamera || captureDetail != null) {
        when {
            appState.showCamera   -> appState.closeCamera()
            captureDetail != null -> captureDetail = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        // ── Main scaffold ─────────────────────────────────────────────────────
        Scaffold(
            bottomBar = {
                NavigationBar {
                    TabItem(
                        tab        = Tab.Setup,
                        label      = "Setup",
                        icon       = Icons.Outlined.Settings,
                        selectedIcon = Icons.Filled.Settings,
                        selected   = selectedTab == Tab.Setup,
                        onClick    = { selectedTab = Tab.Setup }
                    )
                    TabItem(
                        tab        = Tab.Camera,
                        label      = "Camera",
                        icon       = Icons.Outlined.CameraAlt,
                        selectedIcon = Icons.Filled.CameraAlt,
                        selected   = selectedTab == Tab.Camera,
                        onClick    = { selectedTab = Tab.Camera }
                    )
                    NavigationBarItem(
                        selected = selectedTab == Tab.Captures,
                        onClick  = { selectedTab = Tab.Captures },
                        icon     = {
                            BadgedBox(
                                badge = {
                                    if (appState.captures.isNotEmpty()) {
                                        Badge { Text("${appState.captures.size}") }
                                    }
                                }
                            ) {
                                Icon(
                                    if (selectedTab == Tab.Captures) Icons.Filled.PhotoLibrary
                                    else Icons.Outlined.PhotoLibrary,
                                    contentDescription = null
                                )
                            }
                        },
                        label    = { Text("Captures") }
                    )
                    TabItem(
                        tab        = Tab.Verify,
                        label      = "Verify",
                        icon       = Icons.Outlined.VerifiedUser,
                        selectedIcon = Icons.Filled.VerifiedUser,
                        selected   = selectedTab == Tab.Verify,
                        onClick    = { selectedTab = Tab.Verify }
                    )
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding)) {
                when (selectedTab) {
                    Tab.Setup   -> SetupScreen(appState)
                    Tab.Camera  -> CameraScreen(appState, onOpenCamera = { appState.openCamera() })
                    Tab.Captures -> {
                        val detail = captureDetail
                        if (detail != null) {
                            CaptureDetailScreen(
                                appState = appState,
                                record   = detail,
                                onBack   = { captureDetail = null }
                            )
                        } else {
                            CapturesScreen(
                                appState       = appState,
                                onCaptureClick = { captureDetail = it }
                            )
                        }
                    }
                    Tab.Verify  -> VerifyScreen(appState)
                }
            }
        }

        // ── Full-screen camera overlay ────────────────────────────────────────
        AnimatedVisibility(
            visible = appState.showCamera,
            enter   = slideInVertically(initialOffsetY = { it }),
            exit    = slideOutVertically(targetOffsetY = { it })
        ) {
            CameraPreviewScreen(
                appState  = appState,
                onDismiss = { appState.closeCamera() }
            )
        }
    }
}

@Composable
private fun RowScope.TabItem(
    tab:         Tab,
    label:       String,
    icon:        androidx.compose.ui.graphics.vector.ImageVector,
    selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    selected:    Boolean,
    onClick:     () -> Unit
) {
    NavigationBarItem(
        selected = selected,
        onClick  = onClick,
        icon     = { Icon(if (selected) selectedIcon else icon, contentDescription = null) },
        label    = { Text(label) }
    )
}
