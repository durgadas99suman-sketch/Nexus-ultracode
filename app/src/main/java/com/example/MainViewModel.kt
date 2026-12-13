package com.example

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.agent.AgentRuntimeState
import com.example.ai.AiProviderType
import com.example.ai.ConnectionTestResult
import com.example.ai.ProviderConfig
import com.example.control.AutomationForegroundService
import com.example.control.DeviceControlStatus
import com.example.control.NexusAccessibilityService
import com.example.control.ScreenCaptureStore
import com.example.data.ActionLogEntity
import com.example.data.AgentTaskEntity
import com.example.data.ChatMessageEntity
import com.example.data.LearnedPatternEntity
import com.example.data.TaskStepEntity
import com.example.data.UserSettings
import com.example.security.EmergencyStopController
import com.example.security.EmergencyStopState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NexusUiState(
    val settings: UserSettings = UserSettings(),
    val providerConfigs: Map<AiProviderType, ProviderConfig> = emptyMap(),
    val providerDiagnostics: Map<AiProviderType, Pair<Boolean?, String?>> = emptyMap(),
    val testingProvider: AiProviderType? = null,
    val lastConnectionTest: Pair<AiProviderType, ConnectionTestResult>? = null,
    val chatMessages: List<ChatMessageEntity> = emptyList(),
    val tasks: List<AgentTaskEntity> = emptyList(),
    val steps: List<TaskStepEntity> = emptyList(),
    val actionLogs: List<ActionLogEntity> = emptyList(),
    val learnedPatterns: List<LearnedPatternEntity> = emptyList(),
    val agentRuntime: AgentRuntimeState = AgentRuntimeState(),
    val emergencyStop: EmergencyStopState = EmergencyStopState(),
    val deviceStatus: DeviceControlStatus = DeviceControlStatus(),
    val showConsentDialogForGoal: String? = null
)

class MainViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {

    private val testingProviderFlow = MutableStateFlow<AiProviderType?>(null)
    private val lastTestFlow = MutableStateFlow<Pair<AiProviderType, ConnectionTestResult>?>(null)
    private val deviceStatusFlow = MutableStateFlow(DeviceControlStatus())
    private val consentGoalFlow = MutableStateFlow<String?>(null)

    private val coreDataFlow = combine(
        container.preferencesRepository.settings,
        container.memoryRepository.observeProviderConfigs(),
        container.memoryRepository.observeProviderTestDiagnostics(),
        container.memoryRepository.chatMessages,
        container.memoryRepository.tasks
    ) { settings, configs, diagnostics, messages, tasks ->
        CoreBundle(settings, configs, diagnostics, messages, tasks)
    }

    private val runtimeDataFlow = combine(
        container.memoryRepository.steps,
        container.memoryRepository.actionLogs,
        container.memoryRepository.learnedPatterns,
        container.orchestrator.runtimeState,
        EmergencyStopController.state
    ) { steps, logs, patterns, runtime, eStop ->
        RuntimeBundle(steps, logs, patterns, runtime, eStop)
    }

    private val controlStatusFlow = combine(
        deviceStatusFlow,
        NexusAccessibilityService.connected,
        NexusAccessibilityService.activePackage,
        ScreenCaptureStore.isActive,
        AutomationForegroundService.isRunning
    ) { base, a11y, activePkg, capture, fgs ->
        base.copy(
            accessibilityConnected = a11y || base.accessibilityConnected,
            activePackage = activePkg,
            mediaProjectionActive = capture,
            foregroundServiceRunning = fgs
        )
    }

    val uiState: StateFlow<NexusUiState> = combine(
        coreDataFlow,
        runtimeDataFlow,
        controlStatusFlow,
        testingProviderFlow,
        lastTestFlow,
        consentGoalFlow
    ) { values ->
        val core = values[0] as CoreBundle
        val runtime = values[1] as RuntimeBundle
        val control = values[2] as DeviceControlStatus
        @Suppress("UNCHECKED_CAST")
        val testing = values[3] as AiProviderType?
        @Suppress("UNCHECKED_CAST")
        val lastTest = values[4] as Pair<AiProviderType, ConnectionTestResult>?
        val consentGoal = values[5] as String?

        NexusUiState(
            settings = core.settings,
            providerConfigs = core.configs,
            providerDiagnostics = core.diagnostics,
            testingProvider = testing,
            lastConnectionTest = lastTest,
            chatMessages = core.messages,
            tasks = core.tasks,
            steps = runtime.steps,
            actionLogs = runtime.logs,
            learnedPatterns = runtime.patterns,
            agentRuntime = runtime.agentRuntime,
            emergencyStop = runtime.emergencyStop,
            deviceStatus = control.copy(floatingOverlayVisible = AutomationForegroundService.overlayVisible.value),
            showConsentDialogForGoal = consentGoal
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NexusUiState()
    )

    init {
        refreshPermissionStatus()
    }

    fun refreshPermissionStatus() {
        val ctx = getApplication<Application>()
        val a11yEnabled = isAccessibilityServiceEnabled(ctx)
        val overlayGranted = Settings.canDrawOverlays(ctx)
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        deviceStatusFlow.value = DeviceControlStatus(
            accessibilityConnected = a11yEnabled || NexusAccessibilityService.connected.value,
            mediaProjectionActive = ScreenCaptureStore.isActive.value,
            overlayPermissionGranted = overlayGranted,
            notificationsGranted = notifGranted,
            foregroundServiceRunning = AutomationForegroundService.isRunning.value,
            floatingOverlayVisible = AutomationForegroundService.overlayVisible.value,
            activePackage = NexusAccessibilityService.activePackage.value
        )
    }

    fun triggerEmergencyStop(source: String = "Header") {
        EmergencyStopController.triggerEmergencyStop(
            reason = "Emergency Stop activated from $source",
            source = source
        )
        AutomationForegroundService.stop(getApplication())
    }

    fun resetEmergencyStop() {
        EmergencyStopController.resetByUser()
    }

    fun sendChatPrompt(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        val state = uiState.value
        val providerType = state.settings.selectedProvider
        val config = state.providerConfigs[providerType] ?: ProviderConfig(providerType)
        val apiKey = container.memoryRepository.getApiKey(providerType)
        container.orchestrator.startConversationChat(
            prompt = trimmed,
            config = config,
            apiKey = apiKey,
            demoMode = state.settings.demoModeEnabled
        )
    }

    fun requestStartAutomation(goal: String) {
        val trimmed = goal.trim()
        if (trimmed.isEmpty()) return
        val state = uiState.value
        if (!state.settings.automationConsentAccepted && !state.settings.demoModeEnabled) {
            consentGoalFlow.value = trimmed
            return
        }
        launchAutomationInternal(trimmed)
    }

    fun acceptConsentAndStart() {
        val pendingGoal = consentGoalFlow.value ?: return
        consentGoalFlow.value = null
        viewModelScope.launch {
            container.preferencesRepository.setAutomationConsentAccepted(true)
            launchAutomationInternal(pendingGoal)
        }
    }

    fun dismissConsentDialog() {
        consentGoalFlow.value = null
    }

    private fun launchAutomationInternal(goal: String) {
        val state = uiState.value
        val providerType = state.settings.selectedProvider
        val config = state.providerConfigs[providerType] ?: ProviderConfig(providerType)
        val apiKey = container.memoryRepository.getApiKey(providerType)
        container.orchestrator.startAutomationTask(
            goal = goal,
            config = config,
            apiKey = apiKey,
            demoMode = state.settings.demoModeEnabled,
            includeScreenshots = state.settings.visionScreenshotsEnabled,
            redactSensitive = state.settings.redactSensitiveData,
            confirmSensitiveActions = state.settings.confirmSensitiveActions,
            memoryEnabled = state.settings.memoryEnabled
        )
    }

    fun stopGeneration() = container.orchestrator.stopGenerationOnly()

    fun pauseAutomation() = container.orchestrator.pauseAutomation()

    fun resumeAutomation() = container.orchestrator.resumeAutomation()

    fun resolveConfirmation(approved: Boolean) = container.orchestrator.resolveConfirmation(approved)

    fun selectProvider(provider: AiProviderType) {
        viewModelScope.launch {
            container.preferencesRepository.setSelectedProvider(provider)
        }
    }

    fun saveProviderConfig(
        provider: AiProviderType,
        baseUrl: String,
        model: String,
        streamingEnabled: Boolean,
        newApiKey: String?
    ) {
        viewModelScope.launch {
            container.memoryRepository.saveProviderSettings(
                type = provider,
                baseUrl = baseUrl,
                model = model,
                streamingEnabled = streamingEnabled,
                newApiKey = newApiKey
            )
        }
    }

    fun deleteProviderApiKey(provider: AiProviderType) {
        container.memoryRepository.deleteApiKey(provider)
    }

    fun testProviderConnection(
        providerType: AiProviderType,
        baseUrl: String,
        model: String,
        streamingEnabled: Boolean,
        unsavedApiKey: String?
    ) {
        viewModelScope.launch {
            testingProviderFlow.value = providerType
            if (!unsavedApiKey.isNullOrBlank()) {
                container.memoryRepository.saveProviderSettings(
                    type = providerType,
                    baseUrl = baseUrl,
                    model = model,
                    streamingEnabled = streamingEnabled,
                    newApiKey = unsavedApiKey
                )
            } else {
                container.memoryRepository.saveProviderSettings(
                    type = providerType,
                    baseUrl = baseUrl,
                    model = model,
                    streamingEnabled = streamingEnabled,
                    newApiKey = null
                )
            }

            val config = ProviderConfig(
                provider = providerType,
                baseUrl = baseUrl.trim().ifEmpty { providerType.defaultBaseUrl },
                model = model.trim().ifEmpty { providerType.defaultModel },
                streamingEnabled = streamingEnabled,
                hasApiKey = true
            )
            val key = unsavedApiKey?.takeIf { it.isNotBlank() }
                ?: container.memoryRepository.getApiKey(providerType)

            val result = container.providerRegistry.get(providerType).testConnection(config, key)
            container.memoryRepository.recordConnectionTest(providerType, result.success, result.message)
            lastTestFlow.value = providerType to result
            testingProviderFlow.value = null
        }
    }

    fun setDemoMode(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setDemoModeEnabled(enabled) }
    }

    fun setMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setMemoryEnabled(enabled) }
    }

    fun setVisionScreenshotsEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setVisionScreenshotsEnabled(enabled) }
    }

    fun setConfirmSensitiveActions(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setConfirmSensitiveActions(enabled) }
    }

    fun setRedactSensitiveData(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setRedactSensitiveData(enabled) }
    }

    fun setFloatingStopOverlay(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setFloatingStopOverlayEnabled(enabled)
            AutomationForegroundService.updateOverlay(getApplication(), enabled)
        }
    }

    fun setNeonGlowIntensity(value: Float) {
        viewModelScope.launch { container.preferencesRepository.setNeonGlowIntensity(value) }
    }

    fun clearMemory() {
        viewModelScope.launch {
            container.memoryRepository.clearAllMemory()
            container.memoryRepository.clearChatHistory()
        }
    }

    fun wipeAllApiKeys() {
        container.memoryRepository.clearAllApiKeys()
    }

    private fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        val enabledList = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabledList.any { info ->
            info.resolveInfo?.serviceInfo?.name?.contains("NexusAccessibilityService") == true
        }
    }

    private data class CoreBundle(
        val settings: UserSettings,
        val configs: Map<AiProviderType, ProviderConfig>,
        val diagnostics: Map<AiProviderType, Pair<Boolean?, String?>>,
        val messages: List<ChatMessageEntity>,
        val tasks: List<AgentTaskEntity>
    )

    private data class RuntimeBundle(
        val steps: List<TaskStepEntity>,
        val logs: List<ActionLogEntity>,
        val patterns: List<LearnedPatternEntity>,
        val agentRuntime: AgentRuntimeState,
        val emergencyStop: EmergencyStopState
    )

    class Factory(
        private val application: Application,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(application, container) as T
        }
    }
}
