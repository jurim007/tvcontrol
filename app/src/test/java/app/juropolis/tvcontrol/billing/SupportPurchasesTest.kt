package app.juropolis.tvcontrol.billing

import app.juropolis.tvcontrol.billing.PurchaseRecord.State
import com.android.billingclient.api.BillingClient.BillingResponseCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportPurchasesTest {
    private fun purchase(
        state: State,
        acknowledged: Boolean = false,
        token: String = "token",
        products: List<String> = listOf(SUPPORT_PRODUCT_ID),
    ) = PurchaseRecord(products, state, acknowledged, token)

    @Test
    fun noPurchasesMeansTheBannerStays() {
        val ownership = SupportPurchases.ownership(emptyList())
        assertFalse(ownership.owned)
        assertFalse(ownership.pending)
        assertTrue(ownership.toAcknowledge.isEmpty())
    }

    @Test
    fun aPaidPurchaseIsOwnedAndAcknowledgedOnce() {
        val fresh = SupportPurchases.ownership(listOf(purchase(State.PURCHASED, token = "a")))
        assertTrue(fresh.owned)
        assertEquals(listOf("a"), fresh.toAcknowledge)

        val acknowledged = SupportPurchases.ownership(listOf(purchase(State.PURCHASED, acknowledged = true)))
        assertTrue(acknowledged.owned)
        assertTrue(acknowledged.toAcknowledge.isEmpty())
    }

    @Test
    fun aPendingPurchaseIsNotOwnedYetAndNotAcknowledged() {
        val ownership = SupportPurchases.ownership(listOf(purchase(State.PENDING)))
        assertFalse(ownership.owned)
        assertTrue(ownership.pending)
        assertTrue(ownership.toAcknowledge.isEmpty())
    }

    @Test
    fun ownedWinsOverAnOlderPendingPurchase() {
        val ownership = SupportPurchases.ownership(
            listOf(purchase(State.PENDING, token = "p"), purchase(State.PURCHASED, acknowledged = true, token = "b")),
        )
        assertTrue(ownership.owned)
        assertFalse(ownership.pending)
    }

    @Test
    fun otherProductsAndUnknownStatesAreIgnored() {
        val ownership = SupportPurchases.ownership(
            listOf(
                purchase(State.PURCHASED, products = listOf("something_else")),
                purchase(State.UNSPECIFIED),
            ),
        )
        assertFalse(ownership.owned)
        assertFalse(ownership.pending)
        assertTrue(ownership.toAcknowledge.isEmpty())
    }

    @Test
    fun responseCodesMapToProblemsTheUserCanActOn() {
        assertNull(SupportPurchases.problem(BillingResponseCode.OK))
        assertEquals(SupportProblem.CANCELLED, SupportPurchases.problem(BillingResponseCode.USER_CANCELED))
        assertEquals(SupportProblem.ALREADY_OWNED, SupportPurchases.problem(BillingResponseCode.ITEM_ALREADY_OWNED))
        for (code in listOf(
            BillingResponseCode.NETWORK_ERROR,
            BillingResponseCode.SERVICE_TIMEOUT,
            BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingResponseCode.SERVICE_DISCONNECTED,
        )) {
            assertEquals("code $code", SupportProblem.NETWORK, SupportPurchases.problem(code))
        }
        assertEquals(SupportProblem.PLAY_UNAVAILABLE, SupportPurchases.problem(BillingResponseCode.BILLING_UNAVAILABLE))
        assertEquals(SupportProblem.PRODUCT_UNAVAILABLE, SupportPurchases.problem(BillingResponseCode.ITEM_UNAVAILABLE))
        assertEquals(SupportProblem.UNKNOWN, SupportPurchases.problem(BillingResponseCode.ERROR))
    }

    @Test
    fun cancellingSaysNothingAndEveryOtherProblemExplainsItself() {
        assertNull(SupportPurchases.purchaseMessage(SupportProblem.CANCELLED))
        for (problem in SupportProblem.entries - SupportProblem.CANCELLED) {
            val message = SupportPurchases.purchaseMessage(problem)
            assertNotNull("$problem has a message", message)
            assertTrue("$problem has a title and details", '\n' in message!!)
        }
        assertEquals(SupportPurchases.RESTORED, SupportPurchases.purchaseMessage(SupportProblem.ALREADY_OWNED))
    }

    @Test
    fun restoreReportsWhatItFound() {
        val owned = SupportOwnership(owned = true, pending = false, toAcknowledge = emptyList())
        val pending = SupportOwnership(owned = false, pending = true, toAcknowledge = emptyList())
        val none = SupportOwnership(owned = false, pending = false, toAcknowledge = emptyList())
        assertEquals(SupportPurchases.RESTORED, SupportPurchases.restoreMessage(owned))
        assertEquals(SupportPurchases.PENDING, SupportPurchases.restoreMessage(pending))
        assertTrue(SupportPurchases.restoreMessage(none).startsWith("No purchase found"))
    }
}
