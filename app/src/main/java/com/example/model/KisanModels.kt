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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)
}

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
    val participantIds: List<String> = emptyList(),
    val listingId: String = "",
    val cropName: String = "",
    val quantityKg: Long = 0L,
    val pricePerKg: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paymentMethod: String = "UPI",
    val paymentRefId: String = "",
    val paymentStatus: String = "escrow_held",
    val orderStatus: String = "confirmed",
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
    val officialPortal: String
)

data class MandiHubInfo(
    val name: String,
    val stateRegion: String,
    val district: String,
    val keyCrops: String,
    val benchmarkNote: String
)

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
