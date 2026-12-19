package com.example

import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.model.CropListing
import com.example.model.OrderTransaction
import com.example.notifications.ShareAndCallIntents
import com.example.notifications.computeOrderAlertEvents
import com.example.notifications.decodeOrderStatuses
import com.example.notifications.encodeOrderStatuses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage2OrderAlertsAndSharingUnitTest {

    @Test
    fun firstSyncDoesNotEmitHistoricalAlerts() {
        val orders = listOf(
            OrderTransaction(
                id = "ord1",
                farmerId = "farmerA",
                buyerId = "buyerB",
                buyerName = "Ravi",
                cropName = "Wheat",
                quantityKg = 100,
                orderStatus = "requested"
            )
        )
        val events = computeOrderAlertEvents(
            currentUserId = "farmerA",
            orders = orders,
            previousStatuses = emptyMap(),
            isSeeded = false,
            farmerAlertsEnabled = true,
            buyerAlertsEnabled = true
        )
        assertTrue(events.isEmpty())
    }

    @Test
    fun farmerAlertFiresForNewUnblockedRequestOnlyAndRespectsToggle() {
        val orders = listOf(
            OrderTransaction(
                id = "ord_new",
                farmerId = "farmerA",
                buyerId = "buyerOk",
                buyerName = "Sita Traders",
                cropName = "Onion",
                quantityKg = 250,
                orderStatus = "requested"
            ),
            OrderTransaction(
                id = "ord_blocked",
                farmerId = "farmerA",
                buyerId = "buyerBlocked",
                buyerName = "Blocked Co",
                cropName = "Potato",
                quantityKg = 100,
                orderStatus = "requested"
            ),
            OrderTransaction(
                id = "ord_seen",
                farmerId = "farmerA",
                buyerId = "buyerOk",
                buyerName = "Sita Traders",
                cropName = "Tomato",
                quantityKg = 50,
                orderStatus = "requested"
            )
        )
        val prev = mapOf("ord_seen" to "requested")

        val enabledEvents = computeOrderAlertEvents(
            currentUserId = "farmerA",
            orders = orders,
            previousStatuses = prev,
            isSeeded = true,
            farmerAlertsEnabled = true,
            buyerAlertsEnabled = true,
            blockedUserIds = setOf("buyerBlocked")
        )
        assertEquals(1, enabledEvents.size)
        assertEquals("ord_new", enabledEvents.first().orderId)
        assertTrue(enabledEvents.first().isFarmerAlert)

        val disabledEvents = computeOrderAlertEvents(
            currentUserId = "farmerA",
            orders = orders,
            previousStatuses = prev,
            isSeeded = true,
            farmerAlertsEnabled = false,
            buyerAlertsEnabled = true,
            blockedUserIds = setOf("buyerBlocked")
        )
        assertTrue(disabledEvents.isEmpty())
    }

    @Test
    fun buyerAlertFiresOnlyForAcceptedRejectedDispatchedTransitions() {
        val orders = listOf(
            OrderTransaction(id = "o_acc", buyerId = "buyer1", farmerId = "f1", farmerName = "Ram", cropName = "Rice", quantityKg = 50, orderStatus = "accepted"),
            OrderTransaction(id = "o_rej", buyerId = "buyer1", farmerId = "f1", farmerName = "Ram", cropName = "Wheat", quantityKg = 80, orderStatus = "rejected"),
            OrderTransaction(id = "o_dis", buyerId = "buyer1", farmerId = "f1", farmerName = "Ram", cropName = "Corn", quantityKg = 40, orderStatus = "dispatched"),
            OrderTransaction(id = "o_del", buyerId = "buyer1", farmerId = "f1", farmerName = "Ram", cropName = "Peas", quantityKg = 20, orderStatus = "delivered"),
            OrderTransaction(id = "o_can", buyerId = "buyer1", farmerId = "f1", farmerName = "Ram", cropName = "Soy", quantityKg = 30, orderStatus = "cancelled"),
            OrderTransaction(id = "o_same", buyerId = "buyer1", farmerId = "f1", farmerName = "Ram", cropName = "Millet", quantityKg = 10, orderStatus = "accepted")
        )
        val prev = mapOf(
            "o_acc" to "requested",
            "o_rej" to "requested",
            "o_dis" to "accepted",
            "o_del" to "dispatched",
            "o_can" to "accepted",
            "o_same" to "accepted"
        )

        val events = computeOrderAlertEvents(
            currentUserId = "buyer1",
            orders = orders,
            previousStatuses = prev,
            isSeeded = true,
            farmerAlertsEnabled = true,
            buyerAlertsEnabled = true
        )
        assertEquals(setOf("o_acc", "o_rej", "o_dis"), events.map { it.orderId }.toSet())
        assertTrue(events.none { it.isFarmerAlert })

        val muted = computeOrderAlertEvents(
            currentUserId = "buyer1",
            orders = orders,
            previousStatuses = prev,
            isSeeded = true,
            farmerAlertsEnabled = true,
            buyerAlertsEnabled = false
        )
        assertTrue(muted.isEmpty())
    }

    @Test
    fun orderStatusCodecRoundTripsSafely() {
        val original = mapOf(
            "order_1" to "requested",
            "order_2" to "accepted",
            "order_3" to "dispatched"
        )
        val encoded = encodeOrderStatuses(original)
        val decoded = decodeOrderStatuses(encoded)
        assertEquals(original, decoded)
        assertTrue(decodeOrderStatuses("").isEmpty())
        assertTrue(decodeOrderStatuses(null).isEmpty())
    }

    @Test
    fun cropShareTextWorksInAll10LanguagesWithNoHostedLinks() {
        val listing = CropListing(
            id = "lst1",
            cropName = "Tomato",
            variety = "Desi",
            availableKg = 300,
            pricePerKg = 24.0,
            district = "Nashik",
            stateRegion = "Maharashtra"
        )
        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            val text = ShareAndCallIntents.buildCropShareText(s, listing)
            assertTrue("Missing crop name for $lang", text.contains("Tomato"))
            assertTrue("Missing variety for $lang", text.contains("Desi"))
            assertTrue("Missing qty for $lang", text.contains("300"))
            assertTrue("Missing price for $lang", text.contains("24"))
            assertTrue("Missing district for $lang", text.contains("Nashik"))
            assertFalse("Share text must not include hosted URLs ($lang)", text.contains("http://"))
            assertFalse("Share text must not include hosted URLs ($lang)", text.contains("https://"))
        }
    }

    @Test
    fun kisanCallCentreAndStage2StringsPresentAcrossAll10Languages() {
        assertEquals("1800-180-1551", ShareAndCallIntents.KISAN_CALL_CENTRE_NUMBER)
        assertEquals("tel:18001801551", ShareAndCallIntents.KISAN_CALL_CENTRE_DIAL_URI)

        val en = stringsFor(AppLanguage.ENGLISH)
        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            assertTrue(s.orderAlertsSectionTitle.isNotBlank())
            assertTrue(s.farmerOrderAlertsToggleTitle.isNotBlank())
            assertTrue(s.buyerOrderAlertsToggleTitle.isNotBlank())
            assertTrue(s.shareCropBtn.isNotBlank())
            assertTrue(s.callKisanHelplineBtn.contains("1800-180-1551"))
            if (lang != AppLanguage.ENGLISH) {
                assertFalse("shareCropBtn should be localized for $lang", s.shareCropBtn == en.shareCropBtn)
                assertFalse("orderAlertsSectionTitle should be localized for $lang", s.orderAlertsSectionTitle == en.orderAlertsSectionTitle)
            }
        }
    }
}
