package com.example.agent

import com.example.ai.AiChatMessage
import com.example.ai.AiProviderRegistry
import com.example.ai.ProviderConfig
import com.example.control.ActionExecutionResult
import com.example.control.AppLauncher
import com.example.control.NexusAccessibilityService
import com.example.control.ScreenCaptureStore
import com.example.control.ScreenObservation
import com.example.data.ActionLogEntity
import com.example.data.NexusMemoryRepository
import kotlinx.coroutines.delay

/**
 * 1. Vision Engine: Combines redacted Accessibility UI tree + optional MediaProjection JPEG screenshot.
 */
class VisionEngine(
    private val demoEngine: DemoScenarioEngine
) {
    fun observe(
        demoMode: Boolean,
        includeScreenshot: Boolean,
        redactSensitive: Boolean
    ): ScreenObservation {
        if (demoMode) {
            return demoEngine.observeCurrentScreen()
        }
        val liveTree = NexusAccessibilityService.captureCurrentScreen(redactSensitive)
        val screenshot = if (includeScreenshot) ScreenCaptureStore.latestJpegBase64() else null
        return liveTree.copy(screenshotBase64Jpeg = screenshot)
    }
}

/**
 * 2. Planning Engine: Breaks requests into actionable steps and emits structured tool calls.
 */
class PlanningEngine(
    private val providerRegistry: AiProviderRegistry,
    private val demoEngine: DemoScenarioEngine
) {
    suspend fun planNext(
        goal: String,
        observation: ScreenObservation,
        learnedHints: List<String>,
        recentHistory: List<String>,
        config: ProviderConfig,
        apiKey: String,
        demoMode: Boolean
    ): AgentPlanResponse {
        if (demoMode) {
            delay(550L)
            return demoEngine.planNextStep(observation)
        }

        val provider = providerRegistry.get(config.provider)
        val systemPrompt = buildSystemPrompt()
        val userPrompt = buildString {
            appendLine("USER GOAL: $goal")
            if (learnedHints.isNotEmpty()) {
                appendLine("\nMEMORY HINTS FOR THIS APP:")
                learnedHints.forEach { appendLine("- $it") }
            }
            if (recentHistory.isNotEmpty()) {
                appendLine("\nRECENT STEPS EXECUTED:")
                recentHistory.takeLast(6).forEach { appendLine("- $it") }
            }
            appendLine("\nCURRENT SCREEN OBSERVATION:")
            appendLine(observation.toCompactPromptText())
            appendLine("\nReturn strict JSON matching the schema.")
        }

        val messages = listOf(
            AiChatMessage(AiChatMessage.Role.SYSTEM, systemPrompt),
            AiChatMessage(
                role = AiChatMessage.Role.USER,
                content = userPrompt,
                screenshotBase64Jpeg = if (config.provider.supportsVision) observation.screenshotBase64Jpeg else null
            )
        )

        val raw = provider.complete(config, apiKey, messages, jsonMode = true)
        return ToolCallParser.parsePlanResponse(raw).getOrThrow()
    }

    private fun buildSystemPrompt(): String = """
        You are NEXUS ULTRA CODE, a precision Android device automation planner.
        You observe the current Android screen (redacted UI hierarchy and optional screenshot)
        and choose ONE safe, structured tool call at a time. Never invent hidden system APIs.
        Never attempt to read or enter passwords, OTPs, payment info, or bypass lock screens/permission dialogs.

        Respond ONLY with valid JSON:
        {
          "thought": "brief reasoning about current UI and next step",
          "plan_steps": [
            {"title": "short step", "tool": "tap_node", "detail": "what this achieves"}
          ],
          "tool_call": {
            "tool": "tap_node | tap_coordinates | scroll | swipe | type_text | press_back | open_app | wait_and_observe | complete_task | request_user_help",
            "args": { ... },
            "rationale": "why this specific action"
          }
        }
        Tool arg schemas:
        - tap_node: {"node_id": "...", "expected_label": "..."}
        - tap_coordinates: {"x": 540, "y": 1200}
        - scroll: {"direction": "DOWN" | "UP" | "LEFT" | "RIGHT"}
        - swipe: {"start_x": 540, "start_y": 1600, "end_x": 540, "end_y": 600, "duration_ms": 320}
        - type_text: {"node_id": "...", "text": "...", "expected_label": "..."}
        - press_back: {}
        - open_app: {"app": "app display name or package"}
        - wait_and_observe: {"duration_ms": 800}
        - complete_task: {"summary": "..."}
        - request_user_help: {"reason": "..."}
    """.trimIndent()
}

/**
 * 3. Action Engine: Executes validated Android actions via AccessibilityService, Intent APIs, or Demo mode.
 */
class ActionEngine(
    private val appLauncher: AppLauncher,
    private val demoEngine: DemoScenarioEngine
) {
    suspend fun execute(
        toolCall: AgentToolCall,
        observation: ScreenObservation,
        demoMode: Boolean
    ): ActionExecutionResult {
        if (demoMode) {
            delay(450L)
            return demoEngine.executeDemoTool(toolCall)
        }

        return when (toolCall) {
            is AgentToolCall.OpenApp -> appLauncher.launchApp(toolCall.appNameOrPackage)
            is AgentToolCall.TapNode -> {
                val node = observation.nodes.firstOrNull { it.nodeId == toolCall.nodeId }
                    ?: return ActionExecutionResult(false, "Tap node missing", "Node ${toolCall.nodeId} not found")
                NexusAccessibilityService.tapAt(node.bounds.centerX, node.bounds.centerY)
            }
            is AgentToolCall.TapCoordinates -> NexusAccessibilityService.tapAt(toolCall.x, toolCall.y)
            is AgentToolCall.Scroll -> NexusAccessibilityService.scrollDirection(
                toolCall.direction,
                observation.screenWidth,
                observation.screenHeight
            )
            is AgentToolCall.Swipe -> NexusAccessibilityService.swipe(
                toolCall.startX,
                toolCall.startY,
                toolCall.endX,
                toolCall.endY,
                toolCall.durationMs
            )
            is AgentToolCall.TypeText -> {
                val bounds = toolCall.nodeId?.let { id ->
                    observation.nodes.firstOrNull { it.nodeId == id }?.bounds
                }
                NexusAccessibilityService.typeIntoFocusedOrBounds(toolCall.text, bounds)
            }
            is AgentToolCall.PressBack -> NexusAccessibilityService.pressBack()
            is AgentToolCall.WaitAndObserve -> {
                delay(toolCall.durationMs)
                ActionExecutionResult(true, "Waited ${toolCall.durationMs}ms for UI settle")
            }
            is AgentToolCall.CompleteTask -> ActionExecutionResult(true, toolCall.summary)
            is AgentToolCall.RequestUserHelp -> ActionExecutionResult(false, toolCall.reason, toolCall.reason)
        }
    }
}

/**
 * 4. Verification Engine: Checks whether actions produced an observable UI transition or succeeded.
 */
class VerificationEngine {
    data class VerificationOutcome(
        val verified: Boolean,
        val screenChanged: Boolean,
        val note: String
    )

    fun verify(
        before: ScreenObservation,
        after: ScreenObservation,
        toolCall: AgentToolCall,
        executionResult: ActionExecutionResult
    ): VerificationOutcome {
        if (!executionResult.success) {
            return VerificationOutcome(
                verified = false,
                screenChanged = false,
                note = executionResult.errorReason ?: "Action dispatch failed"
            )
        }
        val beforeSig = "${before.packageName}|${before.activityHint}|${before.nodes.size}"
        val afterSig = "${after.packageName}|${after.activityHint}|${after.nodes.size}"
        val changed = beforeSig != afterSig || before.nodes.take(5).map { it.text } != after.nodes.take(5).map { it.text }
        val nonVisualOk = toolCall is AgentToolCall.WaitAndObserve ||
            toolCall is AgentToolCall.CompleteTask ||
            toolCall is AgentToolCall.TypeText
        return if (changed || nonVisualOk) {
            VerificationOutcome(true, changed, "Verified UI transition (${after.activityHint.ifBlank { after.packageName }})")
        } else {
            VerificationOutcome(false, false, "Screen state did not noticeably change after ${toolCall.toolName}")
        }
    }
}

/**
 * 5. Recovery Engine: Handles unexpected modals, failed actions, and stalled UI loops.
 */
class RecoveryEngine {
    fun suggestRecovery(
        observation: ScreenObservation,
        failureReason: String,
        consecutiveFailures: Int
    ): AgentToolCall? {
        if (consecutiveFailures >= 3) {
            return AgentToolCall.RequestUserHelp(
                reason = "Paused after $consecutiveFailures consecutive failures: $failureReason",
                rationale = "Escalate to manual user takeover when recovery retries exhaust"
            )
        }
        val dismissNode = observation.nodes.firstOrNull { node ->
            node.isClickable && listOf("dismiss", "close", "cancel", "ok", "skip", "not now")
                .any { kw -> node.primaryLabel().lowercase().contains(kw) }
        }
        if (dismissNode != null) {
            return AgentToolCall.TapNode(
                nodeId = dismissNode.nodeId,
                expectedLabel = dismissNode.primaryLabel(),
                rationale = "Dismiss unexpected modal '${dismissNode.primaryLabel()}' to recover"
            )
        }
        return if (consecutiveFailures == 1) {
            AgentToolCall.WaitAndObserve(700L, "Allow screen transition to settle before retrying")
        } else {
            AgentToolCall.PressBack("Navigate back from unexpected or unresponsive screen")
        }
    }
}

/**
 * 6. Memory Engine: Persists task history, action logs, and learned interface hints locally.
 */
class MemoryEngine(
    private val repository: NexusMemoryRepository
) {
    suspend fun log(
        taskId: Long?,
        phase: String,
        toolName: String,
        target: String,
        outcome: String,
        details: String
    ) {
        repository.logAction(
            ActionLogEntity(
                taskId = taskId,
                phase = phase,
                toolName = toolName,
                targetDescription = target,
                outcome = outcome,
                details = details
            )
        )
    }

    suspend fun getPackageHints(packageName: String): List<String> =
        repository.getHintsForPackage(packageName)
            .map { "${it.elementLabel} -> ${it.recommendedTool} (verified ${it.successCount}x)" }

    suspend fun recordSuccessfulPattern(
        observation: ScreenObservation,
        toolCall: AgentToolCall
    ) {
        val label = when (toolCall) {
            is AgentToolCall.TapNode -> toolCall.expectedLabel.ifBlank { toolCall.nodeId }
            is AgentToolCall.TypeText -> toolCall.expectedLabel.ifBlank { "TextInput" }
            is AgentToolCall.OpenApp -> toolCall.appNameOrPackage
            else -> return
        }
        repository.rememberUiPattern(
            packageName = observation.packageName,
            screenSignature = observation.activityHint.ifBlank { observation.packageName },
            elementLabel = label,
            recommendedTool = toolCall.toolName
        )
    }
}
