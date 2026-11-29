package com.example

import com.example.data.AiConnectionException
import com.example.data.GeminiAiRepository
import com.example.data.UserAiKeyStore
import com.example.data.UserAiModelOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserAiKeyAndParserTest {

    @Test
    fun `sanitize and mask api key strips quotes env prefixes bearer and whitespace`() {
        val cleaned = UserAiKeyStore.sanitizeApiKey("  \"AIzaSyDemoKey1234567890\" \n ")
        assertEquals("AIzaSyDemoKey1234567890", cleaned)
        assertEquals("AIza••••••••7890", UserAiKeyStore.maskApiKey(cleaned))
        assertEquals("••••••••", UserAiKeyStore.maskApiKey("short"))

        assertEquals(
            "AIzaSyDemoKey1234567890",
            UserAiKeyStore.sanitizeApiKey("GEMINI_API_KEY = 'AIzaSyDemoKey1234567890'")
        )
        assertEquals(
            "AIzaSyDemoKey1234567890",
            UserAiKeyStore.sanitizeApiKey("GOOGLE_API_KEY=AIzaSyDemoKey1234567890")
        )
        assertEquals(
            "AIzaSyDemoKey1234567890",
            UserAiKeyStore.sanitizeApiKey("Bearer `AIzaSyDemoKey1234567890`")
        )
        assertEquals(
            "AIzaSyDemoKey1234567890",
            UserAiKeyStore.sanitizeApiKey("API_KEY: \"AIzaSyDemoKey1234567890\"")
        )
    }

    @Test
    fun `model option resolves saved id and falls back to flash lite`() {
        assertEquals(UserAiModelOption.FLASH_LITE, UserAiModelOption.fromModelId(null))
        assertEquals(UserAiModelOption.FLASH_LITE, UserAiModelOption.fromModelId("unknown"))
        assertEquals(UserAiModelOption.FLASH, UserAiModelOption.fromModelId(UserAiModelOption.FLASH.modelId))
    }

    @Test
    fun `classifyGeminiHttpError maps auth quota model and server codes`() {
        val invalid = GeminiAiRepository.classifyGeminiHttpError(
            400,
            """{"error":{"status":"INVALID_ARGUMENT","message":"API key expired. Please renew the API key."}}"""
        )
        assertTrue(invalid is AiConnectionException.InvalidOrRevokedKey)
        assertTrue(invalid.requiresReattachSetup)

        assertTrue(
            GeminiAiRepository.isThinkingConfigUnsupported(
                """{"error":{"status":"INVALID_ARGUMENT","message":"Unknown name \"thinkingConfig\" at 'generation_config'"}}"""
            )
        )
        assertFalse(
            GeminiAiRepository.isThinkingConfigUnsupported(
                """{"error":{"status":"INVALID_ARGUMENT","message":"API key not valid"}}"""
            )
        )

        val unauthorized = GeminiAiRepository.classifyGeminiHttpError(401, "Unauthorized")
        assertTrue(unauthorized is AiConnectionException.InvalidOrRevokedKey)
        assertTrue(unauthorized.requiresReattachSetup)

        val forbidden = GeminiAiRepository.classifyGeminiHttpError(403, "Forbidden")
        assertTrue(forbidden is AiConnectionException.InvalidOrRevokedKey)
        assertTrue(forbidden.requiresReattachSetup)

        val quota = GeminiAiRepository.classifyGeminiHttpError(
            429,
            """{"error":{"status":"RESOURCE_EXHAUSTED","message":"Quota exceeded"}}"""
        )
        assertTrue(quota is AiConnectionException.QuotaOrBillingExhausted)
        assertTrue(quota.requiresReattachSetup)

        val missingModel = GeminiAiRepository.classifyGeminiHttpError(
            404,
            """{"error":{"status":"NOT_FOUND","message":"models/unknown is not found"}}"""
        )
        assertTrue(missingModel is AiConnectionException.ModelUnavailable)
        assertTrue(missingModel.requiresReattachSetup)

        val htmlGateway = GeminiAiRepository.classifyGeminiHttpError(502, "<html>Bad Gateway</html>")
        assertTrue(htmlGateway is AiConnectionException.NetworkOrTimeout)
        assertFalse(htmlGateway.requiresReattachSetup)

        val transient = GeminiAiRepository.classifyGeminiHttpError(503, "{}")
        assertTrue(transient is AiConnectionException.NetworkOrTimeout)
        assertFalse(transient.requiresReattachSetup)
    }

    @Test
    fun `extractJsonObjectString strips markdown fences and surrounding prose`() {
        val fenced = """
            Here is your JSON:
            ```json
            {"observation": "Strong cash flow", "riskAlert": "Low emergency cover"}
            ```
        """.trimIndent()
        val unwrapped = GeminiAiRepository.extractJsonObjectString(fenced)
        assertEquals(
            """{"observation": "Strong cash flow", "riskAlert": "Low emergency cover"}""",
            unwrapped
        )
    }
}
