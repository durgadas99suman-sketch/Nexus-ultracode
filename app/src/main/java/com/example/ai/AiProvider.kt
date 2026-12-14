package com.example.ai

import kotlinx.coroutines.flow.Flow
import okhttp3.OkHttpClient

interface AiProvider {
    val providerType: AiProviderType

    suspend fun testConnection(config: ProviderConfig, apiKey: String): ConnectionTestResult

    fun streamChat(
        config: ProviderConfig,
        apiKey: String,
        messages: List<AiChatMessage>
    ): Flow<AiStreamEvent>

    suspend fun complete(
        config: ProviderConfig,
        apiKey: String,
        messages: List<AiChatMessage>,
        jsonMode: Boolean = false
    ): String
}

/**
 * Extensible provider registry allowing additional AI backends to be plugged in
 * without modifying callers.
 */
class AiProviderRegistry(
    providers: List<AiProvider>
) {
    private val map = providers.associateBy { it.providerType }.toMutableMap()

    fun get(type: AiProviderType): AiProvider =
        map[type] ?: error("No AI provider registered for $type")

    fun register(provider: AiProvider) {
        map[provider.providerType] = provider
    }

    fun availableProviders(): List<AiProviderType> = map.keys.toList()

    companion object {
        fun createDefault(client: OkHttpClient): AiProviderRegistry = AiProviderRegistry(
            listOf(
                GeminiProvider(client),
                OpenAiCompatibleProvider(AiProviderType.GROQ, client),
                OpenAiCompatibleProvider(AiProviderType.OPENAI, client),
                OpenAiCompatibleProvider(AiProviderType.OPENAI_COMPATIBLE, client)
            )
        )
    }
}
