package com.example

import com.example.data.AiErrorKind
import com.example.data.AiSafetyPolicy
import com.example.data.GEMINI_MODEL_NAME
import com.example.data.KisanAiException
import com.example.data.classifyAiError
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class Phase1ReleaseBlockersUnitTest {

    @Test
    fun geminiModelNameIsCentralizedAndNonBlank() {
        assertTrue(GEMINI_MODEL_NAME.isNotBlank())
        assertTrue(GEMINI_MODEL_NAME.startsWith("gemini-"))
    }

    @Test
    fun aiSafetyPolicyForbidsDosagesAndRequiresOfficialConfirmation() {
        val schemaDesc = AiSafetyPolicy.DISEASE_CHEMICAL_SCHEMA_DESCRIPTION.lowercase()
        val promptRules = AiSafetyPolicy.DISEASE_PROMPT_SAFETY_RULES.lowercase()
        val chatRules = AiSafetyPolicy.CHAT_SYSTEM_INSTRUCTION.lowercase()

        assertTrue(schemaDesc.contains("active-ingredient class"))
        assertTrue(schemaDesc.contains("never include pesticide doses"))
        assertTrue(schemaDesc.contains("product label"))
        assertTrue(schemaDesc.contains("agriculture officer"))

        assertTrue(promptRules.contains("never give pesticide dosages"))
        assertTrue(promptRules.contains("active-ingredient class"))
        assertTrue(promptRules.contains("product label"))
        assertTrue(promptRules.contains("kvk"))

        assertTrue(chatRules.contains("never provide pesticide dosages"))
        assertTrue(chatRules.contains("kvk"))
    }

    @Test
    fun classifyAiErrorMapsCategoriesWithoutRawExceptionText() {
        assertEquals(AiErrorKind.NO_INTERNET, classifyAiError(UnknownHostException("secret-host")))
        assertEquals(AiErrorKind.APP_CHECK_FAILED, classifyAiError(RuntimeException("HTTP 403 AppCheck failed")))
        assertEquals(AiErrorKind.RATE_LIMIT, classifyAiError(RuntimeException("429 quota exceeded")))
        assertEquals(AiErrorKind.EMPTY_RESPONSE, classifyAiError(KisanAiException(AiErrorKind.EMPTY_RESPONSE)))
        assertEquals(AiErrorKind.GENERIC, classifyAiError(RuntimeException("internal stack detail XYZ")))

        for (lang in AppLanguage.entries) {
            val s = stringsFor(lang)
            assertFalse(s.aiErrorAppCheck.contains("403"))
            assertFalse(s.aiErrorGeneric.contains("Exception"))
            assertTrue(s.reportAiResponseBtn.isNotBlank())
            assertTrue(s.appCheckInitErrorTitle.isNotBlank())
            assertTrue(s.appCheckInitErrorBody.isNotBlank())
        }
    }
}
