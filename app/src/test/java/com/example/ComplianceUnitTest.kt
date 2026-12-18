package com.example

import com.example.compliance.AgeGateValidator
import com.example.compliance.DataBreachCompliance
import com.example.compliance.SensitiveDataMasker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComplianceUnitTest {

    @Test
    fun ageGate_blocksUnder18_andAllowsAdults() {
        val child = AgeGateValidator.parseAndEvaluateDob("2018-06-01")
        assertTrue(child.isBelowMinimumSupportedAge)
        assertFalse(child.isAdult)

        val seventeenTeen = AgeGateValidator.parseAndEvaluateDob("2010-06-01")
        assertTrue(seventeenTeen.isBelowMinimumSupportedAge)
        assertFalse(seventeenTeen.isAdult)

        val adult = AgeGateValidator.parseAndEvaluateDob("1992-01-15")
        assertTrue(adult.isValidFormat)
        assertTrue(adult.isAdult)
        assertFalse(adult.isBelowMinimumSupportedAge)
        assertEquals("1992-01-15", adult.normalizedDobIso)

        val indianSlash = AgeGateValidator.parseAndEvaluateDob("15/05/1995")
        assertTrue(indianSlash.isValidFormat)
        assertTrue(indianSlash.isAdult)
        assertEquals("1995-05-15", indianSlash.normalizedDobIso)

        val indianDash = AgeGateValidator.parseAndEvaluateDob("09-11-2001")
        assertTrue(indianDash.isValidFormat)
        assertTrue(indianDash.isAdult)
        assertEquals("2001-11-09", indianDash.normalizedDobIso)
    }

    @Test
    fun sensitiveDataMasker_redactsEmailPhoneOtpAadhaarAndDob() {
        val raw = "email=ramesh.patel@example.com phone=+919876543210 otp=482910 dob=1990-05-12 aadhaar=1234-5678-9012"
        val masked = SensitiveDataMasker.mask(raw)

        assertFalse(masked.contains("ramesh.patel@example.com"))
        assertFalse(masked.contains("9876543210"))
        assertFalse(masked.contains("482910"))
        assertFalse(masked.contains("1990-05-12"))
        assertFalse(masked.contains("1234-5678"))
        assertTrue(masked.contains("[REDACTED]"))
        assertTrue(masked.contains("****-**-**"))
    }

    @Test
    fun dpbiBreachTemplate_includesMandatoryFieldsAndMasksPii() {
        val breach = DataBreachCompliance.generateDpbiBreachReport(
            incidentTitle = "Token exposure",
            detectedAtIso = "2026-12-15T10:00Z",
            affectedCategories = "Profiles",
            estimatedUsersAffected = "0",
            rootCauseSummary = "user=test@example.com",
            containmentActions = "Rotated keys"
        )
        assertTrue(breach.contains("72-Hr DPBI Filing Deadline"))
        assertFalse(breach.contains("test@example.com"))
        assertTrue(breach.contains("t***@example.com"))
    }
}
