package com.example.compliance

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object SensitiveDataMasker {
    private val emailRegex = Regex("""([a-zA-Z0-9._%+-])[a-zA-Z0-9._%+-]*@([a-zA-Z0-9.-]+\.[a-zA-Z]{2,})""")
    private val phoneRegex = Regex("""(?<!\d)(\+?91[-\s]?)?[6-9]\d{9}(?!\d)""")
    private val aadhaarRegex = Regex("""(?<!\d)\d{4}[-\s]?\d{4}[-\s]?\d{4}(?!\d)""")
    private val otpKeyRegex = Regex("""(?i)(otp|pin|password|passcode|secret|token|cvv)\s*[:=]\s*[^\s,;]+""")
    private val dobRegex = Regex("""\b(19|20)\d{2}-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])\b""")

    fun mask(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var masked = raw
        masked = otpKeyRegex.replace(masked) { match ->
            val key = match.groupValues[1]
            "$key=[REDACTED]"
        }
        masked = emailRegex.replace(masked) { match ->
            "${match.groupValues[1]}***@${match.groupValues[2]}"
        }
        masked = aadhaarRegex.replace(masked) { "XXXX-XXXX-${it.value.takeLast(4)}" }
        masked = phoneRegex.replace(masked) { match ->
            val digits = match.value.filter { it.isDigit() }
            "+91-XXXXXX${digits.takeLast(4)}"
        }
        masked = dobRegex.replace(masked, "****-**-**")
        return masked
    }

    fun maskUid(uid: String?): String {
        if (uid.isNullOrBlank()) return "anon"
        return if (uid.length <= 6) "***" else "${uid.take(3)}***${uid.takeLast(3)}"
    }
}

data class AgeVerificationResult(
    val isValidFormat: Boolean,
    val normalizedDobIso: String = "",
    val ageYears: Int,
    val isAdult: Boolean,
    val isBelowMinimumSupportedAge: Boolean,
    val errorMessage: String? = null
)

object AgeGateValidator {
    const val POLICY_VERSION = "DPDP-2025-v2-18Plus"
    const val MINIMUM_AGE_YEARS = 18

    fun parseAndEvaluateDob(dobRaw: String): AgeVerificationResult {
        val trimmed = dobRaw.trim()
        val isoRegex = Regex("""^(\d{4})[-/](\d{1,2})[-/](\d{1,2})$""")
        val indianRegex = Regex("""^(\d{1,2})[-/](\d{1,2})[-/](\d{4})$""")

        val (year, month, day) = when {
            isoRegex.matches(trimmed) -> {
                val m = isoRegex.matchEntire(trimmed)!!
                Triple(
                    m.groupValues[1].toIntOrNull() ?: 0,
                    m.groupValues[2].toIntOrNull() ?: 0,
                    m.groupValues[3].toIntOrNull() ?: 0
                )
            }
            indianRegex.matches(trimmed) -> {
                val m = indianRegex.matchEntire(trimmed)!!
                Triple(
                    m.groupValues[3].toIntOrNull() ?: 0,
                    m.groupValues[2].toIntOrNull() ?: 0,
                    m.groupValues[1].toIntOrNull() ?: 0
                )
            }
            else -> return AgeVerificationResult(
                isValidFormat = false,
                ageYears = 0,
                isAdult = false,
                isBelowMinimumSupportedAge = false,
                errorMessage = "Enter Date of Birth as DD/MM/YYYY (e.g. 15/05/1995) or YYYY-MM-DD."
            )
        }

        if (month !in 1..12 || day !in 1..31 || year < 1905) {
            return AgeVerificationResult(false, "", 0, false, false, "Please enter a valid calendar Date of Birth.")
        }

        val normalizedIso = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

        val dobCal = Calendar.getInstance().apply {
            isLenient = false
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        try {
            dobCal.time
        } catch (_: Exception) {
            return AgeVerificationResult(false, "", 0, false, false, "That calendar date does not exist.")
        }

        val today = Calendar.getInstance()
        if (dobCal.after(today)) {
            return AgeVerificationResult(false, "", 0, false, false, "Date of Birth cannot be in the future.")
        }

        var age = today.get(Calendar.YEAR) - dobCal.get(Calendar.YEAR)
        val todayMonth = today.get(Calendar.MONTH)
        val dobMonth = dobCal.get(Calendar.MONTH)
        if (todayMonth < dobMonth || (todayMonth == dobMonth && today.get(Calendar.DAY_OF_MONTH) < dobCal.get(Calendar.DAY_OF_MONTH))) {
            age -= 1
        }

        if (age > 120) {
            return AgeVerificationResult(false, "", age, false, false, "Please verify your birth year.")
        }
        if (age < MINIMUM_AGE_YEARS) {
            return AgeVerificationResult(
                isValidFormat = true,
                normalizedDobIso = normalizedIso,
                ageYears = age,
                isAdult = false,
                isBelowMinimumSupportedAge = true,
                errorMessage = "Kisan Mitra is strictly for users aged 18 and above. Users under 18 cannot register."
            )
        }
        return AgeVerificationResult(
            isValidFormat = true,
            normalizedDobIso = normalizedIso,
            ageYears = age,
            isAdult = true,
            isBelowMinimumSupportedAge = false,
            errorMessage = null
        )
    }

    fun formatEpochMillisToDobIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(millis))
    }
}

object DataBreachCompliance {
    fun generateDpbiBreachReport(
        incidentTitle: String,
        detectedAtIso: String,
        affectedCategories: String,
        estimatedUsersAffected: String,
        rootCauseSummary: String,
        containmentActions: String
    ): String {
        val deadlineCal = Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 72)
        }
        val deadlineIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(deadlineCal.time)

        return """
            |============================================================
            |DATA PROTECTION BOARD OF INDIA (DPBI) — BREACH INTIMATION
            |Pursuant to Section 8(6), Digital Personal Data Protection Act, 2023
            |& Rule 7, DPDP Rules 2025 (Mandatory 72-Hour Reporting Window)
            |============================================================
            |
            |1. DATA FIDUCIARY DETAILS
            |   Organization: Kisan Mitra Agritech Platform
            |   Grievance Officer / Contact: ${LegalPolicies.GRIEVANCE_OFFICER_NAME}
            |   Contact Email: ${LegalPolicies.GRIEVANCE_EMAIL}
            |   Web Policies: ${LegalPolicies.DOCS_BASE_URL}
            |
            |2. TIMELINE & 72-HOUR STATUTORY DEADLINE
            |   Breach Detected At: ${detectedAtIso.ifBlank { "Pending timestamp" }}
            |   72-Hr DPBI Filing Deadline: $deadlineIso
            |
            |3. INCIDENT SUMMARY
            |   Title / Vector: ${incidentTitle.ifBlank { "Unauthorized access / Credential exposure" }}
            |   Data Categories Affected: ${affectedCategories.ifBlank { "Profile metadata / Order references" }}
            |   Estimated Data Principals Affected: ${estimatedUsersAffected.ifBlank { "Under forensic assessment" }}
            |
            |4. ROOT CAUSE & TECHNICAL ASSESSMENT
            |   ${SensitiveDataMasker.mask(rootCauseSummary.ifBlank { "Investigation active; raw PII masked per security policy." })}
            |
            |5. CONTAINMENT & REMEDIATION MEASURES
            |   ${containmentActions.ifBlank { "- Revoked compromised API tokens/sessions\n   - Audited Firestore security rules & App Check enforcement\n   - Initiated Data Principal notification" }}
            |
            |6. DATA PRINCIPAL NOTIFICATION CHECKLIST
            |   [ ] Notify each affected user in clear local language without delay
            |   [ ] Specify what data was impacted and steps user should take (e.g. revoke Google session)
            |   [ ] Submit formal Part-A notice within 6 hours (CERT-In) & full DPBI report within 72 hours
        """.trimMargin()
    }
}

object LegalPolicies {
    const val GRIEVANCE_OFFICER_NAME = "Bishwajeet Nayak (Developer & Grievance Contact)"
    const val GRIEVANCE_EMAIL = "bishwajeetnayak09@gmail.com"
    const val GRIEVANCE_SLA = "Tickets are reviewed manually by the developer. You can also email the grievance officer directly for faster follow-up."

    const val DOCS_BASE_URL = "https://bishwajeetnayak09-afk.github.io/kisan-mitra-v3/"
    const val PRIVACY_POLICY_URL = "https://bishwajeetnayak09-afk.github.io/kisan-mitra-v3/privacy-policy.html"
    const val ACCOUNT_DELETION_URL = "https://bishwajeetnayak09-afk.github.io/kisan-mitra-v3/delete-account.html"

    val privacyPolicySummary = """
        • Data Minimization (DPDP Act 2023): Kisan Mitra collects only your Google Sign-In ID/name, self-declared 18+ age confirmation (age in years only; full date of birth is not stored), state/district, farm/business details, crop listings (with optional crop photo uploaded to Firebase Storage), optional farmer call phone number (shared ONLY with a buyer whose order you accept), buyer demands, direct order request records, AI feedback reports, grievance tickets, and user-selected leaf photos/prompts sent to Gemini AI.
        • 18+ Only Platform: Kisan Mitra is restricted to users aged 18 and above. Users who enter a date of birth under 18 during onboarding are blocked before a profile is stored, and no minor data is collected.
        • No Third-Party Analytics or Ads: Kisan Mitra does not bundle any analytics SDK, session replay tool, or advertising tracker.
        • Access, Export & Deletion: You can view, export your personal data as JSON, opt out of buyer calls anytime, or permanently erase your account (after Google re-verification) from Profile > Privacy & Data Rights or $ACCOUNT_DELETION_URL.
        • Full Online Policy: $PRIVACY_POLICY_URL
        • Security Safeguards: All Firestore and Storage access uses Firebase Authentication & security rules; AI calls use Firebase App Check; diagnostic logs redact emails, phone numbers, OTPs, and DOBs.
    """.trimIndent()

    val termsSummary = """
        • Not a Government App: Kisan Mitra is an independent platform and is not affiliated with any government agency. Always verify scheme eligibility on official portals before applying.
        • Direct Off-App Payment: Kisan Mitra connects farmers directly with consumers and wholesale buyers at 0% platform fee. All pricing, delivery, and payments happen directly between the buyer and farmer, outside the app.
        • No In-App Payments: Kisan Mitra does not collect, hold, or transfer money on behalf of buyers or farmers.
        • Order Request Workflow: Buyers send order requests; farmers can accept, reject, or mark them dispatched; buyers can cancel before dispatch or confirm delivery.
        • Zero Dark Patterns (CCPA Guidelines 2023): No forced bundling, no pre-ticked add-ons, and no recurring paid plans.
    """.trimIndent()
}
