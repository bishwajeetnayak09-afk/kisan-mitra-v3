package com.example

import com.example.compliance.LegalPolicies
import com.example.data.SchemesAndMandiCatalog
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3ReleaseReadinessUnitTest {

    @Test
    fun allSchemes_haveOfficialHttpsUrlAndLastCheckedDate_andHonestVerificationFlags() {
        val dateRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")
        assertEquals(14, SchemesAndMandiCatalog.schemes.size)

        val expectedVerifiedIds = setOf(
            "enam_market",
            "smam_machinery",
            "mp_kisan_kalyan",
            "mh_namo_shetkari",
            "up_kisan_uday"
        )

        SchemesAndMandiCatalog.schemes.forEach { scheme ->
            assertTrue(
                "Scheme ${scheme.id} officialSourceUrl must start with https://",
                scheme.officialSourceUrl.startsWith("https://")
            )
            assertTrue(
                "Scheme ${scheme.id} lastCheckedDate must be YYYY-MM-DD",
                dateRegex.matches(scheme.lastCheckedDate)
            )
            assertEquals(
                "Verification flag mismatch for ${scheme.id}",
                expectedVerifiedIds.contains(scheme.id),
                scheme.isSourceVerified
            )
        }
    }

    @Test
    fun legalPolicies_linkToGitHubPages_andRemovePlaceholderDomains() {
        val expectedBase = "https://bishwajeetnayak09-afk.github.io/kisan-mitra-v3/"
        assertEquals(expectedBase, LegalPolicies.DOCS_BASE_URL)
        assertTrue(LegalPolicies.PRIVACY_POLICY_URL.startsWith(expectedBase))
        assertTrue(LegalPolicies.ACCOUNT_DELETION_URL.startsWith(expectedBase))
        assertTrue(LegalPolicies.privacyPolicySummary.contains(expectedBase))
        assertTrue(LegalPolicies.termsSummary.contains("Not a Government App"))

        assertFalse(LegalPolicies.GRIEVANCE_EMAIL.contains("kisanmitra.in", ignoreCase = true))
        assertFalse(LegalPolicies.GRIEVANCE_EMAIL.contains("example.in", ignoreCase = true))
        assertFalse(LegalPolicies.privacyPolicySummary.contains("kisanmitra.in", ignoreCase = true))
        assertFalse(LegalPolicies.termsSummary.contains("kisanmitra.in", ignoreCase = true))
    }

    @Test
    fun allLanguages_providePhase3DisclaimerAndSchemeSourceStrings() {
        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            val fields = listOf(
                s.notAGovtAppDisclaimer,
                s.officialSourceLabel("https://enam.gov.in/web/"),
                s.lastCheckedLabel("2026-12-17"),
                s.linkVerifiedBadge,
                s.linkUnverifiedBadge,
                s.openOfficialPortalBtn,
                s.openOnlinePrivacyBtn,
                s.openOnlineDeleteBtn
            )
            fields.forEach { text ->
                assertTrue("Empty Phase 3 string in $lang", text.isNotBlank())
            }
        }
    }
}
