package com.example

import com.example.agent.ActionValidator
import com.example.agent.AgentToolCall
import com.example.agent.DemoScenarioEngine
import com.example.agent.RecoveryEngine
import com.example.agent.SensitiveCategory
import com.example.agent.ToolCallParser
import com.example.agent.ValidationResult
import com.example.agent.VerificationEngine
import com.example.control.ActionExecutionResult
import com.example.control.ScreenObservation
import com.example.control.UiBounds
import com.example.control.UiNodeInfo
import com.example.security.PrivacyRedactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentEngineAndValidationTest {

    private fun sampleObservation(
        packageName: String = "com.demo.gameengine",
        nodes: List<UiNodeInfo> = listOf(
            UiNodeInfo("n_0", "Button", "Create Scene", "", "btn_create", UiBounds(100, 200, 400, 320), true, false, false, true),
            UiNodeInfo("n_1", "EditText", "[REDACTED_CREDENTIAL]", "Password", "et_password", UiBounds(100, 400, 900, 500), true, true, false, true, isPasswordRedacted = true),
            UiNodeInfo("n_2", "Button", "Delete Project", "", "btn_delete", UiBounds(100, 600, 500, 720), true, false, false, true),
            UiNodeInfo("n_3", "Button", "Publish & Send", "", "btn_send", UiBounds(100, 800, 500, 920), true, false, false, true)
        ),
        protectedBlocked: Boolean = false
    ) = ScreenObservation(
        packageName = packageName,
        activityHint = "Editor",
        screenWidth = 1080,
        screenHeight = 2400,
        nodes = nodes,
        isProtectedBlocked = protectedBlocked
    )

    @Test
    fun `ToolCallParser parses fenced structured JSON into AgentToolCall`() {
        val raw = """
            ```json
            {
              "thought": "Tap the Create Scene button.",
              "plan_steps": [
                {"title": "Create Scene", "tool": "tap_node", "detail": "Open scene wizard"}
              ],
              "tool_call": {
                "tool": "tap_node",
                "args": {"node_id": "n_0", "expected_label": "Create Scene"},
                "rationale": "Start new 3D scene"
              }
            }
            ```
        """.trimIndent()

        val result = ToolCallParser.parsePlanResponse(raw)
        assertTrue(result.isSuccess)
        val plan = result.getOrThrow()
        assertEquals(1, plan.plannedSteps.size)
        assertTrue(plan.nextToolCall is AgentToolCall.TapNode)
        val tap = plan.nextToolCall as AgentToolCall.TapNode
        assertEquals("n_0", tap.nodeId)
    }

    @Test
    fun `ToolCallParser rejects unknown or malformed tool calls`() {
        val badRaw = """{"thought":"x","tool_call":{"tool":"exec_shell","args":{}}}"""
        val result = ToolCallParser.parsePlanResponse(badRaw)
        assertTrue(result.isFailure)
    }

    @Test
    fun `ActionValidator blocks out-of-bounds coordinates and password nodes`() {
        val obs = sampleObservation()
        val outOfBounds = ActionValidator.validate(
            AgentToolCall.TapCoordinates(1500, 900, "tap outside"),
            obs,
            emergencyStopped = false
        )
        assertTrue(outOfBounds is ValidationResult.Blocked)

        val passwordTap = ActionValidator.validate(
            AgentToolCall.TapNode("n_1", "Password", "tap password field"),
            obs,
            emergencyStopped = false
        )
        assertTrue(passwordTap is ValidationResult.Blocked)
    }

    @Test
    fun `ActionValidator blocks protected OS security screens`() {
        val obs = sampleObservation(packageName = "com.google.android.permissioncontroller", protectedBlocked = true)
        val result = ActionValidator.validate(
            AgentToolCall.TapCoordinates(300, 300, "auto allow permission"),
            obs,
            emergencyStopped = false
        )
        assertTrue(result is ValidationResult.Blocked)
    }

    @Test
    fun `ActionValidator triggers blocking confirmation gate on delete and send actions`() {
        val obs = sampleObservation()
        val deleteRes = ActionValidator.validate(
            AgentToolCall.TapNode("n_2", "Delete Project", "delete old asset"),
            obs,
            emergencyStopped = false,
            confirmSensitiveActions = true
        )
        assertTrue(deleteRes is ValidationResult.RequiresConfirmation)
        assertEquals(SensitiveCategory.DELETE_CONTENT, (deleteRes as ValidationResult.RequiresConfirmation).category)

        val sendRes = ActionValidator.validate(
            AgentToolCall.TapNode("n_3", "Publish & Send", "send message"),
            obs,
            emergencyStopped = false,
            confirmSensitiveActions = true
        )
        assertTrue(sendRes is ValidationResult.RequiresConfirmation)
        assertEquals(SensitiveCategory.SEND_MESSAGE, (sendRes as ValidationResult.RequiresConfirmation).category)
    }

    @Test
    fun `PrivacyRedactor strips passwords, OTPs, and payment card numbers`() {
        assertEquals("[REDACTED_CREDENTIAL]", PrivacyRedactor.redactNodeText("mySecret123", isPassword = true))
        val otpRedacted = PrivacyRedactor.redactText("Your verification code is 492817 for login")
        assertFalse(otpRedacted.contains("492817"))
        val cardRedacted = PrivacyRedactor.redactText("Card 4532 1111 2222 3333")
        assertFalse(cardRedacted.contains("4532"))
    }

    @Test
    fun `VerificationEngine and RecoveryEngine handle unchanged screens and escalate after 3 failures`() {
        val obs = sampleObservation()
        val verificationEngine = VerificationEngine()
        val unchanged = verificationEngine.verify(
            before = obs,
            after = obs,
            toolCall = AgentToolCall.TapNode("n_0", "Create Scene", "tap"),
            executionResult = ActionExecutionResult(true, "tapped")
        )
        assertFalse(unchanged.verified)

        val recoveryEngine = RecoveryEngine()
        val escalate = recoveryEngine.suggestRecovery(obs, "No transition", consecutiveFailures = 3)
        assertTrue(escalate is AgentToolCall.RequestUserHelp)
    }

    @Test
    fun `DemoScenarioEngine walks through 3D horror game stages and recovers modal`() {
        val demo = DemoScenarioEngine()
        demo.reset("Create a 3D horror game using this game engine.")

        val s0 = demo.observeCurrentScreen()
        val p0 = demo.planNextStep(s0)
        assertTrue(p0.nextToolCall is AgentToolCall.OpenApp)
        assertTrue(demo.executeDemoTool(p0.nextToolCall).success)

        val s1 = demo.observeCurrentScreen()
        val p1 = demo.planNextStep(s1)
        assertTrue(p1.nextToolCall is AgentToolCall.TapNode)
        demo.executeDemoTool(p1.nextToolCall)

        // Stage 1 -> Stage 2 injects unexpected Shader Cache modal
        val modalScreen = demo.observeCurrentScreen()
        assertTrue(modalScreen.activityHint.contains("Modal"))
        val recoveryPlan = demo.planNextStep(modalScreen)
        assertEquals("n_modal_dismiss", (recoveryPlan.nextToolCall as AgentToolCall.TapNode).nodeId)
        assertTrue(demo.executeDemoTool(recoveryPlan.nextToolCall).success)

        // Back cleanly in Scene Editor
        val editorScreen = demo.observeCurrentScreen()
        assertTrue(editorScreen.activityHint.contains("Scene Editor"))
    }
}
