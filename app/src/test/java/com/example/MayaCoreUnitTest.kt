package com.example

import com.example.core.network.ApiErrorCategory
import com.example.core.network.GeminiModelParser
import com.example.core.security.KeystoreVault
import com.example.core.workspace.ProjectZipManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MayaCoreUnitTest {

    @Test
    fun validateKeyFormat_acceptsValidKeyAndRejectsMalformed() {
        assertNull(KeystoreVault.validateKeyFormat("AIzaSyD1234567890abcdefghijklmnop"))
        assertNotNull(KeystoreVault.validateKeyFormat(""))
        assertNotNull(KeystoreVault.validateKeyFormat("short"))
        assertNotNull(KeystoreVault.validateKeyFormat("AIzaSyD12345 67890abcdefghijklmnop"))
        assertNotNull(KeystoreVault.validateKeyFormat("AIzaSyD12345\n67890abcdefghijklmnop"))
        assertNotNull(KeystoreVault.validateKeyFormat("AIzaSyD12345\$invalid!characters123"))
    }

    @Test
    fun modelParser_filtersChatAndLiveModelsStrictly() {
        val sampleJson = """
            {
              "models": [
                {
                  "name": "models/text-embedding-004",
                  "displayName": "Embedding",
                  "supportedGenerationMethods": ["embedContent"]
                },
                {
                  "name": "models/gemini-3.5-flash-lite",
                  "displayName": "Gemini 3.5 Flash Lite",
                  "description": "Fast coding and chat model",
                  "supportedGenerationMethods": ["generateContent", "countTokens"],
                  "inputTokenLimit": 1048576,
                  "outputTokenLimit": 65536
                },
                {
                  "name": "models/gemini-2.5-flash-live",
                  "displayName": "Gemini Live Audio",
                  "description": "Bidirectional audio streaming",
                  "supportedGenerationMethods": ["bidiGenerateContent"],
                  "inputTokenLimit": 128000,
                  "outputTokenLimit": 8192
                }
              ]
            }
        """.trimIndent()

        val all = GeminiModelParser.parseModelsResponse(sampleJson)
        assertEquals(2, all.size)

        val chat = GeminiModelParser.filterChatModels(all)
        assertEquals(1, chat.size)
        assertEquals("gemini-3.5-flash-lite", chat.first().id)

        val live = GeminiModelParser.filterLiveModels(all)
        assertEquals(1, live.size)
        assertEquals("gemini-2.5-flash-live", live.first().id)
        assertTrue(live.first().supportsLiveAudio)
    }

    @Test
    fun errorClassifier_redactsApiKeyAndMapsCategories() {
        val secretKey = "AIzaSySecretKeyValue1234567890abc"
        val body = """{"error":{"message":"API key not valid for $secretKey at ?key=$secretKey"}}"""

        val (cat400, msg400) = GeminiModelParser.classifyHttpError(400, body, secretKey)
        assertEquals(ApiErrorCategory.INVALID_KEY, cat400)
        assertFalse(msg400.contains(secretKey))
        assertTrue(msg400.contains("[REDACTED]"))

        val (cat429, _) = GeminiModelParser.classifyHttpError(429, """{"error":{"message":"Quota exceeded for project"}}""", secretKey)
        assertEquals(ApiErrorCategory.QUOTA_EXCEEDED, cat429)

        val (cat404, _) = GeminiModelParser.classifyHttpError(404, """{"error":{"message":"Model not found"}}""", secretKey)
        assertEquals(ApiErrorCategory.MODEL_UNSUPPORTED, cat404)
    }

    @Test
    fun zipSafety_blocksTraversalAbsoluteNullAndDrivePaths() {
        assertTrue(ProjectZipManager.isSafeEntryName("app/src/main/MainActivity.kt"))
        assertTrue(ProjectZipManager.isSafeEntryName("index.html"))
        assertFalse(ProjectZipManager.isSafeEntryName(""))
        assertFalse(ProjectZipManager.isSafeEntryName("../evil.txt"))
        assertFalse(ProjectZipManager.isSafeEntryName("app/../../etc/passwd"))
        assertFalse(ProjectZipManager.isSafeEntryName("/etc/passwd"))
        assertFalse(ProjectZipManager.isSafeEntryName("\\windows\\system32"))
        assertFalse(ProjectZipManager.isSafeEntryName("C:/secret.txt"))
        assertFalse(ProjectZipManager.isSafeEntryName("valid\u0000name.txt"))
    }
}
