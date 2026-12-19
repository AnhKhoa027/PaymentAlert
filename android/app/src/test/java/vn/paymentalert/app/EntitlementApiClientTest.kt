package vn.paymentalert.app

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.data.remote.ApiResult
import vn.paymentalert.app.data.remote.EntitlementApiClient
import vn.paymentalert.engine.model.EntitlementState

class EntitlementApiClientTest {
    @Test
    fun parsesValidServerEntitlementResponse() {
        val json = """
            {"uid":"u1","state":"TRIAL_ACTIVE","validUntilMs":1700604800000,"autoRenewing":false,"offlineCacheMaxAgeSec":86400,"serverTimeMs":1700000000000}
        """.trimIndent()
        val snap = EntitlementApiClient.parseEntitlementJson(json)
        assertNotNull(snap)
        assertEquals(EntitlementState.TRIAL_ACTIVE, snap!!.state)
        assertEquals(1_700_604_800_000L, snap.validUntilUtcMs)
        assertEquals(1_700_000_000_000L, snap.lastSyncedAtUtcMs)
    }

    @Test
    fun rejectsMalformedOrUnknownEntitlementState() {
        assertNull(EntitlementApiClient.parseEntitlementJson("""{"state":"SUPER_ADMIN_FREE","serverTimeMs":1000}"""))
        assertNull(EntitlementApiClient.parseEntitlementJson("""{"state":"TRIAL_ACTIVE"}"""))
    }

    @Test
    fun enforcesHttpsOutsideLocalDebugEmulator() {
        assertTrue(EntitlementApiClient.isAllowedEndpoint("https://api.example.com/v1/entitlement", allowLocalHttpForDebug = false))
        assertFalse(EntitlementApiClient.isAllowedEndpoint("http://api.example.com/v1/entitlement", allowLocalHttpForDebug = true))
        assertFalse(EntitlementApiClient.isAllowedEndpoint("http://127.0.0.1:5001/v1/entitlement", allowLocalHttpForDebug = false))
        assertTrue(EntitlementApiClient.isAllowedEndpoint("http://10.0.2.2:5001/v1/entitlement", allowLocalHttpForDebug = true))
    }

    @Test
    fun failsClosedWhenBackendOrTokenIsMissing() = runTest {
        val unconfigured = EntitlementApiClient(baseUrlProvider = { "" })
        val res1 = unconfigured.fetchEntitlement("tok")
        assertTrue(res1 is ApiResult.Error)
        assertEquals("BACKEND_UNCONFIGURED", (res1 as ApiResult.Error).code)

        val configured = EntitlementApiClient(baseUrlProvider = { "https://api.example.com" })
        val res2 = configured.activateTrial("")
        assertTrue(res2 is ApiResult.Error)
        assertEquals("UNAUTHENTICATED", (res2 as ApiResult.Error).code)
    }
}
