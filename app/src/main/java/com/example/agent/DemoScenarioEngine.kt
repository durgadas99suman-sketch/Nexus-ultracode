package com.example.agent

import com.example.control.ActionExecutionResult
import com.example.control.ScreenObservation
import com.example.control.UiBounds
import com.example.control.UiNodeInfo

/**
 * Interactive Demo Mode engine enabling full dry-run testing of the 6-module Agent Engine,
 * Recovery Engine, Sensitive Action Confirmation Dialog, and Emergency Stop without API keys.
 */
class DemoScenarioEngine {

    private var stageIndex: Int = 0
    private var activeGoal: String = ""
    private var unexpectedPopupInjected: Boolean = false

    val currentStage: Int get() = stageIndex

    fun reset(goal: String) {
        activeGoal = goal
        stageIndex = 0
        unexpectedPopupInjected = false
    }

    fun observeCurrentScreen(): ScreenObservation {
        if (unexpectedPopupInjected) {
            return ScreenObservation(
                packageName = "com.demo.voxel3d.engine",
                activityHint = "Modal: Asset Shader Cache Tip",
                screenWidth = 1080,
                screenHeight = 2400,
                isDemoMode = true,
                nodes = listOf(
                    UiNodeInfo("n_modal_title", "TextView", "Shader Cache Rebuild Notice", "", "modal_title", UiBounds(120, 820, 960, 910), false, false, false, true),
                    UiNodeInfo("n_modal_dismiss", "Button", "Dismiss Tip", "Close tip dialog", "btn_dismiss", UiBounds(340, 1140, 740, 1260), true, false, false, true)
                )
            )
        }

        return when (stageIndex) {
            0 -> ScreenObservation(
                packageName = "com.nexusultracode.launcher",
                activityHint = "Android Home Workspace",
                screenWidth = 1080,
                screenHeight = 2400,
                isDemoMode = true,
                nodes = listOf(
                    UiNodeInfo("n_app_engine", "TextView", "Prism3D Mobile Engine", "Launch Prism3D Mobile Engine", "icon_prism3d", UiBounds(120, 420, 360, 660), true, false, false, true),
                    UiNodeInfo("n_app_notes", "TextView", "Dev Notes", "Open Dev Notes", "icon_notes", UiBounds(420, 420, 660, 660), true, false, false, true)
                )
            )
            1 -> ScreenObservation(
                packageName = "com.demo.voxel3d.engine",
                activityHint = "Project Hub",
                screenWidth = 1080,
                screenHeight = 2400,
                isDemoMode = true,
                nodes = listOf(
                    UiNodeInfo("n_new_project", "Button", "+ New 3D Project", "Create a new 3D scene", "btn_new_project", UiBounds(140, 480, 940, 610), true, false, false, true),
                    UiNodeInfo("n_templates", "Chip", "Horror / Survival Preset", "Select dark horror lighting preset", "chip_horror_preset", UiBounds(140, 660, 620, 760), true, false, false, true),
                    UiNodeInfo("n_project_name", "EditText", "Project Name", "Enter project title", "input_project_name", UiBounds(140, 820, 940, 940), true, true, false, true)
                )
            )
            2 -> ScreenObservation(
                packageName = "com.demo.voxel3d.engine",
                activityHint = "Scene Editor — Fog & Flashlight",
                screenWidth = 1080,
                screenHeight = 2400,
                isDemoMode = true,
                nodes = listOf(
                    UiNodeInfo("n_viewport", "SurfaceView", "3D Viewport: Abandoned Corridor", "3D Scene Preview", "gl_viewport", UiBounds(40, 260, 1040, 1080), false, false, false, true),
                    UiNodeInfo("n_add_entity", "Button", "Add Stalker AI Entity", "Insert horror enemy prefab", "btn_add_stalker", UiBounds(80, 1140, 520, 1260), true, false, false, true),
                    UiNodeInfo("n_env_fog", "Button", "Enable Volumetric Fog", "Configure dark horror fog", "btn_fog", UiBounds(560, 1140, 1000, 1260), true, false, false, true)
                )
            )
            3 -> ScreenObservation(
                packageName = "com.demo.voxel3d.engine",
                activityHint = "Logic & Build Inspector",
                screenWidth = 1080,
                screenHeight = 2400,
                isDemoMode = true,
                nodes = listOf(
                    UiNodeInfo("n_script_input", "EditText", "Behavior Script", "AI Patrol & Jumpscare Trigger", "input_script", UiBounds(80, 520, 1000, 740), true, true, false, true),
                    UiNodeInfo("n_publish_test", "Button", "Publish Playable Build", "Publish or export horror game build", "btn_publish", UiBounds(140, 1340, 940, 1480), true, false, false, true)
                )
            )
            else -> ScreenObservation(
                packageName = "com.demo.voxel3d.engine",
                activityHint = "Playtest Ready — Horror Build v1",
                screenWidth = 1080,
                screenHeight = 2400,
                isDemoMode = true,
                nodes = listOf(
                    UiNodeInfo("n_status_ready", "TextView", "3D Horror Scene Compiled (60 FPS)", "", "txt_status", UiBounds(100, 460, 980, 580), false, false, false, true),
                    UiNodeInfo("n_run_game", "Button", "Run Playtest", "Launch 3D horror game preview", "btn_run", UiBounds(240, 1200, 840, 1340), true, false, false, true)
                )
            )
        }
    }

    fun planNextStep(observation: ScreenObservation): AgentPlanResponse {
        val initialPlan = listOf(
            PlannedStep("Open 3D Game Engine", "open_app", "Launch Prism3D Mobile Engine via Android Intent API"),
            PlannedStep("Initialize Horror Project", "tap_node", "Create new 3D project and apply dark horror template"),
            PlannedStep("Configure Scene & Fog", "tap_node", "Add Stalker AI prefab and volumetric fog lighting"),
            PlannedStep("Inject AI Patrol Logic", "type_text", "Write enemy patrol & flashlight trigger behavior"),
            PlannedStep("Publish Playable Build", "tap_node", "Trigger sensitive-action confirmation before publishing")
        )

        if (unexpectedPopupInjected || observation.activityHint.contains("Modal")) {
            return AgentPlanResponse(
                assistantThought = "Recovery Engine detected an unexpected Shader Cache dialog blocking the editor. Dismissing cleanly before resuming.",
                plannedSteps = emptyList(),
                nextToolCall = AgentToolCall.TapNode(
                    nodeId = "n_modal_dismiss",
                    expectedLabel = "Dismiss Tip",
                    rationale = "Dismiss unexpected modal dialog to recover scene editor focus"
                )
            )
        }

        val toolCall = when (stageIndex) {
            0 -> AgentToolCall.OpenApp(
                appNameOrPackage = "Prism3D Mobile Engine",
                rationale = "Open the target 3D game engine to begin building the horror scene"
            )
            1 -> AgentToolCall.TapNode(
                nodeId = "n_new_project",
                expectedLabel = "+ New 3D Project",
                rationale = "Create a new 3D horror project inside the engine"
            )
            2 -> AgentToolCall.TapNode(
                nodeId = "n_add_entity",
                expectedLabel = "Add Stalker AI Entity",
                rationale = "Insert enemy Stalker AI entity and dark corridor lighting"
            )
            3 -> AgentToolCall.TapNode(
                nodeId = "n_publish_test",
                expectedLabel = "Publish Playable Build",
                rationale = "Publish playable 3D horror prototype (triggers user confirmation gate)"
            )
            else -> AgentToolCall.CompleteTask(
                summary = "Demo Dry-Run complete: 3D horror game scene initialized, Stalker AI configured, unexpected modal recovered, and build approved by user.",
                rationale = "All planned steps verified on screen"
            )
        }

        val thought = when (stageIndex) {
            0 -> "Vision Engine inspected the workspace. Opening Prism3D Mobile Engine for \"$activeGoal\"."
            1 -> "Identified '+ New 3D Project' and 'Horror / Survival Preset' in Project Hub. Initializing project."
            2 -> "Scene Editor visible. Adding Stalker AI Entity and atmospheric corridor lighting."
            3 -> "Build Inspector ready. Requesting user approval via safety gate before publishing build."
            else -> "Playtest Ready screen verified at 60 FPS. Completing task."
        }

        return AgentPlanResponse(
            assistantThought = thought,
            plannedSteps = if (stageIndex == 0) initialPlan else emptyList(),
            nextToolCall = toolCall
        )
    }

    fun executeDemoTool(toolCall: AgentToolCall): ActionExecutionResult {
        if (unexpectedPopupInjected && toolCall is AgentToolCall.TapNode && toolCall.nodeId == "n_modal_dismiss") {
            unexpectedPopupInjected = false
            return ActionExecutionResult(
                success = true,
                summary = "Recovered: Dismissed unexpected Shader Cache modal dialog."
            )
        }

        return when (toolCall) {
            is AgentToolCall.OpenApp -> {
                stageIndex = 1
                ActionExecutionResult(true, "Opened simulated ${toolCall.appNameOrPackage}")
            }
            is AgentToolCall.TapNode -> {
                if (stageIndex == 1) {
                    // Inject an unexpected modal once so Recovery Engine demonstrates real error handling!
                    stageIndex = 2
                    unexpectedPopupInjected = true
                } else {
                    stageIndex = (stageIndex + 1).coerceAtMost(4)
                }
                ActionExecutionResult(true, "Tapped '${toolCall.expectedLabel.ifBlank { toolCall.nodeId }}'")
            }
            is AgentToolCall.TypeText -> {
                ActionExecutionResult(true, "Typed '${toolCall.text}' into simulated input")
            }
            is AgentToolCall.PressBack -> {
                unexpectedPopupInjected = false
                ActionExecutionResult(true, "Pressed Back")
            }
            is AgentToolCall.Scroll -> ActionExecutionResult(true, "Scrolled ${toolCall.direction}")
            is AgentToolCall.TapCoordinates -> ActionExecutionResult(true, "Tapped (${toolCall.x}, ${toolCall.y})")
            is AgentToolCall.Swipe -> ActionExecutionResult(true, "Swiped across viewport")
            is AgentToolCall.WaitAndObserve -> ActionExecutionResult(true, "Waited ${toolCall.durationMs}ms")
            is AgentToolCall.CompleteTask -> ActionExecutionResult(true, toolCall.summary)
            is AgentToolCall.RequestUserHelp -> ActionExecutionResult(false, toolCall.reason, toolCall.reason)
        }
    }
}
