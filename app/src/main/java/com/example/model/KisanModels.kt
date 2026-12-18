package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val value: String, val label: String) {
    FARMER("farmer", "Farmer (Kisan)"),
    BUYER("buyer", "Buyer / Wholesaler");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: FARMER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = UserRole.FARMER.value,
    val stateRegion: String = "",
    val district: String = "",
    val farmOrBusinessName: String = "",
    val primaryCrops: String = "",
    val phoneNumber: String = "",
    val allowBuyerCalls: Boolean = false,
    val dobIso: String = "",
    val ageYears: Int = 18,
    val consentStatus: String = "verified_adult",
    val consentPolicyVersion: String = "DPDP-2025-v2-18Plus",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class ConsentProofRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectType: String = "adult",
    val dobIso: String = "",
    val ageYearsAtConsent: Int = 18,
    val verificationMethod: String = "self_attested_dob",
    val consentScope: String = "account_and_marketplace",
    val policyVersion: String = "DPDP-2025-v2-18Plus",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GrievanceTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "Privacy / DPDP",
    val subject: String = "",
    val description: String = "",
    val status: String = "submitted",
    val slaTarget: String = "Ack 24h / Resolve 15d",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedScheme(
    @DocumentId val id: String = "",
    val schemeId: String = "",
    val title: String = "",
    val category: String = "",
    val stateRegion: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CropListing(
    @DocumentId val id: String = "",
    val farmerId: String = "",
    val farmerName: String = "",
    val cropName: String = "",
    val category: String = "Grains",
    val variety: String = "",
    val stateRegion: String = "",
    val district: String = "",
    val mandiHub: String = "",
    val pricePerKg: Double = 0.0,
    val availableKg: Long = 0L,
    val minOrderKg: Long = 10L,
    val qualityGrade: String = "Grade A",
    val harvestWindow: String = "Ready Now",
    val organic: Boolean = false,
    val status: String = "active",
    val photoUrl: String = "",
    val photoStoragePath: String = "",
    val lastStockOrderId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BuyerDemand(
    @DocumentId val id: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val businessName: String = "",
    val cropName: String = "",
    val category: String = "Grains",
    val requiredKg: Long = 0L,
    val targetPricePerKg: Double = 0.0,
    val stateRegion: String = "",
    val mandiHub: String = "",
    val notes: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderTransaction(
    @DocumentId val id: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val farmerId: String = "",
    val farmerName: String = "",
    val farmerPhone: String = "",
    val participantIds: List<String> = emptyList(),
    val listingId: String = "",
    val cropName: String = "",
    val quantityKg: Long = 0L,
    val pricePerKg: Double = 0.0,
    val totalAmount: Double = 0.0,
    val orderStatus: String = "requested",
    val deliveryLocation: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class GovernmentScheme(
    val id: String,
    val title: String,
    val ministryOrDept: String,
    val category: String,
    val stateRegion: String,
    val subsidySummary: String,
    val description: String,
    val eligibility: List<String>,
    val documentsNeeded: List<String>,
    val howToApply: String,
    val officialPortal: String,
    val officialSourceUrl: String,
    val lastCheckedDate: String,
    val isSourceVerified: Boolean
)

data class MandiHubInfo(
    val name: String,
    val stateRegion: String,
    val district: String,
    val keyCrops: String,
    val benchmarkNote: String
)

@Keep
data class MandiPriceQuote(
    val commodity: String = "",
    val variety: String = "",
    val market: String = "",
    val district: String = "",
    val state: String = "",
    val arrivalDate: String = "",
    val minPricePerQuintal: Double = 0.0,
    val maxPricePerQuintal: Double = 0.0,
    val modalPricePerQuintal: Double = 0.0,
    val sourceName: String = "",
    val sourceUrl: String = ""
) {
    val modalPricePerKg: Double
        get() = modalPricePerQuintal / 100.0
}

private val MANDI_ARRIVAL_DATE_REGEX = Regex("""^(\d{2}/\d{2}/\d{4}|\d{4}-\d{2}-\d{2})$""")
private val VALID_PHONE_REGEX = Regex("""^\+?[0-9]{10,15}$""")

fun isValidDatedMandiQuote(quote: MandiPriceQuote): Boolean =
    quote.commodity.isNotBlank() &&
        quote.market.isNotBlank() &&
        quote.state.isNotBlank() &&
        quote.modalPricePerQuintal > 0.0 &&
        MANDI_ARRIVAL_DATE_REGEX.matches(quote.arrivalDate.trim()) &&
        quote.sourceName.isNotBlank() &&
        quote.sourceUrl.startsWith("https://")

fun normalizePhoneNumber(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val hasPlus = trimmed.startsWith("+")
    val digits = trimmed.filter { it.isDigit() }
    return if (hasPlus) "+$digits" else digits
}

fun isValidPhoneNumber(raw: String): Boolean =
    VALID_PHONE_REGEX.matches(normalizePhoneNumber(raw))

fun shouldShowCallFarmer(order: OrderTransaction, isBuyerForOrder: Boolean): Boolean =
    isBuyerForOrder &&
        order.orderStatus in setOf("accepted", "dispatched") &&
        isValidPhoneNumber(order.farmerPhone)

data class CropDiseaseReport(
    val diseaseName: String,
    val confidenceLevel: String,
    val severity: String,
    val symptomsObserved: String,
    val organicTreatment: List<String>,
    val chemicalTreatment: List<String>,
    val preventiveSteps: List<String>,
    val urgentAction: String
)

data class HarvestAdviceReport(
    val cropName: String,
    val optimalHarvestWindow: String,
    val readinessIndicators: List<String>,
    val postHarvestStorageTips: List<String>,
    val recommendedWholesaleMarkets: List<String>,
    val estimatedFairPriceRange: String,
    val directBuyerPitch: String
)
