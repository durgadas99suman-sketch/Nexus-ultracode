package com.example.agent

import com.example.ai.AiChatMessage
import com.example.ai.AiProviderRegistry
import com.example.ai.AiStreamEvent
import com.example.ai.ProviderConfig
import com.example.control.ScreenObservation
import com.example.data.AgentTaskEntity
import com.example.data.ChatMessageEntity
import com.example.data.NexusMemoryRepository
import com.example.data.TaskStepEntity
import com.example.security.EmergencyStopController
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AgentPhase(val label: String) {
    IDLE("IDLE"),
    OBSERVING("OBSERVING"),
    PLANNING("PLANNING"),
    ACTING("ACTING"),
    VERIFYING("VERIFYING"),
    RECOVERING("RECOVERING"),
    PAUSED("PAUSED"),
    AWAITING_CONFIRMATION("CONFIRMATION GATE"),
    EMERGENCY_STOPPED("E-STOPPED")
}

data class PendingConfirmationRequest(
    val category: SensitiveCategory,
    val actionSummary: String,
    val targetLabel: String,
    val toolCall: AgentToolCall
)

data class AgentRuntimeState(
    val phase: AgentPhase = AgentPhase.IDLE,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val activeTaskId: Long? = null,
    val activeGoal: String? = null,
    val latestObservation: ScreenObservation? = null,
    val streamingMessage: String = "",
    val pendingConfirmation: PendingConfirmationRequest? = null,
    val statusBanner: String = "Ready. Configure an AI provider or run Demo Mode."
)

/**
 * Coordinates the Observe -> Plan -> Act -> Verify -> Recover agent execution loop.
 * Honors local EmergencyStopController overrides immediately at every step.
 */
class AgentOrchestrator(
    private val scope: CoroutineScope,
    private val repository: NexusMemoryRepository,
    private val providerRegistry: AiProviderRegistry,
    private val visionEngine: VisionEngine,
    private val planningEngine: PlanningEngine,
    private val actionEngine: ActionEngine,
    private val verificationEngine: VerificationEngine,
    private val recoveryEngine: RecoveryEngine,
    private val memoryEngine: MemoryEngine,
    private val demoEngine: DemoScenarioEngine,
    private val onAutomationStateChanged: (running: Boolean, summary: String) -> Unit = { _, _ -> }
) {
    private val _runtimeState = MutableStateFlow(AgentRuntimeState())
    val runtimeState: StateFlow<AgentRuntimeState> = _runtimeState.asStateFlow()

    private var activeJob: Job? = null
    private var confirmationDeferred: CompletableDeferred<Boolean>? = null

    init {
        EmergencyStopController.addStopListener {
            confirmationDeferred?.complete(false)
            confirmationDeferred = null
            activeJob?.cancel()
            activeJob = null
            _runtimeState.value = _runtimeState.value.copy(
                phase = AgentPhase.EMERGENCY_STOPPED,
                isRunning = false,
                isPaused = false,
                pendingConfirmation = null,
                statusBanner = "EMERGENCY STOP ACTIVE — Automation halted until manually reset."
            )
            onAutomationStateChanged(false, "Emergency Stop active")
        }
    }

    fun startConversationChat(
        prompt: String,
        config: ProviderConfig,
        apiKey: String,
        demoMode: Boolean
    ) {
        if (EmergencyStopController.isStopped) {
            scope.launch {
                repository.addChatMessage(
                    ChatMessageEntity(
                        role = "ASSISTANT",
                        content = "Emergency Stop is active. Reset the Emergency Stop controller before sending prompts.",
                        isError = true
                    )
                )
            }
            return
        }

        activeJob?.cancel()
        val job = scope.launch(Dispatchers.IO) {
            repository.addChatMessage(ChatMessageEntity(role = "USER", content = prompt))
            val assistantId = repository.addChatMessage(
                ChatMessageEntity(
                    role = "ASSISTANT",
                    content = "",
                    providerName = if (demoMode) "Demo Mode" else config.provider.displayName,
                    modelName = if (demoMode) "Prism3D Dry-Run" else config.model
                )
            )
            _runtimeState.value = _runtimeState.value.copy(
                phase = AgentPhase.PLANNING,
                isRunning = true,
                streamingMessage = ""
            )

            if (demoMode) {
                val demoReply = buildString {
                    appendLine("Demo Mode Ready — Action Plan for \"$prompt\":")
                    appendLine("1. Observe device workspace via Vision Engine (Accessibility + Screen frame).")
                    appendLine("2. Launch Prism3D Mobile Engine using Android Intent APIs.")
                    appendLine("3. Initialize 3D Horror preset, Stalker AI prefab & volumetric fog.")
                    appendLine("4. Handle unexpected modal via Recovery Engine.")
                    appendLine("5. Pause at Blocking Safety Gate before publishing playable build.")
                    appendLine("\nTap 'Run Automation' in Chat or Control Center to watch the live dry-run execute.")
                }
                val words = demoReply.split(" ")
                val sb = StringBuilder()
                for (word in words) {
                    if (EmergencyStopController.isStopped) break
                    sb.append(word).append(' ')
                    val text = sb.toString()
                    _runtimeState.value = _runtimeState.value.copy(streamingMessage = text)
                    repository.updateChatMessage(assistantId, text, "structured_plan_ready", false)
                    delay(28L)
                }
                _runtimeState.value = _runtimeState.value.copy(
                    phase = AgentPhase.IDLE,
                    isRunning = false,
                    streamingMessage = ""
                )
                return@launch
            }

            val provider = providerRegistry.get(config.provider)
            val messages = listOf(
                AiChatMessage(
                    AiChatMessage.Role.SYSTEM,
                    "You are NEXUS ULTRA CODE, a helpful Android AI operator assistant. Explain how you will accomplish tasks cleanly and concisely."
                ),
                AiChatMessage(AiChatMessage.Role.USER, prompt)
            )
            var finalError: String? = null
            val buffer = StringBuilder()
            provider.streamChat(config, apiKey, messages).collect { event ->
                when (event) {
                    is AiStreamEvent.Delta -> {
                        buffer.append(event.chunk)
                        val snapshot = buffer.toString()
                        _runtimeState.value = _runtimeState.value.copy(streamingMessage = snapshot)
                        repository.updateChatMessage(assistantId, snapshot, null, false)
                    }
                    is AiStreamEvent.Completed -> {
                        val doneText = event.fullText.ifBlank { buffer.toString() }
                        repository.updateChatMessage(assistantId, doneText, null, false)
                    }
                    is AiStreamEvent.Error -> {
                        finalError = event.message
                        repository.updateChatMessage(assistantId, event.message, null, true)
                    }
                }
            }
            _runtimeState.value = _runtimeState.value.copy(
                phase = if (EmergencyStopController.isStopped) AgentPhase.EMERGENCY_STOPPED else AgentPhase.IDLE,
                isRunning = false,
                streamingMessage = "",
                statusBanner = finalError ?: "Response completed."
            )
        }
        activeJob = job
        EmergencyStopController.registerJob(job)
    }

    fun startAutomationTask(
        goal: String,
        config: ProviderConfig,
        apiKey: String,
        demoMode: Boolean,
        includeScreenshots: Boolean,
        redactSensitive: Boolean,
        confirmSensitiveActions: Boolean,
        memoryEnabled: Boolean
    ) {
        if (EmergencyStopController.isStopped) {
            _runtimeState.value = _runtimeState.value.copy(
                phase = AgentPhase.EMERGENCY_STOPPED,
                statusBanner = "Cannot start automation while Emergency Stop is locked."
            )
            return
        }

        activeJob?.cancel()
        val job = scope.launch(Dispatchers.IO) {
            if (demoMode) {
                demoEngine.reset(goal)
            }

            val taskId = repository.createTask(
                AgentTaskEntity(
                    goalPrompt = goal,
                    status = "RUNNING",
                    isDemoRun = demoMode,
                    providerName = if (demoMode) "Demo Mode" else config.provider.displayName,
                    modelName = if (demoMode) "Prism3D Dry-Run" else config.model
                )
            )
            repository.addChatMessage(
                ChatMessageEntity(
                    role = "USER",
                    content = "[AUTOMATION] $goal"
                )
            )
            val assistantMsgId = repository.addChatMessage(
                ChatMessageEntity(
                    role = "ASSISTANT",
                    content = "Initializing Observe → Plan → Act → Verify loop...",
                    providerName = if (demoMode) "Demo Mode" else config.provider.displayName,
                    modelName = if (demoMode) "Prism3D Dry-Run" else config.model
                )
            )

            onAutomationStateChanged(true, goal)
            _runtimeState.value = AgentRuntimeState(
                phase = AgentPhase.OBSERVING,
                isRunning = true,
                activeTaskId = taskId,
                activeGoal = goal,
                statusBanner = "Automation active: $goal"
            )

            val recentHistory = mutableListOf<String>()
            var consecutiveFailures = 0
            var planSeeded = false
            val maxIterations = 12
            val transcript = StringBuilder()

            try {
                for (stepIdx in 0 until maxIterations) {
                    if (EmergencyStopController.isStopped) break
                    waitIfPaused(taskId)
                    if (EmergencyStopController.isStopped) break

                    // 1. OBSERVE
                    _runtimeState.value = _runtimeState.value.copy(
                        phase = AgentPhase.OBSERVING,
                        statusBanner = "Observing screen (iteration ${stepIdx + 1})..."
                    )
                    val observation = visionEngine.observe(demoMode, includeScreenshots, redactSensitive)
                    _runtimeState.value = _runtimeState.value.copy(latestObservation = observation)
                    memoryEngine.log(
                        taskId = taskId,
                        phase = "VISION",
                        toolName = "observe_screen",
                        target = observation.packageName,
                        outcome = if (observation.isProtectedBlocked) "BLOCKED" else "SUCCESS",
                        details = "${observation.activityHint} (${observation.nodes.size} nodes)"
                    )

                    // 2. PLAN
                    _runtimeState.value = _runtimeState.value.copy(
                        phase = AgentPhase.PLANNING,
                        statusBanner = "Planning next structured tool call..."
                    )
                    val hints = if (memoryEnabled) memoryEngine.getPackageHints(observation.packageName) else emptyList()
                    val plan = planningEngine.planNext(
                        goal = goal,
                        observation = observation,
                        learnedHints = hints,
                        recentHistory = recentHistory,
                        config = config,
                        apiKey = apiKey,
                        demoMode = demoMode
                    )
                    if (!planSeeded && plan.plannedSteps.isNotEmpty()) {
                        planSeeded = true
                        plan.plannedSteps.forEachIndexed { idx, s ->
                            repository.addStep(
                                TaskStepEntity(
                                    taskId = taskId,
                                    stepIndex = idx,
                                    title = s.title,
                                    toolName = s.toolHint,
                                    detail = s.detail,
                                    status = "PLANNED"
                                )
                            )
                        }
                    }

                    transcript.appendLine("• ${plan.assistantThought}")
                    repository.updateChatMessage(
                        assistantMsgId,
                        transcript.toString().trim(),
                        "${plan.nextToolCall.toolName}: ${plan.nextToolCall.rationale}",
                        false
                    )

                    // 3. VALIDATE + SAFETY GATE
                    val validation = ActionValidator.validate(
                        toolCall = plan.nextToolCall,
                        observation = observation,
                        confirmSensitiveActions = confirmSensitiveActions
                    )
                    val approved = when (validation) {
                        is ValidationResult.Allowed -> true
                        is ValidationResult.Blocked -> {
                            consecutiveFailures++
                            memoryEngine.log(taskId, "SAFETY", plan.nextToolCall.toolName, observation.packageName, "BLOCKED", validation.reason)
                            transcript.appendLine("⚠ Safety Guardrail blocked action: ${validation.reason}")
                            repository.updateChatMessage(assistantMsgId, transcript.toString().trim(), "BLOCKED", true)
                            val recovery = recoveryEngine.suggestRecovery(observation, validation.reason, consecutiveFailures)
                            if (recovery is AgentToolCall.RequestUserHelp || recovery == null) {
                                repository.updateTaskStatus(taskId, "PAUSED")
                                break
                            }
                            false
                        }
                        is ValidationResult.RequiresConfirmation -> {
                            memoryEngine.log(
                                taskId,
                                "SAFETY",
                                plan.nextToolCall.toolName,
                                validation.targetLabel,
                                "PAUSED",
                                "Awaiting user approval (${validation.category.title})"
                            )
                            val deferred = CompletableDeferred<Boolean>()
                            confirmationDeferred = deferred
                            repository.updateTaskStatus(taskId, "PAUSED")
                            _runtimeState.value = _runtimeState.value.copy(
                                phase = AgentPhase.AWAITING_CONFIRMATION,
                                isPaused = true,
                                pendingConfirmation = PendingConfirmationRequest(
                                    category = validation.category,
                                    actionSummary = validation.actionSummary,
                                    targetLabel = validation.targetLabel,
                                    toolCall = plan.nextToolCall
                                ),
                                statusBanner = "Paused for confirmation: ${validation.category.title}"
                            )
                            val userApproved = deferred.await()
                            confirmationDeferred = null
                            _runtimeState.value = _runtimeState.value.copy(
                                pendingConfirmation = null,
                                isPaused = false
                            )
                            if (userApproved && !EmergencyStopController.isStopped) {
                                repository.updateTaskStatus(taskId, "RUNNING")
                                memoryEngine.log(taskId, "SAFETY", plan.nextToolCall.toolName, validation.targetLabel, "CONFIRMED", "Approved by user")
                                true
                            } else {
                                memoryEngine.log(taskId, "SAFETY", plan.nextToolCall.toolName, validation.targetLabel, "CANCELLED", "Denied by user")
                                transcript.appendLine("✖ Sensitive action denied by user. Pausing automation.")
                                repository.updateChatMessage(assistantMsgId, transcript.toString().trim(), "USER_DENIED", false)
                                repository.updateTaskStatus(taskId, "PAUSED")
                                break
                            }
                        }
                    }

                    if (!approved) continue

                    // Check completion or help escalation
                    if (plan.nextToolCall is AgentToolCall.CompleteTask) {
                        val stepId = repository.addStep(
                            TaskStepEntity(
                                taskId = taskId,
                                stepIndex = stepIdx + 10,
                                title = "Task Complete",
                                toolName = "complete_task",
                                detail = plan.nextToolCall.summary,
                                status = "COMPLETED",
                                verificationNote = "Goal verified"
                            )
                        )
                        repository.updateStepStatus(stepId, "COMPLETED", "Verified")
                        repository.updateTaskStatus(taskId, "COMPLETED")
                        memoryEngine.log(taskId, "VERIFY", "complete_task", observation.packageName, "SUCCESS", plan.nextToolCall.summary)
                        transcript.appendLine("✔ ${plan.nextToolCall.summary}")
                        repository.updateChatMessage(assistantMsgId, transcript.toString().trim(), "complete_task", false)
                        break
                    }

                    if (plan.nextToolCall is AgentToolCall.RequestUserHelp) {
                        repository.updateTaskStatus(taskId, "PAUSED")
                        memoryEngine.log(taskId, "RECOVERY", "request_user_help", observation.packageName, "BLOCKED", plan.nextToolCall.reason)
                        transcript.appendLine("⏸ Manual Takeover Requested: ${plan.nextToolCall.reason}")
                        repository.updateChatMessage(assistantMsgId, transcript.toString().trim(), "request_user_help", false)
                        break
                    }

                    // 4. ACT
                    _runtimeState.value = _runtimeState.value.copy(
                        phase = AgentPhase.ACTING,
                        statusBanner = "Executing ${plan.nextToolCall.toolName}: ${plan.nextToolCall.rationale}"
                    )
                    val stepRowId = repository.addStep(
                        TaskStepEntity(
                            taskId = taskId,
                            stepIndex = stepIdx,
                            title = plan.nextToolCall.rationale.take(48),
                            toolName = plan.nextToolCall.toolName,
                            detail = plan.nextToolCall.rationale,
                            status = "IN_PROGRESS"
                        )
                    )
                    val execResult = actionEngine.execute(plan.nextToolCall, observation, demoMode)
                    recentHistory.add("${plan.nextToolCall.toolName} -> ${execResult.summary}")

                    // 5. VERIFY
                    _runtimeState.value = _runtimeState.value.copy(
                        phase = AgentPhase.VERIFYING,
                        statusBanner = "Verifying action outcome..."
                    )
                    delay(220L)
                    val afterObs = visionEngine.observe(demoMode, includeScreenshots, redactSensitive)
                    _runtimeState.value = _runtimeState.value.copy(latestObservation = afterObs)
                    val verification = verificationEngine.verify(observation, afterObs, plan.nextToolCall, execResult)

                    if (verification.verified) {
                        consecutiveFailures = 0
                        repository.updateStepStatus(stepRowId, "COMPLETED", verification.note)
                        memoryEngine.log(taskId, "ACTION", plan.nextToolCall.toolName, afterObs.packageName, "SUCCESS", execResult.summary)
                        if (memoryEnabled) {
                            memoryEngine.recordSuccessfulPattern(observation, plan.nextToolCall)
                        }
                    } else {
                        consecutiveFailures++
                        repository.updateStepStatus(stepRowId, "FAILED", verification.note)
                        memoryEngine.log(taskId, "VERIFY", plan.nextToolCall.toolName, afterObs.packageName, "FAILED", verification.note)

                        // 6. RECOVER
                        _runtimeState.value = _runtimeState.value.copy(
                            phase = AgentPhase.RECOVERING,
                            statusBanner = "Recovery Engine analyzing failed transition..."
                        )
                        val recoveryTool = recoveryEngine.suggestRecovery(afterObs, verification.note, consecutiveFailures)
                        if (recoveryTool != null && recoveryTool !is AgentToolCall.RequestUserHelp) {
                            val recResult = actionEngine.execute(recoveryTool, afterObs, demoMode)
                            memoryEngine.log(
                                taskId,
                                "RECOVERY",
                                recoveryTool.toolName,
                                afterObs.packageName,
                                if (recResult.success) "SUCCESS" else "FAILED",
                                recResult.summary
                            )
                            if (recResult.success) {
                                repository.updateStepStatus(stepRowId, "RECOVERED", "Recovered via ${recoveryTool.toolName}")
                            }
                        } else {
                            transcript.appendLine("⚠ Recovery paused for manual intervention: ${verification.note}")
                            repository.updateChatMessage(assistantMsgId, transcript.toString().trim(), "RECOVERY_PAUSED", true)
                            repository.updateTaskStatus(taskId, "FAILED")
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                if (!EmergencyStopController.isStopped) {
                    val msg = e.message ?: "Unexpected agent engine error"
                    repository.updateTaskStatus(taskId, "FAILED")
                    memoryEngine.log(taskId, "RECOVERY", "engine_error", "agent", "FAILED", msg)
                    transcript.appendLine("✖ Error: $msg")
                    repository.updateChatMessage(assistantMsgId, transcript.toString().trim(), "ERROR", true)
                    _runtimeState.value = _runtimeState.value.copy(statusBanner = msg)
                }
            } finally {
                if (EmergencyStopController.isStopped) {
                    repository.updateTaskStatus(taskId, "EMERGENCY_STOPPED")
                    memoryEngine.log(taskId, "E_STOP", "emergency_stop", "controller", "CANCELLED", "Halted by Emergency Stop")
                }
                val stopped = EmergencyStopController.isStopped
                _runtimeState.value = _runtimeState.value.copy(
                    phase = if (stopped) AgentPhase.EMERGENCY_STOPPED else AgentPhase.IDLE,
                    isRunning = false,
                    isPaused = false,
                    pendingConfirmation = null,
                    statusBanner = if (stopped) {
                        "EMERGENCY STOP ACTIVE — Reset required."
                    } else {
                        "Automation session finished."
                    }
                )
                onAutomationStateChanged(false, "Idle")
            }
        }
        activeJob = job
        EmergencyStopController.registerJob(job)
    }

    fun resolveConfirmation(approved: Boolean) {
        confirmationDeferred?.complete(approved)
    }

    fun pauseAutomation() {
        val current = _runtimeState.value
        if (!current.isRunning) return
        _runtimeState.value = current.copy(
            isPaused = true,
            phase = AgentPhase.PAUSED,
            statusBanner = "Automation paused by user."
        )
        current.activeTaskId?.let { id ->
            scope.launch(Dispatchers.IO) { repository.updateTaskStatus(id, "PAUSED") }
        }
    }

    fun resumeAutomation() {
        if (EmergencyStopController.isStopped) return
        val current = _runtimeState.value
        if (!current.isRunning) return
        _runtimeState.value = current.copy(
            isPaused = false,
            phase = AgentPhase.OBSERVING,
            statusBanner = "Resuming automation..."
        )
        current.activeTaskId?.let { id ->
            scope.launch(Dispatchers.IO) { repository.updateTaskStatus(id, "RUNNING") }
        }
    }

    fun stopGenerationOnly() {
        activeJob?.cancel()
        activeJob = null
        confirmationDeferred?.complete(false)
        confirmationDeferred = null
        onAutomationStateChanged(false, "Stopped")
        _runtimeState.value = _runtimeState.value.copy(
            phase = if (EmergencyStopController.isStopped) AgentPhase.EMERGENCY_STOPPED else AgentPhase.IDLE,
            isRunning = false,
            isPaused = false,
            pendingConfirmation = null,
            statusBanner = "Generation / task stopped."
        )
    }

    private suspend fun waitIfPaused(taskId: Long) {
        while (_runtimeState.value.isPaused && !EmergencyStopController.isStopped) {
            delay(200L)
        }
        if (!EmergencyStopController.isStopped && _runtimeState.value.isRunning) {
            repository.updateTaskStatus(taskId, "RUNNING")
        }
    }
}
