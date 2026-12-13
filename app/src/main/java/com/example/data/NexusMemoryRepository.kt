package com.example.data

import com.example.ai.AiProviderType
import com.example.ai.ProviderConfig
import com.example.security.KeyVault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NexusMemoryRepository(
    private val dao: NexusDao,
    private val keyVault: KeyVault
) {
    val chatMessages: Flow<List<ChatMessageEntity>> = dao.observeChatMessages()
    val tasks: Flow<List<AgentTaskEntity>> = dao.observeTasks()
    val steps: Flow<List<TaskStepEntity>> = dao.observeAllSteps()
    val actionLogs: Flow<List<ActionLogEntity>> = dao.observeActionLogs()
    val learnedPatterns: Flow<List<LearnedPatternEntity>> = dao.observeLearnedPatterns()

    fun observeProviderConfigs(): Flow<Map<AiProviderType, ProviderConfig>> =
        dao.observeProviderConfigs().map { savedList ->
            val byKey = savedList.associateBy { it.providerKey }
            AiProviderType.entries.associateWith { type ->
                val saved = byKey[type.name]
                ProviderConfig(
                    provider = type,
                    baseUrl = saved?.baseUrl ?: type.defaultBaseUrl,
                    model = saved?.model ?: type.defaultModel,
                    streamingEnabled = saved?.streamingEnabled ?: true,
                    hasApiKey = keyVault.hasApiKey(type),
                    maskedKey = keyVault.getMaskedKey(type)
                )
            }
        }

    fun observeProviderTestDiagnostics(): Flow<Map<AiProviderType, Pair<Boolean?, String?>>> =
        dao.observeProviderConfigs().map { list ->
            list.mapNotNull { entity ->
                val type = AiProviderType.entries.firstOrNull { it.name == entity.providerKey }
                    ?: return@mapNotNull null
                type to (entity.lastTestSuccess to entity.lastTestMessage)
            }.toMap()
        }

    suspend fun getProviderConfig(type: AiProviderType): ProviderConfig {
        val saved = dao.getProviderConfig(type.name)
        return ProviderConfig(
            provider = type,
            baseUrl = saved?.baseUrl ?: type.defaultBaseUrl,
            model = saved?.model ?: type.defaultModel,
            streamingEnabled = saved?.streamingEnabled ?: true,
            hasApiKey = keyVault.hasApiKey(type),
            maskedKey = keyVault.getMaskedKey(type)
        )
    }

    suspend fun saveProviderSettings(
        type: AiProviderType,
        baseUrl: String,
        model: String,
        streamingEnabled: Boolean,
        newApiKey: String? = null
    ) {
        if (newApiKey != null) {
            keyVault.saveApiKey(type, newApiKey)
        }
        val existing = dao.getProviderConfig(type.name)
        dao.upsertProviderConfig(
            ProviderConfigEntity(
                providerKey = type.name,
                baseUrl = baseUrl.trim().ifEmpty { type.defaultBaseUrl },
                model = model.trim().ifEmpty { type.defaultModel },
                streamingEnabled = streamingEnabled,
                lastTestMessage = existing?.lastTestMessage,
                lastTestSuccess = existing?.lastTestSuccess,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordConnectionTest(type: AiProviderType, success: Boolean, message: String) {
        val existing = dao.getProviderConfig(type.name)
        dao.upsertProviderConfig(
            ProviderConfigEntity(
                providerKey = type.name,
                baseUrl = existing?.baseUrl ?: type.defaultBaseUrl,
                model = existing?.model ?: type.defaultModel,
                streamingEnabled = existing?.streamingEnabled ?: true,
                lastTestMessage = message,
                lastTestSuccess = success,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun getApiKey(type: AiProviderType): String = keyVault.getApiKey(type).orEmpty()

    fun deleteApiKey(type: AiProviderType) = keyVault.deleteApiKey(type)

    fun clearAllApiKeys() = keyVault.clearAllKeys()

    suspend fun addChatMessage(message: ChatMessageEntity): Long = dao.insertChatMessage(message)

    suspend fun updateChatMessage(id: Long, content: String, toolSummary: String?, isError: Boolean) =
        dao.updateChatMessage(id, content, toolSummary, isError)

    suspend fun clearChatHistory() = dao.clearChatMessages()

    suspend fun createTask(task: AgentTaskEntity): Long = dao.insertTask(task)

    suspend fun updateTaskStatus(taskId: Long, status: String) =
        dao.updateTaskStatus(taskId, status)

    suspend fun addStep(step: TaskStepEntity): Long = dao.insertStep(step)

    suspend fun updateStepStatus(stepId: Long, status: String, note: String? = null) =
        dao.updateStepStatus(stepId, status, note)

    suspend fun logAction(log: ActionLogEntity): Long = dao.insertActionLog(log)

    suspend fun clearLogs() = dao.clearActionLogs()

    suspend fun rememberUiPattern(
        packageName: String,
        screenSignature: String,
        elementLabel: String,
        recommendedTool: String
    ) {
        val existing = dao.findExactPattern(packageName, elementLabel)
        if (existing != null) {
            dao.insertOrUpdatePattern(
                existing.copy(
                    screenSignature = screenSignature,
                    recommendedTool = recommendedTool,
                    successCount = existing.successCount + 1,
                    lastUsedMillis = System.currentTimeMillis()
                )
            )
        } else {
            dao.insertOrUpdatePattern(
                LearnedPatternEntity(
                    packageName = packageName,
                    screenSignature = screenSignature,
                    elementLabel = elementLabel,
                    recommendedTool = recommendedTool
                )
            )
        }
    }

    suspend fun getHintsForPackage(packageName: String): List<LearnedPatternEntity> =
        dao.findPatternsForPackage(packageName)

    suspend fun clearAllMemory() {
        dao.clearLearnedPatterns()
        dao.clearActionLogs()
        dao.clearSteps()
        dao.clearTasks()
    }
}
