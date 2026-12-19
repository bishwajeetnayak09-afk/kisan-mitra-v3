package com.example

import com.example.data.buildRequestedOrderId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class Phase3RulesAndLimitsUnitTest {

    @Test
    fun buildRequestedOrderId_isDeterministicPerBuyerAndListing() {
        val first = buildRequestedOrderId("buyer_1", "listing_wheat_1")
        val second = buildRequestedOrderId("buyer_1", "listing_wheat_1")
        assertEquals("buyer_1_listing_wheat_1", first)
        assertEquals(first, second)

        val differentBuyer = buildRequestedOrderId("buyer_2", "listing_wheat_1")
        val differentListing = buildRequestedOrderId("buyer_1", "listing_rice_2")
        assertNotEquals(first, differentBuyer)
        assertNotEquals(first, differentListing)
    }
}
