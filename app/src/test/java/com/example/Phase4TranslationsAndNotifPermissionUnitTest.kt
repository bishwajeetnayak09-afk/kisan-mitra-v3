package com.example

import com.example.i18n.AppLanguage
import com.example.i18n.Phase4Strings
import com.example.i18n.englishPhase4Strings
import com.example.i18n.stringsFor
import com.example.notifications.OrderAlertToggleOutcome
import com.example.notifications.resolveNotificationPermissionResult
import com.example.notifications.resolveOrderAlertToggle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4TranslationsAndNotifPermissionUnitTest {

    // Allowlist for brand-name-only or placeholder-only phase4 fields (empty: every field is localized)
    private val allowedEnglishMatches: Set<String> = emptySet()

    @Test
    fun orderAlertToggle_android13Plus_requestsPermissionOnlyWhenEnabling() {
        assertEquals(
            OrderAlertToggleOutcome.DISABLE,
            resolveOrderAlertToggle(
                requestedEnabled = false,
                needsRuntimePermission = true,
                permissionGranted = false
            )
        )
        assertEquals(
            OrderAlertToggleOutcome.REQUEST_PERMISSION_WITH_RATIONALE,
            resolveOrderAlertToggle(
                requestedEnabled = true,
                needsRuntimePermission = true,
                permissionGranted = false
            )
        )
        assertEquals(
            OrderAlertToggleOutcome.ENABLE_IMMEDIATELY,
            resolveOrderAlertToggle(
                requestedEnabled = true,
                needsRuntimePermission = true,
                permissionGranted = true
            )
        )
    }

    @Test
    fun orderAlertToggle_preAndroid13_enablesImmediately() {
        assertEquals(
            OrderAlertToggleOutcome.ENABLE_IMMEDIATELY,
            resolveOrderAlertToggle(
                requestedEnabled = true,
                needsRuntimePermission = false,
                permissionGranted = false
            )
        )
    }

    @Test
    fun notificationPermissionResult_deniedTurnsOffAndShowsReason() {
        val denied = resolveNotificationPermissionResult(granted = false)
        assertFalse(denied.enabled)
        assertTrue(denied.shouldShowDeniedMessage)

        val granted = resolveNotificationPermissionResult(granted = true)
        assertTrue(granted.enabled)
        assertFalse(granted.shouldShowDeniedMessage)
    }

    @Test
    fun allNonEnglishLanguages_haveLocalizedPhase4StringsAndPlaceholders() {
        val en = englishPhase4Strings()
        val nonEnglish = AppLanguage.entries.filter { it != AppLanguage.ENGLISH }

        val enStringFields = Phase4Strings::class.java.declaredFields
            .filter { it.type == String::class.java }
            .onEach { it.isAccessible = true }

        val failures = mutableListOf<String>()

        for (lang in nonEnglish) {
            val localized = stringsFor(lang).phase4

            for (field in enStringFields) {
                val name = field.name
                if (name in allowedEnglishMatches) continue
                val enVal = field.get(en) as String
                val locVal = field.get(localized) as String
                if (locVal.isBlank() || locVal == enVal) {
                    failures.add("$lang.$name matches English or is blank ('$locVal')")
                }
            }

            // Lambda-based fields with placeholder preservation checks
            val lambdaChecks = listOf(
                Triple("farmerColonLabel", en.farmerColonLabel("Ramesh"), localized.farmerColonLabel("Ramesh")) to "Ramesh",
                Triple("deliveryColonLabel", en.deliveryColonLabel("Pune"), localized.deliveryColonLabel("Pune")) to "Pune",
                Triple("emailPrefixLabel", en.emailPrefixLabel("test@example.com"), localized.emailPrefixLabel("test@example.com")) to "test@example.com",
                Triple("privacyPortalPrefixLabel", en.privacyPortalPrefixLabel("https://example.com"), localized.privacyPortalPrefixLabel("https://example.com")) to "https://example.com",
                Triple("yourTicketsCountLabel", en.yourTicketsCountLabel(3), localized.yourTicketsCountLabel(3)) to "3",
                Triple("policyPrefixLabel", en.policyPrefixLabel("v2.0"), localized.policyPrefixLabel("v2.0")) to "v2.0",
                Triple("consentRecordsCountLabel", en.consentRecordsCountLabel(5), localized.consentRecordsCountLabel(5)) to "5",
                Triple("fairPriceBenchmarkLabel", en.fairPriceBenchmarkLabel("₹20–₹25"), localized.fairPriceBenchmarkLabel("₹20–₹25")) to "₹20–₹25"
            )
            for ((triple, token) in lambdaChecks) {
                val (name, enVal, locVal) = triple
                if (name in allowedEnglishMatches) continue
                if (locVal == enVal) {
                    failures.add("$lang.$name matches English ('$locVal')")
                }
                if (!locVal.contains(token)) {
                    failures.add("$lang.$name dropped placeholder token '$token' ('$locVal')")
                }
            }

            // Brand names preserved in key strings
            assertTrue("$lang noAnalyticsTrackingNote must keep Kisan Mitra", localized.noAnalyticsTrackingNote.contains("Kisan Mitra"))
            assertTrue("$lang askAiAnythingTitle must keep Kisan Mitra", localized.askAiAnythingTitle.contains("Kisan Mitra"))
            assertTrue("$lang orderAlertsRationaleBody must keep Kisan Mitra", localized.orderAlertsRationaleBody.contains("Kisan Mitra"))
        }

        assertTrue("Untranslated or broken phase4 strings:\n${failures.joinToString("\n")}", failures.isEmpty())
    }
}
