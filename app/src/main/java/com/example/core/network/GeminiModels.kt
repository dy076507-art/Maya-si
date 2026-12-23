package com.example.core.network

import org.json.JSONArray
import org.json.JSONObject

data class GeminiModelInfo(
    val id: String, // e.g. "gemini-3.5-flash-lite"
    val fullName: String, // e.g. "models/gemini-3.5-flash-lite"
    val displayName: String,
    val description: String,
    val supportedMethods: List<String>,
    val inputTokenLimit: Int = 0,
    val outputTokenLimit: Int = 0,
    val supportsGenerateContent: Boolean = supportedMethods.any { it.equals("generateContent", ignoreCase = true) },
    val supportsLiveAudio: Boolean = supportedMethods.any { it.equals("bidiGenerateContent", ignoreCase = true) }
)

enum class ApiErrorCategory(val title: String) {
    INVALID_KEY("Invalid API Key"),
    AUTH_FAILED("Authentication Failed"),
    RATE_LIMIT("Rate Limit Reached"),
    QUOTA_EXCEEDED("Quota Exceeded"),
    NETWORK_UNAVAILABLE("Network Unavailable"),
    MODEL_UNSUPPORTED("Model Unsupported"),
    TIMEOUT("Request Timed Out"),
    SERVER_ERROR("Google API Error"),
    UNKNOWN("Connection Error")
}

sealed interface ApiTestResult {
    data class Success(
        val models: List<GeminiModelInfo>,
        val chatModels: List<GeminiModelInfo>,
        val liveModels: List<GeminiModelInfo>,
        val latencyMs: Long
    ) : ApiTestResult

    data class Failure(
        val category: ApiErrorCategory,
        val message: String,
        val httpCode: Int? = null
    ) : ApiTestResult
}

object GeminiModelParser {
    fun parseModelsResponse(jsonBody: String): List<GeminiModelInfo> {
        val root = JSONObject(jsonBody)
        val arr = root.optJSONArray("models") ?: return emptyList()
        val result = mutableListOf<GeminiModelInfo>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val fullName = obj.optString("name").trim()
            if (fullName.isEmpty()) continue
            val shortId = fullName.removePrefix("models/")
            val displayName = obj.optString("displayName").ifBlank { shortId }
            val description = obj.optString("description").trim()
            val methodsArr = obj.optJSONArray("supportedGenerationMethods")
            val methods = mutableListOf<String>()
            if (methodsArr != null) {
                for (j in 0 until methodsArr.length()) {
                    val m = methodsArr.optString(j)
                    if (m.isNotBlank()) methods.add(m)
                }
            }
            // Only keep models capable of content generation or live bidi streaming
            val gen = methods.any { it.equals("generateContent", ignoreCase = true) }
            val bidi = methods.any { it.equals("bidiGenerateContent", ignoreCase = true) }
            if (!gen && !bidi) continue

            result.add(
                GeminiModelInfo(
                    id = shortId,
                    fullName = fullName,
                    displayName = displayName,
                    description = description,
                    supportedMethods = methods,
                    inputTokenLimit = obj.optInt("inputTokenLimit", 0),
                    outputTokenLimit = obj.optInt("outputTokenLimit", 0),
                    supportsGenerateContent = gen,
                    supportsLiveAudio = bidi
                )
            )
        }
        return result.sortedWith(
            compareByDescending<GeminiModelInfo> { it.id == "gemini-3.5-flash-lite" }
                .thenByDescending { it.supportsLiveAudio }
                .thenBy { it.displayName.lowercase() }
        )
    }

    fun filterChatModels(models: List<GeminiModelInfo>): List<GeminiModelInfo> =
        models.filter { it.supportsGenerateContent }

    fun filterLiveModels(models: List<GeminiModelInfo>): List<GeminiModelInfo> =
        models.filter { it.supportsLiveAudio }

    fun serializeModels(models: List<GeminiModelInfo>): String {
        val arr = JSONArray()
        models.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("fullName", m.fullName)
                    put("displayName", m.displayName)
                    put("description", m.description)
                    put("supportedMethods", JSONArray(m.supportedMethods))
                    put("inputTokenLimit", m.inputTokenLimit)
                    put("outputTokenLimit", m.outputTokenLimit)
                }
            )
        }
        return arr.toString()
    }

    fun deserializeModels(json: String): List<GeminiModelInfo> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val methodsArr = o.optJSONArray("supportedGenerationMethods")
                        ?: o.optJSONArray("supportedMethods")
                    val methods = buildList {
                        if (methodsArr != null) {
                            for (j in 0 until methodsArr.length()) {
                                val m = methodsArr.optString(j)
                                if (m.isNotBlank()) add(m)
                            }
                        }
                    }
                    val id = o.optString("id")
                    if (id.isNotBlank()) {
                        add(
                            GeminiModelInfo(
                                id = id,
                                fullName = o.optString("fullName").ifBlank { "models/$id" },
                                displayName = o.optString("displayName").ifBlank { id },
                                description = o.optString("description"),
                                supportedMethods = methods,
                                inputTokenLimit = o.optInt("inputTokenLimit", 0),
                                outputTokenLimit = o.optInt("outputTokenLimit", 0)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun classifyHttpError(code: Int, rawBody: String, apiKeyToRedact: String = ""): Pair<ApiErrorCategory, String> {
        val apiMessage = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        val sanitized = sanitizeErrorText(
            apiMessage.ifBlank { "HTTP $code from Gemini API." },
            apiKeyToRedact
        )
        val lower = sanitized.lowercase()
        val category = when {
            code == 400 && ("api key" in lower || "api_key" in lower || "key not valid" in lower) ->
                ApiErrorCategory.INVALID_KEY
            code == 401 -> ApiErrorCategory.AUTH_FAILED
            code == 403 -> ApiErrorCategory.AUTH_FAILED
            code == 404 -> ApiErrorCategory.MODEL_UNSUPPORTED
            code == 429 && "quota" in lower -> ApiErrorCategory.QUOTA_EXCEEDED
            code == 429 -> ApiErrorCategory.RATE_LIMIT
            code == 408 || code == 504 -> ApiErrorCategory.TIMEOUT
            code in 500..599 -> ApiErrorCategory.SERVER_ERROR
            else -> ApiErrorCategory.UNKNOWN
        }
        return category to sanitized
    }

    fun sanitizeErrorText(text: String, apiKeyToRedact: String): String {
        var result = text
        if (apiKeyToRedact.isNotBlank()) {
            result = result.replace(apiKeyToRedact, "[REDACTED]")
        }
        return result.replace(Regex("key=[A-Za-z0-9_\\-]+"), "key=[REDACTED]")
    }
}
