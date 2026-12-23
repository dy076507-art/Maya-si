package com.example.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class ChatTurn(
    val role: String, // "user" | "model"
    val text: String,
    val inlineImageBase64: String? = null,
    val inlineImageMime: String? = null
)

sealed interface StreamChunk {
    data class Delta(val text: String) : StreamChunk
    data class Error(val category: ApiErrorCategory, val message: String) : StreamChunk
    data object Done : StreamChunk
}

/**
 * Direct OkHttp client calling Google's official Gemini REST & SSE endpoints
 * using ONLY the user's own API key (never logs keys or sends them to any third party).
 */
class GeminiRestClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnectionAndListModels(apiKey: String): ApiTestResult = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        val start = System.currentTimeMillis()
        val request = Request.Builder()
            .url("$BASE_URL/models?pageSize=100&key=$trimmed")
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val latency = System.currentTimeMillis() - start
                if (!response.isSuccessful) {
                    val (cat, msg) = GeminiModelParser.classifyHttpError(response.code, body, trimmed)
                    return@withContext ApiTestResult.Failure(cat, msg, response.code)
                }
                val models = GeminiModelParser.parseModelsResponse(body)
                if (models.isEmpty()) {
                    return@withContext ApiTestResult.Failure(
                        ApiErrorCategory.MODEL_UNSUPPORTED,
                        "API key responded, but no compatible Gemini generation models were returned for this account."
                    )
                }
                ApiTestResult.Success(
                    models = models,
                    chatModels = GeminiModelParser.filterChatModels(models),
                    liveModels = GeminiModelParser.filterLiveModels(models),
                    latencyMs = latency
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            ApiTestResult.Failure(
                ApiErrorCategory.NETWORK_UNAVAILABLE,
                "No internet connection or DNS lookup failed. Check network access and retry."
            )
        } catch (_: SocketTimeoutException) {
            ApiTestResult.Failure(
                ApiErrorCategory.TIMEOUT,
                "Connection to Gemini API timed out. Check your connection and retry."
            )
        } catch (e: IOException) {
            ApiTestResult.Failure(
                ApiErrorCategory.NETWORK_UNAVAILABLE,
                GeminiModelParser.sanitizeErrorText(e.localizedMessage ?: "Network I/O error.", trimmed)
            )
        } catch (e: Exception) {
            ApiTestResult.Failure(
                ApiErrorCategory.UNKNOWN,
                GeminiModelParser.sanitizeErrorText(e.localizedMessage ?: "Unexpected error testing API.", trimmed)
            )
        }
    }

    fun streamChat(
        apiKey: String,
        modelId: String,
        history: List<ChatTurn>,
        systemInstruction: String
    ): Flow<StreamChunk> = flow {
        val trimmedKey = apiKey.trim()
        val safeModel = modelId.removePrefix("models/").ifBlank { "gemini-3.5-flash-lite" }
        val payload = buildGeneratePayload(history, systemInstruction)
        val request = Request.Builder()
            .url("$BASE_URL/models/$safeModel:streamGenerateContent?alt=sse&key=$trimmedKey")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Accept", "text/event-stream")
            .build()

        val call = client.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string().orEmpty()
                    val (cat, msg) = GeminiModelParser.classifyHttpError(response.code, errBody, trimmedKey)
                    emit(StreamChunk.Error(cat, msg))
                    return@flow
                }
                val source = response.body?.source()
                if (source == null) {
                    emit(StreamChunk.Error(ApiErrorCategory.SERVER_ERROR, "Empty response stream from Gemini."))
                    return@flow
                }
                var emittedAny = false
                while (!source.exhausted()) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    val deltaText = extractTextFromCandidateJson(data)
                    if (deltaText.isNotEmpty()) {
                        emittedAny = true
                        emit(StreamChunk.Delta(deltaText))
                    }
                }
                if (!emittedAny) {
                    emit(StreamChunk.Error(ApiErrorCategory.SERVER_ERROR, "Model completed without returning text."))
                } else {
                    emit(StreamChunk.Done)
                }
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        } catch (_: UnknownHostException) {
            emit(StreamChunk.Error(ApiErrorCategory.NETWORK_UNAVAILABLE, "No internet connection. Reconnect and retry."))
        } catch (_: SocketTimeoutException) {
            emit(StreamChunk.Error(ApiErrorCategory.TIMEOUT, "Response stream timed out. Please retry."))
        } catch (e: Exception) {
            emit(
                StreamChunk.Error(
                    ApiErrorCategory.UNKNOWN,
                    GeminiModelParser.sanitizeErrorText(e.localizedMessage ?: "Streaming request failed.", trimmedKey)
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    suspend fun generateOnce(
        apiKey: String,
        modelId: String,
        prompt: String,
        systemInstruction: String,
        responseMimeType: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        val safeModel = modelId.removePrefix("models/").ifBlank { "gemini-3.5-flash-lite" }
        val payload = buildGeneratePayload(
            history = listOf(ChatTurn(role = "user", text = prompt)),
            systemInstruction = systemInstruction,
            responseMimeType = responseMimeType
        )
        val request = Request.Builder()
            .url("$BASE_URL/models/$safeModel:generateContent?key=$trimmedKey")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val (cat, msg) = GeminiModelParser.classifyHttpError(response.code, body, trimmedKey)
                    return@withContext Result.failure(IllegalStateException("${cat.title}: $msg"))
                }
                val text = extractTextFromCandidateJson(body)
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("Gemini returned an empty response."))
                } else {
                    Result.success(text)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    GeminiModelParser.sanitizeErrorText(e.localizedMessage ?: "Request failed.", trimmedKey)
                )
            )
        }
    }

    private fun buildGeneratePayload(
        history: List<ChatTurn>,
        systemInstruction: String,
        responseMimeType: String? = null
    ): JSONObject {
        val contents = JSONArray()
        history.forEach { turn ->
            val parts = JSONArray()
            if (!turn.inlineImageBase64.isNullOrBlank() && !turn.inlineImageMime.isNullOrBlank()) {
                parts.put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", turn.inlineImageMime)
                            .put("data", turn.inlineImageBase64)
                    )
                )
            }
            if (turn.text.isNotBlank()) {
                parts.put(JSONObject().put("text", turn.text))
            }
            if (parts.length() > 0) {
                contents.put(
                    JSONObject()
                        .put("role", if (turn.role == "model") "model" else "user")
                        .put("parts", parts)
                )
            }
        }
        return JSONObject().apply {
            if (systemInstruction.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstruction))
                    )
                )
            }
            put("contents", contents)
            if (!responseMimeType.isNullOrBlank()) {
                put("generationConfig", JSONObject().put("responseMimeType", responseMimeType))
            }
        }
    }

    private fun extractTextFromCandidateJson(json: String): String {
        return runCatching {
            val root = JSONObject(json)
            val candidates = root.optJSONArray("candidates") ?: return ""
            val first = candidates.optJSONObject(0) ?: return ""
            val content = first.optJSONObject("content") ?: return ""
            val parts = content.optJSONArray("parts") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val p = parts.optJSONObject(i) ?: continue
                if (p.optBoolean("thought", false)) continue
                val t = p.optString("text")
                if (t.isNotEmpty()) sb.append(t)
            }
            sb.toString()
        }.getOrDefault("")
    }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
    }
}
