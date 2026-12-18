package com.example

import com.example.compliance.LegalPolicies
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.model.OrderTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1OrderRequestUnitTest {

    @Test
    fun orderTransaction_defaultsToRequestedStatus() {
        val order = OrderTransaction()
        assertEquals("requested", order.orderStatus)
    }

    @Test
    fun legalPolicies_stateDirectOffAppPaymentAndNoInAppPayments() {
        assertTrue(LegalPolicies.termsSummary.contains("outside the app", ignoreCase = true))
        assertTrue(LegalPolicies.termsSummary.contains("No In-App Payments", ignoreCase = true))
        assertFalse(LegalPolicies.privacyPolicySummary.contains("UPI", ignoreCase = true))
        assertFalse(LegalPolicies.termsSummary.contains("escrow", ignoreCase = true))
        assertFalse(LegalPolicies.termsSummary.contains("e-mandate", ignoreCase = true))
    }

    @Test
    fun allSupportedLanguages_haveOrderRequestStrings_andNoEscrowOrUpiTerms() {
        val forbiddenTerms = listOf(
            "escrow",
            "upi",
            "mandate",
            "refund",
            "pre-debit",
            "एस्क्रो",
            "ਐਸਕ੍ਰੋ",
            "એસ્ક્રો",
            "ଏସ୍କ୍ରୋ",
            "এস্ক্রো",
            "এসক্রো",
            "எஸ்க்ரோ",
            "ఎస్క్రో",
            "ಎಸ್ಕ್ರೋ"
        )

        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            val fields = listOf(
                s.buyerLoginSubtitle,
                s.directTradeAuthBadge,
                s.statOrderRequests,
                s.buyHarvestHeroSub,
                s.directTradePill,
                s.ordersSectionTitle,
                s.orderRequestsCountSub(3),
                s.sendOrderRequestBtn,
                s.directTradeCardPill,
                s.sendOrderRequestTitle,
                s.estimatedTotalLabel,
                s.paymentOutsideAppNotice,
                s.submitOrderRequestBtn,
                s.orderRequestSentTitle,
                s.orderRequestSentBody,
                s.ordersTitle,
                s.ordersSubtitle,
                s.noOrdersTitle,
                s.noOrdersSubtitle,
                s.acceptOrderBtn,
                s.rejectOrderBtn,
                s.markDispatchedBtn,
                s.confirmDeliveryBtn,
                s.cancelRequestBtn,
                s.statusRequested,
                s.statusAccepted,
                s.statusRejected,
                s.statusDispatched,
                s.statusDelivered,
                s.statusCancelled,
                s.activeRequestsLabel,
                s.deliveredOrdersLabel,
                s.stepRequested,
                s.stepAccepted,
                s.stepDispatched,
                s.stepDelivered
            )

            fields.forEach { text ->
                assertTrue("Blank string in $lang", text.isNotBlank())
                forbiddenTerms.forEach { forbidden ->
                    assertFalse(
                        "Found forbidden term '$forbidden' in $lang text: $text",
                        text.contains(forbidden, ignoreCase = true)
                    )
                }
            }
        }
    }
}
