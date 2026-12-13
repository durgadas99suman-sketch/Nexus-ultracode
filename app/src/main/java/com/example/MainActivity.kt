package com.example

import android.Manifest
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.control.ScreenCaptureService
import com.example.ui.components.AutomationConsentDialog
import com.example.ui.components.NexusBottomNavigationBar
import com.example.ui.components.NexusCommandHeader
import com.example.ui.components.NexusDestination
import com.example.ui.components.NexusNavigationRail
import com.example.ui.components.SensitiveConfirmationDialog
import com.example.ui.screens.ControlCenterScreen
import com.example.ui.screens.HomeChatScreen
import com.example.ui.screens.ModelHubScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TaskManagerScreen
import com.example.ui.theme.NexusObsidian
import com.example.ui.theme.NexusUltraCodeTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as NexusApplication
        MainViewModel.Factory(app, app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(NexusObsidian.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(NexusObsidian.toArgb())
        )
        setContent {
            NexusUltraCodeTheme {
                NexusUltraCodeApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun NexusUltraCodeApp(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NexusDestination.HOME.route
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissionStatus()
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            ScreenCaptureService.start(context, result.resultCode, data)
        }
        viewModel.refreshPermissionStatus()
    }

    val openAccessibilitySettings = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        Unit
    }

    val openOverlaySettings = {
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
        Unit
    }

    val requestMediaProjection = {
        val mgr = context.getSystemService(MediaProjectionManager::class.java)
        mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
    }

    val requestNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val navigateTo: (NexusDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(NexusDestination.HOME.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    uiState.agentRuntime.pendingConfirmation?.let { request ->
        SensitiveConfirmationDialog(
            request = request,
            onApprove = { viewModel.resolveConfirmation(true) },
            onDeny = { viewModel.resolveConfirmation(false) }
        )
    }

    uiState.showConsentDialogForGoal?.let { goal ->
        AutomationConsentDialog(
            goal = goal,
            onAccept = { viewModel.acceptConsentAndStart() },
            onDecline = { viewModel.dismissConsentDialog() }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = NexusObsidian,
            topBar = {
                NexusCommandHeader(
                    phase = uiState.agentRuntime.phase,
                    emergencyStop = uiState.emergencyStop,
                    demoModeEnabled = uiState.settings.demoModeEnabled,
                    neonGlowIntensity = uiState.settings.neonGlowIntensity,
                    onEmergencyStop = { viewModel.triggerEmergencyStop("TopHeader") },
                    onResetEmergencyStop = { viewModel.resetEmergencyStop() }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NexusBottomNavigationBar(
                        currentRoute = currentRoute,
                        onNavigate = navigateTo
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NexusNavigationRail(
                        currentRoute = currentRoute,
                        onNavigate = navigateTo
                    )
                }

                NavHost(
                    navController = navController,
                    startDestination = NexusDestination.HOME.route,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 920.dp)
                        .align(Alignment.Top)
                ) {
                    composable(NexusDestination.HOME.route) {
                        HomeChatScreen(
                            uiState = uiState,
                            onSendChat = { viewModel.sendChatPrompt(it) },
                            onRunAutomation = { viewModel.requestStartAutomation(it) },
                            onStopGeneration = { viewModel.stopGeneration() },
                            onOpenModelHub = { navigateTo(NexusDestination.MODELS) }
                        )
                    }
                    composable(NexusDestination.CONTROL.route) {
                        ControlCenterScreen(
                            uiState = uiState,
                            onStartDemoAutomation = {
                                viewModel.requestStartAutomation("Create a 3D horror game using this game engine.")
                            },
                            onStopAutomation = { viewModel.stopGeneration() },
                            onTriggerEmergencyStop = { viewModel.triggerEmergencyStop("ControlCenter") },
                            onOpenAccessibilitySettings = openAccessibilitySettings,
                            onRequestScreenCapture = requestMediaProjection,
                            onStopScreenCapture = { ScreenCaptureService.stop(context) },
                            onRequestOverlayPermission = openOverlaySettings,
                            onRequestNotificationPermission = requestNotifications
                        )
                    }
                    composable(NexusDestination.MODELS.route) {
                        ModelHubScreen(
                            uiState = uiState,
                            onSelectProvider = { viewModel.selectProvider(it) },
                            onSaveProviderConfig = { provider, url, model, stream, key ->
                                viewModel.saveProviderConfig(provider, url, model, stream, key)
                            },
                            onDeleteApiKey = { viewModel.deleteProviderApiKey(it) },
                            onTestConnection = { provider, url, model, stream, key ->
                                viewModel.testProviderConnection(provider, url, model, stream, key)
                            }
                        )
                    }
                    composable(NexusDestination.TASKS.route) {
                        TaskManagerScreen(
                            uiState = uiState,
                            onPause = { viewModel.pauseAutomation() },
                            onResume = { viewModel.resumeAutomation() },
                            onAbort = { viewModel.stopGeneration() }
                        )
                    }
                    composable(NexusDestination.SETTINGS.route) {
                        SettingsScreen(
                            uiState = uiState,
                            onDemoModeChanged = { viewModel.setDemoMode(it) },
                            onMemoryChanged = { viewModel.setMemoryEnabled(it) },
                            onVisionScreenshotsChanged = { viewModel.setVisionScreenshotsEnabled(it) },
                            onConfirmSensitiveChanged = { viewModel.setConfirmSensitiveActions(it) },
                            onRedactSensitiveChanged = { viewModel.setRedactSensitiveData(it) },
                            onFloatingOverlayChanged = { viewModel.setFloatingStopOverlay(it) },
                            onNeonGlowChanged = { viewModel.setNeonGlowIntensity(it) },
                            onOpenAccessibilitySettings = openAccessibilitySettings,
                            onOpenOverlaySettings = openOverlaySettings,
                            onOpenModelHub = { navigateTo(NexusDestination.MODELS) },
                            onClearMemory = { viewModel.clearMemory() },
                            onWipeAllApiKeys = { viewModel.wipeAllApiKeys() }
                        )
                    }
                }
            }
        }
    }
}
