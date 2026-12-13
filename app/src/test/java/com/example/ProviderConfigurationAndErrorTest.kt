package com.example

import com.example.ai.AiChatMessage
import com.example.ai.AiErrorFormatter
import com.example.ai.AiProvider
import com.example.ai.AiProviderRegistry
import com.example.ai.AiProviderType
import com.example.ai.AiStreamEvent
import com.example.ai.ConnectionTestResult
import com.example.ai.GeminiProvider
import com.example.ai.OpenAiCompatibleProvider
import com.example.ai.ProviderConfig
import com.example.ai.optMap
import com.example.ai.optString
import com.example.security.InMemoryKeyVault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderConfigurationAndErrorTest {

    @Test
    fun `AiProviderRegistry includes all 4 required providers and supports custom registration`() {
        val registry = AiProviderRegistry.createDefault(OkHttpClient())
        val available = registry.availableProviders()
        assertTrue(available.contains(AiProviderType.GEMINI))
        assertTrue(available.contains(AiProviderType.GROQ))
        assertTrue(available.contains(AiProviderType.OPENAI))
        assertTrue(available.contains(AiProviderType.OPENAI_COMPATIBLE))

        val customStub = object : AiProvider {
            override val providerType = AiProviderType.OPENAI_COMPATIBLE
            override suspend fun testConnection(config: ProviderConfig, apiKey: String) =
                ConnectionTestResult(true, 10, "ok")
            override fun streamChat(config: ProviderConfig, apiKey: String, messages: List<AiChatMessage>): Flow<AiStreamEvent> = emptyFlow()
            override suspend fun complete(config: ProviderConfig, apiKey: String, messages: List<AiChatMessage>, jsonMode: Boolean) = "ok"
        }
        registry.register(customStub)
        assertEquals(customStub, registry.get(AiProviderType.OPENAI_COMPATIBLE))
    }

    @Test
    fun `OpenAiCompatibleProvider formats chat payload and extracts SSE deltas`() {
        val provider = OpenAiCompatibleProvider(AiProviderType.GROQ, OkHttpClient())
        val config = ProviderConfig(AiProviderType.GROQ, model = "llama-3.3-70b-versatile")
        val payload = provider.buildChatPayload(
            config = config,
            messages = listOf(AiChatMessage(AiChatMessage.Role.USER, "Hello")),
            stream = true,
            jsonMode = false
        )
        assertEquals("llama-3.3-70b-versatile", payload.optString("model"))
        assertEquals(true, payload["stream"])

        val delta = OpenAiCompatibleProvider.extractStreamDelta(
            """{"choices":[{"delta":{"content":"Nexus"}}]}"""
        )
        assertEquals("Nexus", delta)
    }

    @Test
    fun `GeminiProvider builds systemInstruction and extracts candidate text`() {
        val provider = GeminiProvider(OkHttpClient())
        val payload = provider.buildGeminiPayload(
            messages = listOf(
                AiChatMessage(AiChatMessage.Role.SYSTEM, "Be precise"),
                AiChatMessage(AiChatMessage.Role.USER, "Observe screen", screenshotBase64Jpeg = "AAAA")
            ),
            jsonMode = true
        )
        assertTrue(payload.containsKey("systemInstruction"))
        assertEquals("application/json", payload.optMap("generationConfig")?.optString("responseMimeType"))

        val parsed = GeminiProvider.extractGeminiText(
            """{"candidates":[{"content":{"parts":[{"text":"{\"tool\":\"press_back\"}"}]}}]}"""
        )
        assertTrue(parsed.contains("press_back"))
    }

    @Test
    fun `AiErrorFormatter provides clear actionable messages for 401, 404, 429, and 500`() {
        assertTrue(AiErrorFormatter.formatHttpError("Groq", 401, "Invalid API Key").contains("401"))
        assertTrue(AiErrorFormatter.formatHttpError("OpenAI", 404, "model_not_found").contains("404"))
        assertTrue(AiErrorFormatter.formatHttpError("Gemini", 429, "Quota exceeded").contains("429"))
        assertTrue(AiErrorFormatter.formatHttpError("Custom", 503, null).contains("503"))
    }

    @Test
    fun `empty API key fails connection test gracefully with clear error`() = runBlocking {
        val provider = OpenAiCompatibleProvider(AiProviderType.OPENAI, OkHttpClient())
        val result = provider.testConnection(ProviderConfig(AiProviderType.OPENAI), "")
        assertFalse(result.success)
        assertTrue(result.message.contains("API key", ignoreCase = true))
    }

    @Test
    fun `InMemoryKeyVault stores, masks, and deletes credentials securely`() {
        val vault = InMemoryKeyVault()
        vault.saveApiKey(AiProviderType.GROQ, "gsk_1234567890abcdef")
        assertTrue(vault.hasApiKey(AiProviderType.GROQ))
        assertEquals("gsk_••••cdef", vault.getMaskedKey(AiProviderType.GROQ))

        vault.deleteApiKey(AiProviderType.GROQ)
        assertFalse(vault.hasApiKey(AiProviderType.GROQ))
        assertNull(vault.getApiKey(AiProviderType.GROQ))
    }
}
