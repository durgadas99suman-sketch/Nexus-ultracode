package com.example.ai

import com.example.security.EmergencyStopController
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Supports OpenAI, Groq, and any OpenAI-compatible REST + SSE endpoint.
 */
class OpenAiCompatibleProvider(
    override val providerType: AiProviderType,
    private val client: OkHttpClient
) : AiProvider {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun testConnection(config: ProviderConfig, apiKey: String): ConnectionTestResult =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank() && providerType != AiProviderType.OPENAI_COMPATIBLE) {
                return@withContext ConnectionTestResult(
                    success = false,
                    latencyMs = 0,
                    message = "API key is empty. Enter a valid ${providerType.displayName} API key."
                )
            }
            val start = System.currentTimeMillis()
            val url = "${config.baseUrl.trimEnd('/')}/models"
            val requestBuilder = Request.Builder()
                .url(url)
                .get()
            if (apiKey.isNotBlank()) {
                requestBuilder.addHeader("Authorization", "Bearer ${apiKey.trim()}")
            }
            val call = client.newCall(requestBuilder.build())
            EmergencyStopController.registerCall(call)
            try {
                call.execute().use { response ->
                    val elapsed = System.currentTimeMillis() - start
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        ConnectionTestResult(
                            success = true,
                            latencyMs = elapsed,
                            message = "${providerType.displayName} connected (${elapsed}ms). Model target: ${config.model}.",
                            httpCode = response.code
                        )
                    } else {
                        ConnectionTestResult(
                            success = false,
                            latencyMs = elapsed,
                            message = AiErrorFormatter.formatHttpError(
                                providerType.displayName,
                                response.code,
                                extractApiError(body)
                            ),
                            httpCode = response.code
                        )
                    }
                }
            } catch (e: IOException) {
                ConnectionTestResult(
                    success = false,
                    latencyMs = System.currentTimeMillis() - start,
                    message = "Network error reaching ${providerType.displayName}: ${e.message ?: "Connection failed"}"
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
        if (apiKey.isBlank() && providerType != AiProviderType.OPENAI_COMPATIBLE) {
            trySend(AiStreamEvent.Error("Missing ${providerType.displayName} API key."))
            close()
            return@callbackFlow
        }

        val url = "${config.baseUrl.trimEnd('/')}/chat/completions"
        val payload = JsonUtil.toJson(
            buildChatPayload(config, messages, stream = config.streamingEnabled, jsonMode = false)
        )
        val requestBuilder = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(jsonMediaType))
            .addHeader("Accept", "text/event-stream")
        if (apiKey.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer ${apiKey.trim()}")
        }

        val call = client.newCall(requestBuilder.build())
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
                                extractApiError(errBody)
                            ),
                            response.code
                        )
                    )
                    close()
                    return@callbackFlow
                }

                if (!config.streamingEnabled) {
                    val raw = response.body?.string().orEmpty()
                    val text = extractNonStreamContent(raw)
                    trySend(AiStreamEvent.Delta(text))
                    trySend(AiStreamEvent.Completed(text))
                    close()
                    return@callbackFlow
                }

                val source = response.body?.source()
                if (source == null) {
                    trySend(AiStreamEvent.Error("Empty response stream from ${providerType.displayName}."))
                    close()
                    return@callbackFlow
                }

                val accumulated = StringBuilder()
                while (!source.exhausted() && !EmergencyStopController.isStopped) {
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    val delta = extractStreamDelta(data)
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        trySend(AiStreamEvent.Delta(delta))
                    }
                }
                if (EmergencyStopController.isStopped) {
                    trySend(AiStreamEvent.Error("Stream aborted by Emergency Stop."))
                } else {
                    trySend(AiStreamEvent.Completed(accumulated.toString()))
                }
            }
        } catch (e: IOException) {
            val msg = if (EmergencyStopController.isStopped) {
                "Request cancelled by Emergency Stop."
            } else {
                "Stream failed for ${providerType.displayName}: ${e.message ?: "Network error"}"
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
        if (apiKey.isBlank() && providerType != AiProviderType.OPENAI_COMPATIBLE) {
            throw AiProviderException("Missing ${providerType.displayName} API key.")
        }

        val url = "${config.baseUrl.trimEnd('/')}/chat/completions"
        val payload = JsonUtil.toJson(buildChatPayload(config, messages, stream = false, jsonMode = jsonMode))
        val requestBuilder = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(jsonMediaType))
        if (apiKey.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer ${apiKey.trim()}")
        }

        val call: Call = client.newCall(requestBuilder.build())
        EmergencyStopController.registerCall(call)
        try {
            call.execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw AiProviderException(
                        AiErrorFormatter.formatHttpError(
                            providerType.displayName,
                            response.code,
                            extractApiError(body)
                        ),
                        response.code
                    )
                }
                extractNonStreamContent(body)
            }
        } catch (e: IOException) {
            throw AiProviderException(
                "Network error calling ${providerType.displayName}: ${e.message ?: "Connection error"}",
                cause = e
            )
        } finally {
            EmergencyStopController.unregisterCall(call)
        }
    }

    internal fun buildChatPayload(
        config: ProviderConfig,
        messages: List<AiChatMessage>,
        stream: Boolean,
        jsonMode: Boolean
    ): Map<String, Any?> {
        val messageList = messages.map { msg ->
            val content: Any = if (msg.screenshotBase64Jpeg != null && config.provider.supportsVision) {
                listOf(
                    mapOf("type" to "text", "text" to msg.content),
                    mapOf(
                        "type" to "image_url",
                        "image_url" to mapOf("url" to "data:image/jpeg;base64,${msg.screenshotBase64Jpeg}")
                    )
                )
            } else {
                msg.content
            }
            mapOf(
                "role" to msg.role.name.lowercase(),
                "content" to content
            )
        }
        return buildMap {
            put("model", config.model)
            put("messages", messageList)
            put("stream", stream)
            put("temperature", 0.2)
            if (jsonMode && providerType != AiProviderType.OPENAI_COMPATIBLE) {
                put("response_format", mapOf("type" to "json_object"))
            }
        }
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        internal fun extractStreamDelta(jsonLine: String): String = runCatching {
            val root = JsonUtil.parseObject(jsonLine)
            val choices = root.optList("choices") ?: return ""
            val first = choices.firstOrNull() as? Map<String, Any?> ?: return ""
            val delta = first.optMap("delta") ?: return ""
            delta.optString("content", "")
        }.getOrDefault("")

        @Suppress("UNCHECKED_CAST")
        internal fun extractNonStreamContent(jsonBody: String): String = runCatching {
            val root = JsonUtil.parseObject(jsonBody)
            val choices = root.optList("choices") ?: return ""
            val first = choices.firstOrNull() as? Map<String, Any?> ?: return ""
            val msg = first.optMap("message") ?: return ""
            msg.optString("content", "")
        }.getOrDefault("")

        internal fun extractApiError(jsonBody: String): String? = runCatching {
            val root = JsonUtil.parseObject(jsonBody)
            root.optMap("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: root.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
