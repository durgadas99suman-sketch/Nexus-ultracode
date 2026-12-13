package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.agent.ActionEngine
import com.example.agent.AgentOrchestrator
import com.example.agent.DemoScenarioEngine
import com.example.agent.MemoryEngine
import com.example.agent.PlanningEngine
import com.example.agent.RecoveryEngine
import com.example.agent.VerificationEngine
import com.example.agent.VisionEngine
import com.example.ai.AiProviderRegistry
import com.example.control.AppLauncher
import com.example.control.AutomationForegroundService
import com.example.data.NexusDatabase
import com.example.data.NexusMemoryRepository
import com.example.data.NexusPreferencesRepository
import com.example.security.AndroidKeystoreVault
import com.example.security.KeyVault
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

class NexusApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        container = AppContainer(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val automationChannel = NotificationChannel(
                CHANNEL_AUTOMATION,
                getString(R.string.notification_channel_automation_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.notification_channel_automation_desc)
            }
            val captureChannel = NotificationChannel(
                CHANNEL_CAPTURE,
                getString(R.string.notification_channel_capture_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_capture_desc)
            }
            nm.createNotificationChannel(automationChannel)
            nm.createNotificationChannel(captureChannel)
        }
    }

    companion object {
        const val CHANNEL_AUTOMATION = "nexus_automation_channel"
        const val CHANNEL_CAPTURE = "nexus_capture_channel"
    }
}

class AppContainer(application: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val keyVault: KeyVault = AndroidKeystoreVault(application)
    val database: NexusDatabase = NexusDatabase.getInstance(application)
    val memoryRepository: NexusMemoryRepository = NexusMemoryRepository(database.nexusDao(), keyVault)
    val preferencesRepository: NexusPreferencesRepository = NexusPreferencesRepository(application)
    val providerRegistry: AiProviderRegistry = AiProviderRegistry.createDefault(okHttpClient)
    val appLauncher: AppLauncher = AppLauncher(application)

    private val demoEngine = DemoScenarioEngine()
    private val visionEngine = VisionEngine(demoEngine)
    private val planningEngine = PlanningEngine(providerRegistry, demoEngine)
    private val actionEngine = ActionEngine(appLauncher, demoEngine)
    private val verificationEngine = VerificationEngine()
    private val recoveryEngine = RecoveryEngine()
    private val memoryEngine = MemoryEngine(memoryRepository)

    val orchestrator: AgentOrchestrator = AgentOrchestrator(
        scope = appScope,
        repository = memoryRepository,
        providerRegistry = providerRegistry,
        visionEngine = visionEngine,
        planningEngine = planningEngine,
        actionEngine = actionEngine,
        verificationEngine = verificationEngine,
        recoveryEngine = recoveryEngine,
        memoryEngine = memoryEngine,
        demoEngine = demoEngine,
        onAutomationStateChanged = { running, summary ->
            appScope.launch {
                val showOverlay = preferencesRepository.settings.first().floatingStopOverlayEnabled
                if (running) {
                    AutomationForegroundService.start(application, summary, showOverlay)
                } else {
                    AutomationForegroundService.stop(application)
                }
            }
        }
    )
}
