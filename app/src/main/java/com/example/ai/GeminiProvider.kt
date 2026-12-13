package com.example.ai

import com.example.security.EmergencyStopController
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Direct BYOK Google Gemini REST & SSE streaming client.
 */
class GeminiProvider(
    private val client: OkHttpClient
) : AiProvider {

    override val providerType: AiProviderType = AiProviderType.GEMINI
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun testConnection(config: ProviderConfig, apiKey: String): ConnectionTestResult =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) {
                return@withContext ConnectionTestResult(
                    success = false,
                    latencyMs = 0,
                    message = "Missing Gemini API key."
                )
            }
            val start = System.currentTimeMillis()
            val url = "${config.baseUrl.trimEnd('/')}/models/${config.model}?key=${apiKey.trim()}"
            val call = client.newCall(Request.Builder().url(url).get().build())
            EmergencyStopController.registerCall(call)
            try {
                call.execute().use { response ->
                    val elapsed = System.currentTimeMillis() - start
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        ConnectionTestResult(
                            success = true,
                            latencyMs = elapsed,
                            message = "Google Gemini connected (${elapsed}ms). Verified model: ${config.model}.",
                            httpCode = response.code
                        )
                    } else {
                        ConnectionTestResult(
                            success = false,
                            latencyMs = elapsed,
                            message = AiErrorFormatter.formatHttpError(
                                providerType.displayName,
                                response.code,
                                OpenAiCompatibleProvider.extractApiError(body)
                            ),
                            httpCode = response.code
                        )
                    }
                }
            } catch (e: IOException) {
                ConnectionTestResult(
                    success = false,
                    latencyMs = System.currentTimeMillis() - start,
                    message = "Network error reaching Gemini API: ${e.message ?: "Connection failed"}"
                )
            } finally {
                EmergencyStopController.unregisterCall(call)
            }
        }

    override fun streamChat(
        config: ProviderConfig,
        apiKey: String,
        messages: List<AiChatMessage>
    ): Flow<AiStreamEvent> = callbackFlow {
        if (EmergencyStopController.isStopped) {
            trySend(AiStreamEvent.Error("Emergency Stop is active. Reset before sending requests."))
            close()
            return@callbackFlow
        }
        if (apiKey.isBlank()) {
            trySend(AiStreamEvent.Error("Missing Google Gemini API key."))
            close()
            return@callbackFlow
        }

        val action = if (config.streamingEnabled) "streamGenerateContent?alt=sse&key=" else "generateContent?key="
        val url = "${config.baseUrl.trimEnd('/')}/models/${config.model}:$action${apiKey.trim()}"
        val payload = JsonUtil.toJson(buildGeminiPayload(messages, jsonMode = false))

        val request = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        val call = client.newCall(request)
        EmergencyStopController.registerCall(call)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string().orEmpty()
                    trySend(
                        AiStreamEvent.Error(
                            AiErrorFormatter.formatHttpError(
                                providerType.displayName,
                                response.code,
                                OpenAiCompatibleProvider.extractApiError(errBody)
                            ),
                            response.code
                        )
                    )
                    close()
                    return@callbackFlow
                }

                if (!config.streamingEnabled) {
                    val body = response.body?.string().orEmpty()
                    val text = extractGeminiText(body)
                    trySend(AiStreamEvent.Delta(text))
                    trySend(AiStreamEvent.Completed(text))
                    close()
                    return@callbackFlow
                }

                val source = response.body?.source()
                if (source == null) {
                    trySend(AiStreamEvent.Error("Empty stream returned from Gemini."))
                    close()
                    return@callbackFlow
                }

                val accumulated = StringBuilder()
                while (!source.exhausted() && !EmergencyStopController.isStopped) {
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    val chunk = extractGeminiText(data)
                    if (chunk.isNotEmpty()) {
                        accumulated.append(chunk)
                        trySend(AiStreamEvent.Delta(chunk))
                    }
                }
                if (EmergencyStopController.isStopped) {
                    trySend(AiStreamEvent.Error("Gemini stream cancelled by Emergency Stop."))
                } else {
                    trySend(AiStreamEvent.Completed(accumulated.toString()))
                }
            }
        } catch (e: IOException) {
            val msg = if (EmergencyStopController.isStopped) {
                "Request cancelled by Emergency Stop."
            } else {
                "Gemini request failed: ${e.message ?: "Network error"}"
            }
            trySend(AiStreamEvent.Error(msg))
        } finally {
            EmergencyStopController.unregisterCall(call)
            close()
        }
        awaitClose { call.cancel() }
    }.flowOn(Dispatchers.IO)

    override suspend fun complete(
        config: ProviderConfig,
        apiKey: String,
        messages: List<AiChatMessage>,
        jsonMode: Boolean
    ): String = withContext(Dispatchers.IO) {
        if (EmergencyStopController.isStopped) {
            throw AiProviderException("Emergency Stop is active.")
        }
        if (apiKey.isBlank()) {
            throw AiProviderException("Missing Google Gemini API key.")
        }
        val url = "${config.baseUrl.trimEnd('/')}/models/${config.model}:generateContent?key=${apiKey.trim()}"
        val payload = JsonUtil.toJson(buildGeminiPayload(messages, jsonMode = jsonMode))
        val request = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        val call = client.newCall(request)
        EmergencyStopController.registerCall(call)
        try {
            call.execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw AiProviderException(
                        AiErrorFormatter.formatHttpError(
                            providerType.displayName,
                            response.code,
                            OpenAiCompatibleProvider.extractApiError(body)
                        ),
                        response.code
                    )
                }
                extractGeminiText(body)
            }
        } catch (e: IOException) {
            throw AiProviderException("Gemini network error: ${e.message ?: "Connection failed"}", cause = e)
        } finally {
            EmergencyStopController.unregisterCall(call)
        }
    }

    internal fun buildGeminiPayload(messages: List<AiChatMessage>, jsonMode: Boolean): Map<String, Any?> {
        val systemTexts = messages.filter { it.role == AiChatMessage.Role.SYSTEM }
            .joinToString("\n\n") { it.content }

        val contents = messages.filter { it.role != AiChatMessage.Role.SYSTEM }.map { msg ->
            val parts = buildList {
                add(mapOf("text" to msg.content))
                if (msg.screenshotBase64Jpeg != null) {
                    add(
                        mapOf(
                            "inlineData" to mapOf(
                                "mimeType" to "image/jpeg",
                                "data" to msg.screenshotBase64Jpeg
                            )
                        )
                    )
                }
            }
            mapOf(
                "role" to if (msg.role == AiChatMessage.Role.ASSISTANT) "model" else "user",
                "parts" to parts
            )
        }

        val genConfig = buildMap<String, Any?> {
            put("temperature", 0.2)
            if (jsonMode) {
                put("responseMimeType", "application/json")
            }
        }

        return buildMap {
            if (systemTexts.isNotBlank()) {
                put("systemInstruction", mapOf("parts" to listOf(mapOf("text" to systemTexts))))
            }
            put("contents", contents)
            put("generationConfig", genConfig)
        }
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        internal fun extractGeminiText(jsonBody: String): String = runCatching {
            val root = JsonUtil.parseObject(jsonBody)
            val candidates = root.optList("candidates") ?: return ""
            val first = candidates.firstOrNull() as? Map<String, Any?> ?: return ""
            val content = first.optMap("content") ?: return ""
            val parts = content.optList("parts") ?: return ""
            buildString {
                parts.forEach { p ->
                    val partMap = p as? Map<String, Any?> ?: return@forEach
                    append(partMap.optString("text", ""))
                }
            }
        }.getOrDefault("")
    }
}
