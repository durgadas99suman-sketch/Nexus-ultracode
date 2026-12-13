package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NexusDao {

    @Query("SELECT * FROM chat_messages ORDER BY timestampMillis ASC, id ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessageEntity): Long

    @Query("UPDATE chat_messages SET content = :content, toolCallSummary = :toolSummary, isError = :isError WHERE id = :id")
    suspend fun updateChatMessage(id: Long, content: String, toolSummary: String?, isError: Boolean)

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatMessages()

    @Query("SELECT * FROM agent_tasks ORDER BY createdAtMillis DESC, id DESC")
    fun observeTasks(): Flow<List<AgentTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: AgentTaskEntity): Long

    @Query("UPDATE agent_tasks SET status = :status, updatedAtMillis = :updatedAt WHERE id = :taskId")
    suspend fun updateTaskStatus(taskId: Long, status: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM task_steps ORDER BY taskId DESC, stepIndex ASC, id ASC")
    fun observeAllSteps(): Flow<List<TaskStepEntity>>

    @Query("SELECT * FROM task_steps WHERE taskId = :taskId ORDER BY stepIndex ASC, id ASC")
    fun observeStepsForTask(taskId: Long): Flow<List<TaskStepEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStep(step: TaskStepEntity): Long

    @Query("UPDATE task_steps SET status = :status, verificationNote = :note, updatedAtMillis = :updatedAt WHERE id = :stepId")
    suspend fun updateStepStatus(
        stepId: Long,
        status: String,
        note: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("SELECT * FROM action_logs ORDER BY timestampMillis DESC, id DESC LIMIT 120")
    fun observeActionLogs(): Flow<List<ActionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActionLog(log: ActionLogEntity): Long

    @Query("DELETE FROM action_logs")
    suspend fun clearActionLogs()

    @Query("SELECT * FROM learned_patterns ORDER BY successCount DESC, lastUsedMillis DESC LIMIT 60")
    fun observeLearnedPatterns(): Flow<List<LearnedPatternEntity>>

    @Query("SELECT * FROM learned_patterns WHERE packageName = :packageName ORDER BY successCount DESC LIMIT 10")
    suspend fun findPatternsForPackage(packageName: String): List<LearnedPatternEntity>

    @Query("SELECT * FROM learned_patterns WHERE packageName = :packageName AND elementLabel = :label LIMIT 1")
    suspend fun findExactPattern(packageName: String, label: String): LearnedPatternEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdatePattern(pattern: LearnedPatternEntity)

    @Query("DELETE FROM learned_patterns")
    suspend fun clearLearnedPatterns()

    @Query("DELETE FROM agent_tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM task_steps")
    suspend fun clearSteps()

    @Query("SELECT * FROM provider_configs")
    fun observeProviderConfigs(): Flow<List<ProviderConfigEntity>>

    @Query("SELECT * FROM provider_configs WHERE providerKey = :providerKey LIMIT 1")
    suspend fun getProviderConfig(providerKey: String): ProviderConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProviderConfig(config: ProviderConfigEntity)
}
