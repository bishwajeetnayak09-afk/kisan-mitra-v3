package com.example

import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.model.MandiPriceQuote
import com.example.model.OrderTransaction
import com.example.model.isValidDatedMandiQuote
import com.example.model.isValidPhoneNumber
import com.example.model.normalizePhoneNumber
import com.example.model.shouldShowCallFarmer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4LayoutAndPrivacyUnitTest {

    @Test
    fun mandiQuote_validDatedAgmarknetQuoteIsAccepted() {
        val quote = MandiPriceQuote(
            commodity = "Wheat",
            variety = "Lokwan",
            market = "Indore APMC",
            district = "Indore",
            state = "Madhya Pradesh",
            arrivalDate = "15/02/2026",
            minPricePerQuintal = 2400.0,
            maxPricePerQuintal = 2650.0,
            modalPricePerQuintal = 2550.0,
            sourceName = "AGMARKNET (data.gov.in)",
            sourceUrl = "https://data.gov.in/resource/9ef84268-d588-465a-a308-a864a43d0070"
        )
        assertTrue(isValidDatedMandiQuote(quote))
        assertEquals(25.5, quote.modalPricePerKg, 0.001)
    }

    @Test
    fun mandiQuote_missingDateOrInvalidSourceIsRejectedSoCardHides() {
        val validBase = MandiPriceQuote(
            commodity = "Onion",
            market = "Lasalgaon",
            district = "Nashik",
            state = "Maharashtra",
            arrivalDate = "2026-02-15",
            modalPricePerQuintal = 1800.0,
            sourceName = "AGMARKNET (data.gov.in)",
            sourceUrl = "https://data.gov.in/resource/9ef84268-d588-465a-a308-a864a43d0070"
        )
        assertTrue(isValidDatedMandiQuote(validBase))

        assertFalse(isValidDatedMandiQuote(validBase.copy(arrivalDate = "")))
        assertFalse(isValidDatedMandiQuote(validBase.copy(arrivalDate = "Today")))
        assertFalse(isValidDatedMandiQuote(validBase.copy(modalPricePerQuintal = 0.0)))
        assertFalse(isValidDatedMandiQuote(validBase.copy(sourceName = "")))
        assertFalse(isValidDatedMandiQuote(validBase.copy(sourceUrl = "http://insecure.example")))
        assertFalse(isValidDatedMandiQuote(validBase.copy(commodity = "")))
    }

    @Test
    fun callFarmer_shownOnlyToBuyerOnAcceptedOrDispatchedWithValidPhone() {
        val acceptedWithPhone = OrderTransaction(
            id = "o1",
            buyerId = "buyer1",
            farmerId = "farmer1",
            farmerPhone = "+919876543210",
            orderStatus = "accepted"
        )
        assertTrue(shouldShowCallFarmer(acceptedWithPhone, isBuyerForOrder = true))
        assertTrue(shouldShowCallFarmer(acceptedWithPhone.copy(orderStatus = "dispatched"), isBuyerForOrder = true))

        // Hidden for farmer viewing the order
        assertFalse(shouldShowCallFarmer(acceptedWithPhone, isBuyerForOrder = false))

        // Hidden for all non-accepted statuses even if phone was somehow populated
        listOf("requested", "rejected", "cancelled", "delivered").forEach { status ->
            assertFalse(
                "Call farmer must be hidden when status=$status",
                shouldShowCallFarmer(acceptedWithPhone.copy(orderStatus = status), isBuyerForOrder = true)
            )
        }

        // Hidden when farmer did not opt in or phone is invalid
        assertFalse(shouldShowCallFarmer(acceptedWithPhone.copy(farmerPhone = ""), isBuyerForOrder = true))
        assertFalse(shouldShowCallFarmer(acceptedWithPhone.copy(farmerPhone = "12345"), isBuyerForOrder = true))
    }

    @Test
    fun phoneNormalization_andValidation() {
        assertEquals("+919876543210", normalizePhoneNumber(" +91 98765-43210 "))
        assertEquals("9876543210", normalizePhoneNumber("98765 43210"))
        assertTrue(isValidPhoneNumber("+91 98765-43210"))
        assertTrue(isValidPhoneNumber("9876543210"))
        assertFalse(isValidPhoneNumber("123456789"))
        assertFalse(isValidPhoneNumber(""))
    }

    @Test
    fun allTenLanguages_havePhase4StringsAndAiDisclaimer() {
        val en = stringsFor(AppLanguage.ENGLISH)
        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            val fields = listOf(
                s.sellCropBtn,
                s.checkLeafBtn,
                s.schemesForYouTitle,
                s.myOrderRequestsTitle,
                s.viewAllBtn,
                s.datedMandiPricesTitle,
                s.sourceLabel,
                s.dateLabel,
                s.sellCropTitle,
                s.stepOfThree(1),
                s.stepCropAndPhoto,
                s.stepQtyAndPrice,
                s.stepReview,
                s.addCropPhotoBtn,
                s.changeCropPhotoBtn,
                s.removePhotoBtn,
                s.photoOptionalHint,
                s.nextStepBtn,
                s.backStepBtn,
                s.publishListingBtn,
                s.allowBuyerCallsTitle,
                s.allowBuyerCallsSub,
                s.farmerPhoneLabel,
                s.farmerPhoneHint,
                s.invalidPhoneError,
                s.callFarmerBtn,
                s.aiOfficerAdviceDisclaimer
            )
            fields.forEach { value ->
                assertTrue("Empty Phase 4 string in ${lang.code}", value.isNotBlank())
            }
            if (lang != AppLanguage.ENGLISH) {
                assertTrue(
                    "AI officer disclaimer should be translated for ${lang.code}",
                    s.aiOfficerAdviceDisclaimer != en.aiOfficerAdviceDisclaimer
                )
                assertTrue(
                    "Sell crop label should be translated for ${lang.code}",
                    s.sellCropBtn != en.sellCropBtn
                )
                assertTrue(
                    "Call farmer label should be translated for ${lang.code}",
                    s.callFarmerBtn != en.callFarmerBtn
                )
            }
        }
    }
}
