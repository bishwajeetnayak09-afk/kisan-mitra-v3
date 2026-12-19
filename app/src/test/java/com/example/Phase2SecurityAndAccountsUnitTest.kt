package com.example

import com.example.compliance.AgeGateValidator
import com.example.compliance.LegalPolicies
import com.example.data.AccountDeletionStage
import com.example.data.computeOrderDeletionPlan
import com.example.data.computeRestoredListingState
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.model.ConsentProofRecord
import com.example.model.UserProfile
import com.example.ui.AccountDeletionUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class Phase2SecurityAndAccountsUnitTest {

    @Test
    fun ageGate_enforcesExact18YearBoundary() {
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        // Exactly 18 years old today -> allowed
        cal.add(Calendar.YEAR, -18)
        val exactly18 = AgeGateValidator.parseAndEvaluateDob(sdf.format(cal.time))
        assertTrue(exactly18.isValidFormat)
        assertTrue(exactly18.isAdult)
        assertFalse(exactly18.isBelowMinimumSupportedAge)
        assertEquals(18, exactly18.ageYears)

        // 17 years, 364 days old (birthday tomorrow) -> blocked
        val calMinor = Calendar.getInstance().apply {
            add(Calendar.YEAR, -18)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        val under18ByOneDay = AgeGateValidator.parseAndEvaluateDob(sdf.format(calMinor.time))
        assertTrue(under18ByOneDay.isValidFormat)
        assertFalse(under18ByOneDay.isAdult)
        assertTrue(under18ByOneDay.isBelowMinimumSupportedAge)
        assertEquals(17, under18ByOneDay.ageYears)
        assertNotNull(under18ByOneDay.errorMessage)
    }

    @Test
    fun models_defaultToSelfDeclaredAdultWithoutMinorOrGuardianFields() {
        val profile = UserProfile(userId = "u1", displayName = "Ramesh")
        assertEquals("self_declared_adult", profile.consentStatus)
        assertTrue(profile.isAdultConfirmed)
        assertTrue(profile.ageYears >= 18)

        val consent = ConsentProofRecord(userId = "u1")
        assertEquals("adult", consent.subjectType)
        assertTrue(consent.isAdultConfirmed)
        assertEquals("self_declared_18_plus", consent.verificationMethod)
        assertTrue(consent.ageYearsAtConsent >= 18)
    }

    @Test
    fun privacyPolicySummary_states18PlusOnlyWithNoMinorData() {
        assertTrue(LegalPolicies.privacyPolicySummary.contains("18+ Only Platform"))
        assertTrue(LegalPolicies.privacyPolicySummary.contains("no minor data is collected"))
        assertFalse(LegalPolicies.privacyPolicySummary.contains("Verifiable Parental Consent"))
    }

    @Test
    fun accountDeletionStages_capturePartialFirestoreAndAuthFailuresDistinctly() {
        val partialFs = AccountDeletionStage.PartialFirestoreFailure(
            completedSteps = listOf("Saved schemes", "Consent proof records"),
            failedStep = "Crop listings",
            errorMessage = "Network timeout"
        )
        assertEquals(2, partialFs.completedSteps.size)
        assertEquals("Crop listings", partialFs.failedStep)

        val authFail = AccountDeletionStage.AuthFailureAfterFirestoreCleanup(
            requiresReauth = true,
            errorMessage = "Recent login required"
        )
        assertTrue(authFail.requiresReauth)

        val uiState: AccountDeletionUiState = AccountDeletionUiState.AuthFailureAfterFirestoreCleanup(
            requiresReauth = authFail.requiresReauth,
            errorMessage = authFail.errorMessage
        )
        assertTrue(uiState is AccountDeletionUiState.AuthFailureAfterFirestoreCleanup)
    }

    @Test
    fun allSupportedLanguages_haveCompletePhase2Strings_andNoParentalOrMinorTerms() {
        val forbiddenTerms = listOf(
            "parental",
            "guardian",
            "abhibhavak",
            "पालक",
            "सरपरस्त",
            "অভিভাবক",
            "பெற்றோர்",
            "తల్లిదండ్రుల",
            "ಪೋಷಕ"
        )

        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            val fields = listOf(
                s.dobFieldLabel,
                s.dobFieldPlaceholder,
                s.ageGateVerifiedMessage(25),
                s.ageGateUnder18BlockedError,
                s.ageGateRequiredError,
                s.onboardingFieldsRequiredError,
                s.ageGateBadgeLabel(25),
                s.deleteAccountBtn,
                s.deleteAccountConfirmTitle,
                s.deleteAccountConfirmBody,
                s.verifyAndDeleteBtn,
                s.deletingAccountTitle,
                s.deletingAccountBody,
                s.deletionPartialTitle,
                s.deletionPartialFirestoreBody("Crop listings", "Network error"),
                s.deletionPartialAuthBody("Recent login required"),
                s.retryDeletionBtn,
                s.verifyAndRetryDeleteBtn,
                s.orderAcceptedStockUpdatedMsg,
                s.orderAutoRejectedLowStockMsg
            )

            fields.forEach { value ->
                assertTrue("Blank Phase 2 translation in $lang", value.isNotBlank())
                forbiddenTerms.forEach { term ->
                    assertFalse(
                        "Found forbidden minor/guardian term '$term' in $lang: $value",
                        value.contains(term, ignoreCase = true)
                    )
                }
            }
            assertTrue(
                "deleteAccountConfirmBody in $lang should mention Deleted user anonymization",
                s.deleteAccountConfirmBody.contains("Deleted user")
            )
        }
    }

    @Test
    fun computeRestoredListingState_reopensSoldOutAndPreservesActiveOrPaused() {
        val fromSoldOut = computeRestoredListingState(
            currentAvailableKg = 0L,
            currentStatus = "sold_out",
            restoreQtyKg = 250L
        )
        assertEquals(250L, fromSoldOut.availableKg)
        assertEquals("active", fromSoldOut.status)

        val fromActive = computeRestoredListingState(
            currentAvailableKg = 600L,
            currentStatus = "active",
            restoreQtyKg = 400L
        )
        assertEquals(1000L, fromActive.availableKg)
        assertEquals("active", fromActive.status)

        val fromPaused = computeRestoredListingState(
            currentAvailableKg = 200L,
            currentStatus = "paused",
            restoreQtyKg = 100L
        )
        assertEquals(300L, fromPaused.availableKg)
        assertEquals("paused", fromPaused.status)
    }

    @Test
    fun computeOrderDeletionPlan_handlesBuyerAndFarmerOrdersAcrossAllStatusesAndRetries() {
        // Buyer deleting: requested -> cancelled (no stock restore)
        val buyerReq = computeOrderDeletionPlan(
            deletingUid = "buyer_1",
            buyerId = "buyer_1",
            farmerId = "farmer_1",
            currentStatus = "requested",
            buyerName = "Anita",
            farmerName = "Ramesh",
            deliveryLocation = "Pune APMC",
            listingId = "listing_1",
            quantityKg = 200L
        )
        assertTrue(buyerReq.shouldUpdateOrder)
        assertFalse(buyerReq.shouldCheckListingStockRestore)
        assertEquals("cancelled", buyerReq.nextOrderStatus)
        assertEquals("Deleted user", buyerReq.anonymizedBuyerName)
        assertNull(buyerReq.anonymizedFarmerName)
        assertEquals("", buyerReq.clearedDeliveryLocation)

        // Buyer deleting: accepted -> cancelled WITH stock restore
        val buyerAcc = computeOrderDeletionPlan(
            deletingUid = "buyer_1",
            buyerId = "buyer_1",
            farmerId = "farmer_1",
            currentStatus = "accepted",
            buyerName = "Anita",
            farmerName = "Ramesh",
            deliveryLocation = "Pune APMC",
            listingId = "listing_1",
            quantityKg = 200L
        )
        assertTrue(buyerAcc.shouldUpdateOrder)
        assertTrue(buyerAcc.shouldCheckListingStockRestore)
        assertEquals("cancelled", buyerAcc.nextOrderStatus)
        assertEquals("Deleted user", buyerAcc.anonymizedBuyerName)
        assertEquals("", buyerAcc.clearedDeliveryLocation)

        // Buyer deleting: dispatched -> cancelled WITHOUT stock restore
        val buyerDisp = computeOrderDeletionPlan(
            deletingUid = "buyer_1",
            buyerId = "buyer_1",
            farmerId = "farmer_1",
            currentStatus = "dispatched",
            buyerName = "Anita",
            farmerName = "Ramesh",
            deliveryLocation = "Pune APMC",
            listingId = "listing_1",
            quantityKg = 200L
        )
        assertTrue(buyerDisp.shouldUpdateOrder)
        assertFalse(buyerDisp.shouldCheckListingStockRestore)
        assertEquals("cancelled", buyerDisp.nextOrderStatus)
        assertEquals("Deleted user", buyerDisp.anonymizedBuyerName)
        assertEquals("", buyerDisp.clearedDeliveryLocation)

        // Buyer deleting: delivered/rejected/cancelled -> keeps status, no stock restore, anonymizes & clears deliveryLocation
        listOf("delivered", "rejected", "cancelled").forEach { status ->
            val plan = computeOrderDeletionPlan(
                deletingUid = "buyer_1",
                buyerId = "buyer_1",
                farmerId = "farmer_1",
                currentStatus = status,
                buyerName = "Anita",
                farmerName = "Ramesh",
                deliveryLocation = "Pune APMC",
                listingId = "listing_1",
                quantityKg = 200L
            )
            assertTrue(plan.shouldUpdateOrder)
            assertFalse(plan.shouldCheckListingStockRestore)
            assertEquals(status, plan.nextOrderStatus)
            assertEquals("Deleted user", plan.anonymizedBuyerName)
            assertEquals("", plan.clearedDeliveryLocation)
        }

        // Buyer retry idempotency: already Deleted user + "" + cancelled -> skip
        val buyerRetry = computeOrderDeletionPlan(
            deletingUid = "buyer_1",
            buyerId = "buyer_1",
            farmerId = "farmer_1",
            currentStatus = "cancelled",
            buyerName = "Deleted user",
            farmerName = "Ramesh",
            deliveryLocation = "",
            listingId = "listing_1",
            quantityKg = 200L
        )
        assertFalse(buyerRetry.shouldUpdateOrder)
        assertFalse(buyerRetry.shouldCheckListingStockRestore)

        // Farmer deleting: accepted -> cancelled + stock restore + farmerName Deleted user, buyer location untouched
        val farmerAcc = computeOrderDeletionPlan(
            deletingUid = "farmer_1",
            buyerId = "buyer_1",
            farmerId = "farmer_1",
            currentStatus = "accepted",
            buyerName = "Anita",
            farmerName = "Ramesh",
            deliveryLocation = "Pune APMC",
            listingId = "listing_1",
            quantityKg = 200L
        )
        assertTrue(farmerAcc.shouldUpdateOrder)
        assertTrue(farmerAcc.shouldCheckListingStockRestore)
        assertEquals("cancelled", farmerAcc.nextOrderStatus)
        assertNull(farmerAcc.anonymizedBuyerName)
        assertEquals("Deleted user", farmerAcc.anonymizedFarmerName)
        assertNull(farmerAcc.clearedDeliveryLocation)

        // Farmer deleting: dispatched -> cancelled WITHOUT stock restore + farmerName Deleted user
        val farmerDisp = computeOrderDeletionPlan(
            deletingUid = "farmer_1",
            buyerId = "buyer_1",
            farmerId = "farmer_1",
            currentStatus = "dispatched",
            buyerName = "Anita",
            farmerName = "Ramesh",
            deliveryLocation = "Pune APMC",
            listingId = "listing_1",
            quantityKg = 200L
        )
        assertTrue(farmerDisp.shouldUpdateOrder)
        assertFalse(farmerDisp.shouldCheckListingStockRestore)
        assertEquals("cancelled", farmerDisp.nextOrderStatus)
        assertNull(farmerDisp.anonymizedBuyerName)
        assertEquals("Deleted user", farmerDisp.anonymizedFarmerName)
        assertNull(farmerDisp.clearedDeliveryLocation)

        // Farmer retry idempotency: already Deleted user + delivered -> skip
        val farmerRetry = computeOrderDeletionPlan(
            deletingUid = "farmer_1",
            buyerId = "buyer_1",
            farmerId = "farmer_1",
            currentStatus = "delivered",
            buyerName = "Anita",
            farmerName = "Deleted user",
            deliveryLocation = "Pune APMC",
            listingId = "listing_1",
            quantityKg = 200L
        )
        assertFalse(farmerRetry.shouldUpdateOrder)
    }
}
