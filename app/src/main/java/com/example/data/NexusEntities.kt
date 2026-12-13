package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String,
    val content: String,
    val toolCallSummary: String? = null,
    val providerName: String? = null,
    val modelName: String? = null,
    val isError: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "agent_tasks")
data class AgentTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalPrompt: String,
    val status: String, // PLANNED, RUNNING, PAUSED, COMPLETED, FAILED, EMERGENCY_STOPPED
    val isDemoRun: Boolean = false,
    val providerName: String = "Demo",
    val modelName: String = "Demo Dry-Run",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "task_steps")
data class TaskStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val stepIndex: Int,
    val title: String,
    val toolName: String,
    val detail: String,
    val status: String, // PLANNED, IN_PROGRESS, COMPLETED, FAILED, RECOVERED, SKIPPED
    val verificationNote: String? = null,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "action_logs")
data class ActionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long?,
    val phase: String, // VISION, PLAN, ACTION, VERIFY, RECOVERY, SAFETY, E_STOP
    val toolName: String,
    val targetDescription: String,
    val outcome: String, // SUCCESS, BLOCKED, CONFIRMED, FAILED, CANCELLED
    val details: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "learned_patterns")
data class LearnedPatternEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val screenSignature: String,
    val elementLabel: String,
    val recommendedTool: String,
    val successCount: Int = 1,
    val lastUsedMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "provider_configs")
data class ProviderConfigEntity(
    @PrimaryKey val providerKey: String,
    val baseUrl: String,
    val model: String,
    val streamingEnabled: Boolean = true,
    val lastTestMessage: String? = null,
    val lastTestSuccess: Boolean? = null,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
