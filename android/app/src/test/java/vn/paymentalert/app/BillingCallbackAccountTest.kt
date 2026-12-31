package vn.paymentalert.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vn.paymentalert.app.data.remote.AccountIdentity
import vn.paymentalert.app.service.BillingPurchaseFlow
import vn.paymentalert.app.service.billingCallbackAccount
import vn.paymentalert.app.service.playAccountId

class BillingCallbackAccountTest {
    @Test
    fun pendingPurchaseCallbackDoesNotClaimAnotherAccountsActiveFlow() {
        val pending = AccountIdentity("fixture-pending", 1)
        val launched = AccountIdentity("fixture-launched", 2)
        val flow = BillingPurchaseFlow(launched, "annual")
        assertEquals(pending, billingCallbackAccount(flow, pending, playAccountId(pending.uid), setOf("monthly")))
        assertEquals(launched, billingCallbackAccount(flow, null, playAccountId(launched.uid), setOf("annual")))
        assertNull(billingCallbackAccount(flow, null, "foreign", setOf("annual")))
    }

    @Test
    fun pendingResultRetainsOriginalSessionEvenWhenUidIsReused() {
        val original = AccountIdentity("fixture-owner", 1)
        val current = AccountIdentity(original.uid, 2)
        val flow = BillingPurchaseFlow(current, "annual")
        assertEquals(original, billingCallbackAccount(flow, original, playAccountId(original.uid), setOf("annual")))
    }
}
