package com.example.agent

import com.example.control.ScreenObservation
import com.example.control.UiNodeInfo
import com.example.security.EmergencyStopController
import com.example.security.PrivacyRedactor

enum class SensitiveCategory(val title: String) {
    SEND_MESSAGE("Send Message / Publish"),
    DELETE_CONTENT("Delete or Destructive Action"),
    PURCHASE("Purchase / Financial Action"),
    SENSITIVE_SETTINGS("Sensitive System or Security Setting")
}

sealed interface ValidationResult {
    data object Allowed : ValidationResult
    data class Blocked(val reason: String) : ValidationResult
    data class RequiresConfirmation(
        val category: SensitiveCategory,
        val actionSummary: String,
        val targetLabel: String
    ) : ValidationResult
}

/**
 * Deterministic safety & bounds validator for all structured AI tool calls.
 * Never allows bypassing lock screens, permission dialogs, password fields, or Emergency Stop.
 */
object ActionValidator {

    private val sendKeywords = listOf("send", "post", "publish", "submit message", "reply", "tweet", "share now")
    private val deleteKeywords = listOf("delete", "remove", "erase", "wipe", "uninstall", "clear all", "discard")
    private val purchaseKeywords = listOf("buy", "pay", "purchase", "checkout", "subscribe", "confirm order", "transfer")
    private val sensitiveSettingKeywords = listOf(
        "security", "password", "pin", "biometric", "fingerprint", "face unlock",
        "factory reset", "developer options", "accessibility", "device admin", "permissions"
    )

    fun validate(
        toolCall: AgentToolCall,
        observation: ScreenObservation,
        emergencyStopped: Boolean = EmergencyStopController.isStopped,
        confirmSensitiveActions: Boolean = true
    ): ValidationResult {
        if (emergencyStopped) {
            return ValidationResult.Blocked("Emergency Stop is active. Reset required before executing actions.")
        }

        if (observation.isProtectedBlocked || PrivacyRedactor.isProtectedSystemPackage(observation.packageName)) {
            if (toolCall !is AgentToolCall.RequestUserHelp && toolCall !is AgentToolCall.WaitAndObserve) {
                return ValidationResult.Blocked(
                    "Protected OS screen (${observation.packageName}) detected. Security, lock screens, and permission dialogs cannot be automated."
                )
            }
        }

        return when (toolCall) {
            is AgentToolCall.TapCoordinates -> {
                if (toolCall.x < 0 || toolCall.y < 0 ||
                    toolCall.x > observation.screenWidth || toolCall.y > observation.screenHeight
                ) {
                    ValidationResult.Blocked(
                        "Tap coordinates (${toolCall.x}, ${toolCall.y}) are outside display bounds ${observation.screenWidth}x${observation.screenHeight}."
                    )
                } else {
                    ValidationResult.Allowed
                }
            }

            is AgentToolCall.Swipe -> {
                val maxW = observation.screenWidth.coerceAtLeast(1)
                val maxH = observation.screenHeight.coerceAtLeast(1)
                if (toolCall.startX !in 0..maxW || toolCall.endX !in 0..maxW ||
                    toolCall.startY !in 0..maxH || toolCall.endY !in 0..maxH
                ) {
                    ValidationResult.Blocked("Swipe coordinates exceed screen bounds.")
                } else {
                    ValidationResult.Allowed
                }
            }

            is AgentToolCall.TapNode -> {
                val node = observation.nodes.firstOrNull { it.nodeId == toolCall.nodeId }
                    ?: return ValidationResult.Blocked("Target node '${toolCall.nodeId}' is not present on the current screen.")
                if (!node.isEnabled) {
                    return ValidationResult.Blocked("Target '${node.primaryLabel()}' is currently disabled.")
                }
                if (node.isPasswordRedacted) {
                    return ValidationResult.Blocked("Blocked interaction with credential/password/OTP field.")
                }
                checkSensitiveNode(node, toolCall.rationale, confirmSensitiveActions)
            }

            is AgentToolCall.TypeText -> {
                if (toolCall.text.isEmpty()) {
                    return ValidationResult.Blocked("Cannot type empty text.")
                }
                val node = toolCall.nodeId?.let { id -> observation.nodes.firstOrNull { it.nodeId == id } }
                if (toolCall.nodeId != null && node == null) {
                    return ValidationResult.Blocked("Input node '${toolCall.nodeId}' not found on screen.")
                }
                if (node?.isPasswordRedacted == true) {
                    return ValidationResult.Blocked("Password, OTP, and payment fields cannot be automated or captured.")
                }
                val combined = listOfNotNull(node?.primaryLabel(), toolCall.expectedLabel, toolCall.rationale)
                    .joinToString(" ")
                    .lowercase()
                if (PrivacyRedactor.isSensitiveNode(false, combined, null, node?.viewId)) {
                    return ValidationResult.Blocked("Sensitive credential input blocked by privacy guardrail.")
                }
                ValidationResult.Allowed
            }

            is AgentToolCall.OpenApp -> {
                val target = toolCall.appNameOrPackage.lowercase()
                if (PrivacyRedactor.isProtectedSystemPackage(target)) {
                    return ValidationResult.Blocked("Opening protected security package '$target' is not permitted.")
                }
                ValidationResult.Allowed
            }

            is AgentToolCall.Scroll,
            is AgentToolCall.PressBack,
            is AgentToolCall.WaitAndObserve,
            is AgentToolCall.CompleteTask,
            is AgentToolCall.RequestUserHelp -> ValidationResult.Allowed
        }
    }

    private fun checkSensitiveNode(
        node: UiNodeInfo,
        rationale: String,
        confirmSensitiveActions: Boolean
    ): ValidationResult {
        if (!confirmSensitiveActions) return ValidationResult.Allowed
        val text = "${node.primaryLabel()} ${node.contentDescription} $rationale".lowercase()
        val category = when {
            purchaseKeywords.any { text.contains(it) } -> SensitiveCategory.PURCHASE
            deleteKeywords.any { text.contains(it) } -> SensitiveCategory.DELETE_CONTENT
            sendKeywords.any { text.contains(it) } -> SensitiveCategory.SEND_MESSAGE
            sensitiveSettingKeywords.any { text.contains(it) } -> SensitiveCategory.SENSITIVE_SETTINGS
            else -> null
        } ?: return ValidationResult.Allowed

        return ValidationResult.RequiresConfirmation(
            category = category,
            actionSummary = "Tap '${node.primaryLabel()}' — $rationale",
            targetLabel = node.primaryLabel()
        )
    }
}
