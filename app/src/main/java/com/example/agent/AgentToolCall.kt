package com.example.agent

import com.example.ai.JsonUtil
import com.example.ai.optInt
import com.example.ai.optList
import com.example.ai.optLong
import com.example.ai.optMap
import com.example.ai.optString

sealed interface AgentToolCall {
    val toolName: String
    val rationale: String

    data class TapNode(
        val nodeId: String,
        val expectedLabel: String,
        override val rationale: String
    ) : AgentToolCall {
        override val toolName: String = "tap_node"
    }

    data class TapCoordinates(
        val x: Int,
        val y: Int,
        override val rationale: String
    ) : AgentToolCall {
        override val toolName: String = "tap_coordinates"
    }

    data class Scroll(
        val direction: ScrollDirection,
        override val rationale: String
    ) : AgentToolCall {
        override val toolName: String = "scroll"
    }

    data class Swipe(
        val startX: Int,
        val startY: Int,
        val endX: Int,
        val endY: Int,
        val durationMs: Long = 320L,
        override val rationale: String
    ) : AgentToolCall {
        override val toolName: String = "swipe"
    }

    data class TypeText(
        val nodeId: String?,
        val text: String,
        val expectedLabel: String = "",
        override val rationale: String
    ) : AgentToolCall {
        override val toolName: String = "type_text"
    }

    data class PressBack(
        override val rationale: String
    ) : AgentToolCall {
        override val toolName: String = "press_back"
    }

    data class OpenApp(
        val appNameOrPackage: String,
        override val rationale: String
    ) : AgentToolCall {
        override val toolName: String = "open_app"
    }

    data class WaitAndObserve(
        val durationMs: Long = 800L,
        override val rationale: String
    ) : AgentToolCall {
        override val toolName: String = "wait_and_observe"
    }

    data class CompleteTask(
        val summary: String,
        override val rationale: String
    ) : AgentToolCall {
        override val toolName: String = "complete_task"
    }

    data class RequestUserHelp(
        val reason: String,
        override val rationale: String
    ) : AgentToolCall {
        override val toolName: String = "request_user_help"
    }
}

enum class ScrollDirection { UP, DOWN, LEFT, RIGHT }

data class PlannedStep(
    val title: String,
    val toolHint: String,
    val detail: String
)

data class AgentPlanResponse(
    val assistantThought: String,
    val plannedSteps: List<PlannedStep>,
    val nextToolCall: AgentToolCall
)

object ToolCallParser {

    fun parsePlanResponse(rawOutput: String): Result<AgentPlanResponse> = runCatching {
        val cleaned = extractJsonObject(rawOutput)
        val root = JsonUtil.parseObject(cleaned)
        val thought = root.optString("thought").ifBlank {
            root.optString("reasoning", "Analyzing visible screen.")
        }
        val stepsList = root.optList("plan_steps").orEmpty()
        val steps = stepsList.mapIndexedNotNull { i, item ->
            @Suppress("UNCHECKED_CAST")
            val obj = item as? Map<String, Any?> ?: return@mapIndexedNotNull null
            PlannedStep(
                title = obj.optString("title", "Step ${i + 1}"),
                toolHint = obj.optString("tool", "observe"),
                detail = obj.optString("detail", "")
            )
        }
        val toolMap = root.optMap("tool_call")
            ?: throw IllegalArgumentException("Missing structured 'tool_call' object in model output.")
        val toolCall = parseToolCall(toolMap)
        AgentPlanResponse(
            assistantThought = thought,
            plannedSteps = steps,
            nextToolCall = toolCall
        )
    }

    fun parseToolCall(obj: Map<String, Any?>): AgentToolCall {
        val tool = obj.optString("tool", "").trim().lowercase()
        val args = obj.optMap("args") ?: obj
        val rationale = obj.optString("rationale").ifBlank {
            args.optString("rationale", "Executing next step")
        }
        return when (tool) {
            "tap_node" -> AgentToolCall.TapNode(
                nodeId = args.optString("node_id", "").ifBlank {
                    throw IllegalArgumentException("tap_node requires node_id")
                },
                expectedLabel = args.optString("expected_label", ""),
                rationale = rationale
            )
            "tap_coordinates" -> AgentToolCall.TapCoordinates(
                x = args.optInt("x", -1),
                y = args.optInt("y", -1),
                rationale = rationale
            )
            "scroll" -> {
                val dir = when (args.optString("direction", "DOWN").uppercase()) {
                    "UP" -> ScrollDirection.UP
                    "LEFT" -> ScrollDirection.LEFT
                    "RIGHT" -> ScrollDirection.RIGHT
                    else -> ScrollDirection.DOWN
                }
                AgentToolCall.Scroll(direction = dir, rationale = rationale)
            }
            "swipe" -> AgentToolCall.Swipe(
                startX = args.optInt("start_x", -1),
                startY = args.optInt("start_y", -1),
                endX = args.optInt("end_x", -1),
                endY = args.optInt("end_y", -1),
                durationMs = args.optLong("duration_ms", 320L).coerceIn(100L, 2000L),
                rationale = rationale
            )
            "type_text" -> AgentToolCall.TypeText(
                nodeId = args.optString("node_id", "").ifBlank { null },
                text = args.optString("text", ""),
                expectedLabel = args.optString("expected_label", ""),
                rationale = rationale
            )
            "press_back" -> AgentToolCall.PressBack(rationale = rationale)
            "open_app" -> AgentToolCall.OpenApp(
                appNameOrPackage = args.optString("app").ifBlank { args.optString("package_name") }
                    .ifBlank { throw IllegalArgumentException("open_app requires app") },
                rationale = rationale
            )
            "wait_and_observe" -> AgentToolCall.WaitAndObserve(
                durationMs = args.optLong("duration_ms", 800L).coerceIn(200L, 4000L),
                rationale = rationale
            )
            "complete_task" -> AgentToolCall.CompleteTask(
                summary = args.optString("summary", "Task completed."),
                rationale = rationale
            )
            "request_user_help" -> AgentToolCall.RequestUserHelp(
                reason = args.optString("reason", "Manual intervention needed."),
                rationale = rationale
            )
            else -> throw IllegalArgumentException("Unsupported structured tool: '$tool'")
        }
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val fenceStripped = trimmed
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = fenceStripped.indexOf('{')
        val end = fenceStripped.lastIndexOf('}')
        if (start == -1 || end <= start) {
            throw IllegalArgumentException("Model response did not contain a valid JSON object.")
        }
        return fenceStripped.substring(start, end + 1)
    }
}
