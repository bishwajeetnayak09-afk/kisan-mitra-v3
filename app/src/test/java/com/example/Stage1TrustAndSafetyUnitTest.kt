package com.example

import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.model.BuyerDemand
import com.example.model.CropListing
import com.example.model.FarmerRatingStats
import com.example.model.ListingCreateOutcome
import com.example.model.OrderTransaction
import com.example.model.computeUpdatedFarmerRatingStats
import com.example.model.filterDemandsForBlockedUsers
import com.example.model.filterListingsForBlockedUsers
import com.example.model.filterOrdersForBlockedUsers
import com.example.model.isOrderCounterpartyBlocked
import com.example.model.orderCounterpartyId
import com.example.model.shouldShowCallFarmer
import com.example.model.validateRatingSubmission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage1TrustAndSafetyUnitTest {

    @Test
    fun computeUpdatedFarmerRatingStats_calculatesFirstAndSubsequentAverages() {
        val first = computeUpdatedFarmerRatingStats(
            existing = null,
            farmerId = "farmer_1",
            stars = 5,
            orderId = "ord_1"
        )
        assertEquals("farmer_1", first.id)
        assertEquals("farmer_1", first.farmerId)
        assertEquals(5L, first.ratingSum)
        assertEquals(1L, first.ratingCount)
        assertEquals(5.0, first.averageRating, 0.001)
        assertEquals("ord_1", first.lastRatingOrderId)

        val second = computeUpdatedFarmerRatingStats(
            existing = first,
            farmerId = "farmer_1",
            stars = 4,
            orderId = "ord_2"
        )
        assertEquals(9L, second.ratingSum)
        assertEquals(2L, second.ratingCount)
        assertEquals(4.5, second.averageRating, 0.001)
        assertEquals("ord_2", second.lastRatingOrderId)

        val third = computeUpdatedFarmerRatingStats(
            existing = FarmerRatingStats(farmerId = "farmer_1", ratingSum = 10L, ratingCount = 3L),
            farmerId = "farmer_1",
            stars = 4,
            orderId = "ord_3"
        )
        assertEquals(14L, third.ratingSum)
        assertEquals(4L, third.ratingCount)
        assertEquals(3.5, third.averageRating, 0.001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun computeUpdatedFarmerRatingStats_rejectsOutOfRangeStars() {
        computeUpdatedFarmerRatingStats(
            existing = null,
            farmerId = "farmer_1",
            stars = 6,
            orderId = "ord_1"
        )
    }

    @Test
    fun validateRatingSubmission_enforcesBuyerDeliveredOnceAndLimits() {
        val deliveredOrder = OrderTransaction(
            id = "ord_1",
            buyerId = "buyer_1",
            farmerId = "farmer_1",
            orderStatus = "delivered",
            buyerRating = 0
        )

        assertNull(validateRatingSubmission("buyer_1", deliveredOrder, stars = 5, comment = "Fresh wheat!"))
        assertNotNull(validateRatingSubmission("farmer_1", deliveredOrder, stars = 5, comment = ""))
        assertNotNull(validateRatingSubmission("other_user", deliveredOrder, stars = 5, comment = ""))
        assertNotNull(validateRatingSubmission("buyer_1", deliveredOrder.copy(orderStatus = "dispatched"), stars = 5, comment = ""))
        assertNotNull(validateRatingSubmission("buyer_1", deliveredOrder.copy(buyerRating = 4), stars = 5, comment = ""))
        assertNotNull(validateRatingSubmission("buyer_1", deliveredOrder, stars = 0, comment = ""))
        assertNotNull(validateRatingSubmission("buyer_1", deliveredOrder, stars = 6, comment = ""))
        assertNotNull(validateRatingSubmission("buyer_1", deliveredOrder, stars = 4, comment = "a".repeat(301)))
    }

    @Test
    fun blockedUserFiltering_hidesListingsDemandsAndNewRequestsButKeepsOngoingOrders() {
        val blocked = setOf("bad_user")

        val listings = listOf(
            CropListing(id = "l1", farmerId = "bad_user", cropName = "Wheat"),
            CropListing(id = "l2", farmerId = "good_user", cropName = "Onion")
        )
        val filteredListings = filterListingsForBlockedUsers(listings, blocked)
        assertEquals(listOf("l2"), filteredListings.map { it.id })

        val demands = listOf(
            BuyerDemand(id = "d1", buyerId = "bad_user", cropName = "Rice"),
            BuyerDemand(id = "d2", buyerId = "good_buyer", cropName = "Corn")
        )
        val filteredDemands = filterDemandsForBlockedUsers(demands, blocked)
        assertEquals(listOf("d2"), filteredDemands.map { it.id })

        val orders = listOf(
            OrderTransaction(id = "o_req", buyerId = "bad_user", farmerId = "me", orderStatus = "requested"),
            OrderTransaction(id = "o_acc", buyerId = "me", farmerId = "bad_user", orderStatus = "accepted", farmerPhone = "+919876543210"),
            OrderTransaction(id = "o_disp", buyerId = "me", farmerId = "bad_user", orderStatus = "dispatched", farmerPhone = "+919876543210"),
            OrderTransaction(id = "o_del", buyerId = "me", farmerId = "bad_user", orderStatus = "delivered"),
            OrderTransaction(id = "o_good_req", buyerId = "good_user", farmerId = "me", orderStatus = "requested")
        )
        val visibleOrders = filterOrdersForBlockedUsers(orders, currentUserId = "me", blockedUserIds = blocked)
        assertEquals(listOf("o_acc", "o_disp", "o_del", "o_good_req"), visibleOrders.map { it.id })

        val acceptedFromBlocked = orders[1]
        assertEquals("bad_user", orderCounterpartyId(acceptedFromBlocked, "me"))
        assertTrue(isOrderCounterpartyBlocked(acceptedFromBlocked, "me", blocked))
        assertFalse(shouldShowCallFarmer(acceptedFromBlocked, isBuyerForOrder = true, isCounterpartyBlocked = true))
        assertTrue(shouldShowCallFarmer(acceptedFromBlocked, isBuyerForOrder = true, isCounterpartyBlocked = false))
    }

    @Test
    fun listingCreateOutcome_tracksSparkPhotoFallbackState() {
        val fallback = ListingCreateOutcome(
            listingId = "l_spark",
            photoRequested = true,
            photoUploaded = false,
            photoFallbackUsed = true
        )
        assertTrue(fallback.photoRequested)
        assertFalse(fallback.photoUploaded)
        assertTrue(fallback.photoFallbackUsed)
    }

    @Test
    fun allTenLanguages_haveStage1StringsTranslatedAndNoForbiddenTerms() {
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
        val en = stringsFor(AppLanguage.ENGLISH)

        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            val fields = listOf(
                s.photoUnavailableListingSavedMsg("Wheat"),
                s.rateFarmerBtn,
                s.rateFarmerTitle,
                s.rateFarmerSubtitle("Ramesh"),
                s.ratingStarsLabel(5),
                s.ratingCommentLabel,
                s.submitRatingBtn,
                s.ratingSubmittedMsg,
                s.ratedBadgeLabel(4),
                s.farmerRatingPillLabel("4.8", 12L),
                s.moreActionsDesc,
                s.reportListingAction,
                s.reportDemandAction,
                s.reportOrderAction,
                s.reportUserAction,
                s.reportDialogTitle,
                s.reportReasonLabel,
                s.reasonInappropriate,
                s.reasonMisleading,
                s.reasonScamFraud,
                s.reasonHarassment,
                s.reasonOther,
                s.reportDetailsLabel,
                s.submitReportBtn,
                s.reportSubmittedMsg,
                s.blockUserAction,
                s.blockUserConfirmTitle("Suresh"),
                s.blockUserConfirmBody("Suresh"),
                s.confirmBlockBtn,
                s.userBlockedMsg("Suresh"),
                s.blockedUserBadge,
                s.blockedUsersTitle,
                s.blockedUsersSubtitle,
                s.noBlockedUsersText,
                s.unblockUserBtn,
                s.userUnblockedMsg("Suresh"),
                s.manageBlockedUsersBtn
            )

            fields.forEach { value ->
                assertTrue("Empty Stage 1 string in ${lang.code}", value.isNotBlank())
                forbiddenTerms.forEach { term ->
                    assertFalse(
                        "Found forbidden minor/guardian term '$term' in ${lang.code}: $value",
                        value.contains(term, ignoreCase = true)
                    )
                }
            }

            if (lang != AppLanguage.ENGLISH) {
                assertTrue("rateFarmerBtn should be localized for ${lang.code}", s.rateFarmerBtn != en.rateFarmerBtn)
                assertTrue("reportListingAction should be localized for ${lang.code}", s.reportListingAction != en.reportListingAction)
                assertTrue("blockUserAction should be localized for ${lang.code}", s.blockUserAction != en.blockUserAction)
                assertTrue(
                    "photoUnavailableListingSavedMsg should be localized for ${lang.code}",
                    s.photoUnavailableListingSavedMsg("Wheat") != en.photoUnavailableListingSavedMsg("Wheat")
                )
            }
        }
    }
}
