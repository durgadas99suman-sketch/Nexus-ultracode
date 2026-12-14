package com.example.ai

enum class AiProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val supportsVision: Boolean,
    val description: String
) {
    GEMINI(
        displayName = "Google Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        supportsVision = true,
        description = "Native multimodal reasoning for UI trees + screenshots."
    ),
    GROQ(
        displayName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        supportsVision = false,
        description = "Ultra-low-latency inference over OpenAI-compatible SSE."
    ),
    OPENAI(
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        supportsVision = true,
        description = "Structured planning and multimodal UI inspection."
    ),
    OPENAI_COMPATIBLE(
        displayName = "OpenAI-Compatible",
        defaultBaseUrl = "http://localhost:11434/v1",
        defaultModel = "qwen2.5:14b",
        supportsVision = false,
        description = "Custom local or self-hosted OpenAI-compatible gateway."
    )
}

object ProviderModelCatalog {
    fun modelsFor(provider: AiProviderType): List<String> = when (provider) {
        AiProviderType.GEMINI -> listOf(
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            "gemini-2.0-flash"
        )
        AiProviderType.GROQ -> listOf(
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant",
            "meta-llama/llama-4-scout-17b-16e-instruct"
        )
        AiProviderType.OPENAI -> listOf(
            "gpt-4o-mini",
            "gpt-4o",
            "gpt-4.1-mini"
        )
        AiProviderType.OPENAI_COMPATIBLE -> listOf(
            "qwen2.5:14b",
            "llama3.2:latest",
            "deepseek-chat"
        )
    }
}

data class ProviderConfig(
    val provider: AiProviderType,
    val baseUrl: String = provider.defaultBaseUrl,
    val model: String = provider.defaultModel,
    val streamingEnabled: Boolean = true,
    val hasApiKey: Boolean = false,
    val maskedKey: String? = null
)

data class AiChatMessage(
    val role: Role,
    val content: String,
    val screenshotBase64Jpeg: String? = null
) {
    enum class Role { SYSTEM, USER, ASSISTANT }
}

sealed interface AiStreamEvent {
    data class Delta(val chunk: String) : AiStreamEvent
    data class Completed(val fullText: String) : AiStreamEvent
    data class Error(val message: String, val code: Int? = null) : AiStreamEvent
}

data class ConnectionTestResult(
    val success: Boolean,
    val latencyMs: Long,
    val message: String,
    val httpCode: Int? = null
)

class AiProviderException(
    override val message: String,
    val httpCode: Int? = null,
    cause: Throwable? = null
) : Exception(message, cause)

object AiErrorFormatter {
    fun formatHttpError(providerName: String, code: Int, bodySnippet: String?): String {
        val detail = bodySnippet?.take(180)?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
        return when (code) {
            400 -> "$providerName rejected the request (400 Bad Request). Check model name or payload$detail."
            401 -> "$providerName authentication failed (401 Unauthorized). Verify your API key$detail."
            403 -> "$providerName denied access (403 Forbidden). Check API key permissions or billing$detail."
            404 -> "$providerName endpoint or model not found (404). Verify Base URL and Model ID$detail."
            429 -> "$providerName rate limit exceeded (429). Wait briefly or switch model$detail."
            in 500..599 -> "$providerName server error ($code). Try again shortly$detail."
            else -> "$providerName returned HTTP $code$detail."
        }
    }
}
