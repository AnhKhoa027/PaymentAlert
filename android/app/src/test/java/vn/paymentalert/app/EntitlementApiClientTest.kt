package vn.paymentalert.app

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.data.remote.ApiResult
import vn.paymentalert.app.data.remote.AccountDeletionStatus
import vn.paymentalert.app.data.remote.EntitlementApiClient
import vn.paymentalert.app.data.remote.SupportTopic
import vn.paymentalert.engine.model.EntitlementState
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException

class EntitlementApiClientTest {
    @Test
    fun supportSendsOnlyTheSelectedTopicAndRequiresAValidTicket() = runTest {
        var httpStatus = 201
        val ticketId = "7a0dd912-d410-4e7b-8612-decc6a621b3a"
        var body = """{"ticketId":"$ticketId","status":"OPEN"}"""
        val client = EntitlementApiClient(baseUrlProvider = { "https://api.example.test" }) { target ->
            assertEquals("https://api.example.test/v1/support", target.toString())
            object : HttpURLConnection(target) {
                private val sent = ByteArrayOutputStream()
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getOutputStream() = sent
                override fun getInputStream() = body.byteInputStream()
                override fun getResponseCode(): Int {
                    assertEquals("POST", requestMethod)
                    assertEquals("Bearer synthetic-token", getRequestProperty("Authorization"))
                    assertEquals(ticketId, getRequestProperty("Idempotency-Key"))
                    val json = com.google.gson.JsonParser.parseString(sent.toString(Charsets.UTF_8.name())).asJsonObject
                    assertEquals(setOf("category", "message", "appVersion"), json.keySet())
                    assertEquals("speech", json["category"].asString)
                    assertEquals(SupportTopic.SPEECH.label, json["message"].asString)
                    assertEquals("0.1.0", json["appVersion"].asString)
                    return httpStatus
                }
            }
        }
        suspend fun submit() = client.submitSupport("synthetic-token", SupportTopic.SPEECH, "0.1.0", ticketId)

        assertEquals(ApiResult.Success(ticketId), submit())
        httpStatus = 200
        assertEquals("INVALID_RESPONSE", (submit() as ApiResult.Error).code)
        httpStatus = 201
        for (status in listOf("IN_REVIEW", "CLOSED")) {
            body = """{"ticketId":"$ticketId","status":"$status"}"""
            assertEquals(ApiResult.Success(ticketId), submit())
        }
        body = """{"ticketId":"$ticketId","status":"UNKNOWN"}"""
        assertEquals("INVALID_RESPONSE", (submit() as ApiResult.Error).code)
        body = """{"ticketId":"invalid","status":"OPEN"}"""
        assertEquals("INVALID_RESPONSE", (submit() as ApiResult.Error).code)
    }

    @Test
    fun accountDeletionRequiresAcceptedStatusAndReadsPendingResponse() = runTest {
        val url = "https://api.example.test/v1/account/deletion-requests"
        var httpStatus = 202
        var response = """{"status":"PENDING"}"""
        var disconnects = 0
        val client = EntitlementApiClient(baseUrlProvider = { "https://api.example.test" }) { target ->
            assertEquals(url, target.toString())
            object : HttpURLConnection(target) {
                private val body = ByteArrayOutputStream()
                override fun connect() = Unit
                override fun disconnect() { disconnects++ }
                override fun usingProxy() = false
                override fun getOutputStream() = body
                override fun getInputStream() = response.byteInputStream()
                override fun getResponseCode(): Int {
                    assertEquals("POST", requestMethod)
                    assertEquals("Bearer synthetic-token", getRequestProperty("Authorization"))
                    assertEquals("{}", body.toString(Charsets.UTF_8.name()))
                    return httpStatus
                }
            }
        }
        assertEquals(ApiResult.Success(AccountDeletionStatus.PENDING), client.requestAccountDeletion("synthetic-token"))
        httpStatus = 401
        val rejected = client.requestAccountDeletion("synthetic-token")
        assertEquals(401, (rejected as ApiResult.Error).httpStatus)
        httpStatus = 200
        val invalidHttp = client.requestAccountDeletion("synthetic-token")
        assertEquals("INVALID_RESPONSE", (invalidHttp as ApiResult.Error).code)
        httpStatus = 202
        response = """{"status":"UNKNOWN"}"""
        val invalidStatus = client.requestAccountDeletion("synthetic-token")
        assertEquals("INVALID_RESPONSE", (invalidStatus as ApiResult.Error).code)
        assertEquals(4, disconnects)
    }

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
    fun entitlementGetRequiresAValidUidAndRevision() = runTest {
        val lease = """"state":"TRIAL_ACTIVE","validUntilMs":5000,"serverTimeMs":1000,"offlineCacheMaxAgeSec":60"""
        var body = """{"uid":"synthetic-account","revision":0,$lease}"""
        val client = EntitlementApiClient(baseUrlProvider = { "https://api.example.test" }) { target ->
            assertEquals("https://api.example.test/v1/entitlement", target.toString())
            object : HttpURLConnection(target) {
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getInputStream() = body.byteInputStream()
                override fun getResponseCode() = 200
            }
        }
        val result = client.fetchEntitlement("synthetic-token") as ApiResult.Success
        assertEquals("synthetic-account", result.data.ownerUid)
        assertEquals(0L, result.data.revision)

        val invalidBodies = listOf(
            """{"uid":"synthetic-account",$lease}""",
            """{"uid":" ","revision":1,$lease}""",
            """{"uid":"synthetic-account","revision":9007199254740992,$lease}""",
            """{"uid":"synthetic-account","revision":1.2,$lease}""",
        )
        for (invalid in invalidBodies) {
            body = invalid
            assertEquals("INVALID_RESPONSE", (client.fetchEntitlement("synthetic-token") as ApiResult.Error).code)
        }
    }

    @Test
    fun accountSyncChecksConfigurationBeforeNetworkAndNeverConnectsOffline() = runTest {
        var base = ""
        val client = EntitlementApiClient(baseUrlProvider = { base }, internetAvailable = { false }) {
            error("No connection expected")
        }
        assertEquals("BACKEND_UNCONFIGURED", (client.synchronizeAccount("test") as ApiResult.Error).code)
        base = "https://api.example.test"
        val offline = client.synchronizeAccount("test") as ApiResult.Error
        assertEquals("OFFLINE", offline.code)
        assertEquals("Không có kết nối Internet.", offline.messageVi)
    }

    @Test
    fun accountSyncCanReadVerifiedPermissionWhenTrialWritesUnavailable() = runTest {
        val lease = """"uid":"user","serverTimeMs":1000,"validUntilMs":5000,"offlineCacheMaxAgeSec":60,"revision":2"""
        var entitlementState = "SUBSCRIPTION_ACTIVE"
        var accountStatus = 503
        val client = EntitlementApiClient(baseUrlProvider = { "https://api.example.test" }) { target ->
            object : HttpURLConnection(target) {
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getOutputStream() = ByteArrayOutputStream()
                override fun getResponseCode() = if (target.path == "/v1/account") accountStatus else 200
                override fun getErrorStream() = """{"code":"CAPABILITY_UNAVAILABLE","message":"internal details"}""".byteInputStream()
                override fun getInputStream() = """{"state":"$entitlementState",$lease}""".byteInputStream()
            }
        }
        assertEquals(EntitlementState.SUBSCRIPTION_ACTIVE, (client.synchronizeAccount("test") as ApiResult.Success).data.state)
        entitlementState = "TRIAL_ELIGIBLE"
        assertEquals("CAPABILITY_UNAVAILABLE", (client.synchronizeAccount("test") as ApiResult.Error).code)
        accountStatus = 401
        val expired = client.synchronizeAccount("test") as ApiResult.Error
        assertEquals("Phiên đăng nhập đã hết hạn.", vn.paymentalert.app.ui.backendReading(expired).reason)
    }

    @Test
    fun accountSyncValidatesNestedOwnerAndUsesLegacyEndpointWhenMissing() = runTest {
        val lease = """"state":"TRIAL_ACTIVE","validUntilMs":5000,"offlineCacheMaxAgeSec":60,"revision":2"""
        var status = 200
        var nestedUid = "user"
        val methods = mutableListOf<String>()
        val client = EntitlementApiClient(baseUrlProvider = { "https://api.example.test" }) { target ->
            object : HttpURLConnection(target) {
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getOutputStream() = ByteArrayOutputStream()
                override fun getResponseCode(): Int {
                    methods.add("$requestMethod ${target.path}")
                    return if (target.path == "/v1/account") status else 200
                }
                override fun getInputStream() = if (target.path == "/v1/account") {
                    """{"uid":"user","serverTimeMs":1000,"entitlement":{"uid":"$nestedUid",$lease}}""".byteInputStream()
                } else {
                    """{"uid":"user","serverTimeMs":1000,$lease}""".byteInputStream()
                }
                override fun getErrorStream() = """{"code":"NOT_FOUND"}""".byteInputStream()
            }
        }
        val snapshot = (client.synchronizeAccount("synthetic-token") as ApiResult.Success).data
        assertEquals("user", snapshot.ownerUid)
        assertEquals(2L, snapshot.revision)
        nestedUid = "other"
        assertEquals("INVALID_RESPONSE", (client.synchronizeAccount("synthetic-token") as ApiResult.Error).code)
        status = 404
        assertEquals(snapshot, (client.synchronizeAccount("synthetic-token") as ApiResult.Success).data)
        assertEquals(listOf("PUT /v1/account", "PUT /v1/account", "PUT /v1/account", "GET /v1/entitlement"), methods)
    }

    @Test
    fun accountSyncReadsVerifiedTrialStartAndRejectsConflictingDates() = runTest {
        var trial = ",\"trial\":{\"activatedAtMs\":1000,\"expiresAtMs\":604801000}"
        val client = EntitlementApiClient(baseUrlProvider = { "https://api.example.test" }) { target ->
            object : HttpURLConnection(target) {
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getOutputStream() = ByteArrayOutputStream()
                override fun getResponseCode() = 200
                override fun getInputStream() = """{"uid":"user","serverTimeMs":2000,
                    "entitlement":{"uid":"user","state":"TRIAL_ACTIVE","revision":1,
                    "validUntilMs":604801000,"offlineCacheMaxAgeSec":86400}$trial}""".byteInputStream()
            }
        }
        val active = client.synchronizeAccount("synthetic-token") as ApiResult.Success
        assertEquals(1000L, active.data.trialStartedAtUtcMs)
        assertEquals(604801000L, active.data.validUntilUtcMs)

        trial = ",\"trial\":{\"activatedAtMs\":1000,\"expiresAtMs\":604801001}"
        assertEquals("INVALID_RESPONSE", (client.synchronizeAccount("synthetic-token") as ApiResult.Error).code)

        trial = ""
        val legacy = client.synchronizeAccount("synthetic-token") as ApiResult.Success
        assertNull(legacy.data.trialStartedAtUtcMs)
    }

    @Test
    fun accountSyncDoesNotFallBackToLegacyEndpointOnAccountNotInitialized() = runTest {
        val methods = mutableListOf<String>()
        val client = EntitlementApiClient(baseUrlProvider = { "https://api.example.test" }) { target ->
            object : HttpURLConnection(target) {
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getOutputStream() = ByteArrayOutputStream()
                override fun getResponseCode(): Int {
                    methods.add("$requestMethod ${target.path}")
                    return 404
                }
                override fun getErrorStream() = """{"code":"ACCOUNT_NOT_INITIALIZED"}""".byteInputStream()
            }
        }
        val err = client.synchronizeAccount("synthetic-token") as ApiResult.Error
        assertEquals(404, err.httpStatus)
        assertEquals("ACCOUNT_NOT_INITIALIZED", err.code)
        assertEquals(listOf("PUT /v1/account"), methods)
    }

    @Test
    fun purchaseVerificationRequiresAnAuthoritativeSnapshot() = runTest {
        val entitlement = """"uid":"user","revision":2,"state":"SUBSCRIPTION_REVOKED","validUntilMs":null,"startedAtMs":900,"offlineCacheMaxAgeSec":60"""
        var response = """{"verified":true,"serverTimeMs":1000,"entitlement":{$entitlement}}"""
        val client = EntitlementApiClient(baseUrlProvider = { "https://api.example.test" }) { target ->
            object : HttpURLConnection(target) {
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getOutputStream() = ByteArrayOutputStream()
                override fun getResponseCode() = 200
                override fun getInputStream() = response.byteInputStream()
            }
        }
        suspend fun verify() = client.verifyPurchase("fixture-id", "fixture-purchase", "paymentalert_monthly", "vn.paymentalert.app")
        val revoked = (verify() as ApiResult.Success).data
        assertEquals("user", revoked.ownerUid)
        assertEquals(2L, revoked.revision)
        assertEquals(900L, revoked.subscriptionStartedAtUtcMs)
        assertEquals(EntitlementState.SUBSCRIPTION_REVOKED, revoked.state)

        for (invalid in listOf(
            response.replace("true", "false"),
            response.replace("true", "\"true\""),
            response.replace(""""revision":2,""", ""),
            response.replace(""""uid":"user",""", ""),
        )) {
            response = invalid
            assertTrue(verify() is ApiResult.Error)
        }
    }

    @Test
    fun accountSyncRetriesBoundedlyOnTransientServiceError() = runTest {
        var calls = 0
        val okBody = """{"uid":"user","serverTimeMs":1000,"entitlement":{"uid":"user","revision":2,"state":"TRIAL_ACTIVE","validUntilMs":5000,"offlineCacheMaxAgeSec":60}}"""
        val client = EntitlementApiClient(
            baseUrlProvider = { "https://api.example.test" },
            maxGetAttempts = 2,
            retryDelayMs = 0L,
        ) { target ->
            object : HttpURLConnection(target) {
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getOutputStream() = ByteArrayOutputStream()
                override fun getResponseCode(): Int {
                    calls++
                    return if (calls == 1) 503 else 200
                }
                override fun getInputStream() = okBody.byteInputStream()
                override fun getErrorStream() = """{"code":"BACKEND_UNAVAILABLE","retryable":true}""".byteInputStream()
            }
        }
        val result = client.synchronizeAccount("synthetic-token") as ApiResult.Success
        assertEquals(2, calls)
        assertEquals("user", result.data.ownerUid)
        assertEquals(2L, result.data.revision)
    }

    @Test
    fun rejectsMalformedOrUnknownEntitlementState() {
        assertNull(EntitlementApiClient.parseEntitlementJson("""{"state":"SUPER_ADMIN_FREE","serverTimeMs":1000}"""))
        assertNull(EntitlementApiClient.parseEntitlementJson("""{"state":"TRIAL_ACTIVE"}"""))
        assertNull(EntitlementApiClient.parseEntitlementJson(
            """{"metadata":{"state":"TRIAL_ACTIVE","validUntilMs":5000},"serverTimeMs":1000}""",
        ))
        assertNull(EntitlementApiClient.parseEntitlementJson(
            """{"state":"TRIAL_ACTIVE","validUntilMs":5000,"serverTimeMs":1000.5,"offlineCacheMaxAgeSec":60}""",
        ))
        assertNull(EntitlementApiClient.parseEntitlementJson(
            """{"state":"TRIAL_ACTIVE","validUntilMs":"5000","serverTimeMs":1000,"offlineCacheMaxAgeSec":60}""",
        ))
        assertNull(EntitlementApiClient.parseEntitlementJson(
            """{"state":"TRIAL_ACTIVE","validUntilMs":5000,"serverTimeMs":1000,"offlineCacheMaxAgeSec":-1}""",
        ))
    }

    @Test
    fun parsesWrappedResponseWithoutExtendingServerCacheTtl() {
        val snapshot = EntitlementApiClient.parseEntitlementJson(
            """{"entitlement":{"state":"TRIAL_ACTIVE","validUntilMs":5000,"offlineCacheMaxAgeSec":1},"serverTimeMs":1000}""",
        )
        assertEquals(1000L, snapshot?.maxOfflineCacheTtlMs)
    }

    @Test
    fun enforcesHttpsOutsideLocalDebugEmulator() {
        assertTrue(EntitlementApiClient.isAllowedEndpoint("https://api.example.com/v1/entitlement", allowLocalHttpForDebug = false))
        assertFalse(EntitlementApiClient.isAllowedEndpoint("http://api.example.com/v1/entitlement", allowLocalHttpForDebug = true))
        assertFalse(EntitlementApiClient.isAllowedEndpoint("http://127.0.0.1:5001/v1/entitlement", allowLocalHttpForDebug = false))
        assertTrue(EntitlementApiClient.isAllowedEndpoint("http://10.0.2.2:5001/v1/entitlement", allowLocalHttpForDebug = true))
        assertFalse(EntitlementApiClient.isAllowedEndpoint("https://api.example.com#fragment", allowLocalHttpForDebug = false))
        assertFalse(EntitlementApiClient.isAllowedEndpoint("https://api.example.com?next=other", allowLocalHttpForDebug = false))
        assertFalse(EntitlementApiClient.isAllowedEndpoint("https://user@api.example.com", allowLocalHttpForDebug = false))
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

    @Test
    fun retriesBoundedlyOnIdempotentGetColdStartTimeoutAndRecovers() = runTest {
        var calls = 0
        val okBody = """{"uid":"u1","revision":2,"state":"TRIAL_ACTIVE","validUntilMs":5000,"serverTimeMs":1000,"offlineCacheMaxAgeSec":60}"""
        val client = EntitlementApiClient(
            baseUrlProvider = { "https://api.example.test" },
            maxGetAttempts = 2,
            retryDelayMs = 0L,
        ) { target ->
            object : HttpURLConnection(target) {
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getInputStream() = okBody.byteInputStream()
                override fun getResponseCode(): Int {
                    calls++
                    if (calls == 1) throw SocketTimeoutException("cold start")
                    return 200
                }
            }
        }
        val res = client.fetchEntitlement("synthetic-token")
        assertTrue(res is ApiResult.Success)
        assertEquals(2, calls)
        assertEquals("u1", (res as ApiResult.Success).data.ownerUid)
    }

    @Test
    fun doesNotRetryCapabilityUnavailableOrAuthRevocationOrNonIdempotentPost() = runTest {
        var calls = 0
        var status = 503
        var errorBody = """{"code":"CAPABILITY_UNAVAILABLE","message":"disabled","requestId":"r1","retryable":false}"""
        val client = EntitlementApiClient(
            baseUrlProvider = { "https://api.example.test" },
            maxGetAttempts = 3,
            retryDelayMs = 0L,
        ) { target ->
            object : HttpURLConnection(target) {
                private val out = ByteArrayOutputStream()
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getOutputStream() = out
                override fun getErrorStream() = errorBody.byteInputStream()
                override fun getResponseCode(): Int {
                    calls++
                    return status
                }
            }
        }

        // 503 CAPABILITY_UNAVAILABLE (retryable=false) must NOT retry
        val capErr = client.fetchEntitlement("tok") as ApiResult.Error
        assertEquals("CAPABILITY_UNAVAILABLE", capErr.code)
        assertFalse(capErr.retryable)
        assertEquals(1, calls)

        // 401 revocation must NOT retry
        calls = 0
        status = 401
        errorBody = """{"code":"INVALID_TOKEN","message":"revoked","requestId":"r2","retryable":false}"""
        val authErr = client.fetchEntitlement("tok") as ApiResult.Error
        assertEquals(401, authErr.httpStatus)
        assertEquals(1, calls)

        // POST /v1/trial/activate must NOT retry even on transient 503
        calls = 0
        status = 503
        errorBody = """{"code":"BACKEND_UNAVAILABLE","message":"busy","requestId":"r3","retryable":true}"""
        val postErr = client.activateTrial("tok") as ApiResult.Error
        assertEquals("BACKEND_UNAVAILABLE", postErr.code)
        assertEquals(1, calls)

        // GET on persistent 503 stops after maxGetAttempts (3)
        calls = 0
        val exhausted = client.fetchEntitlement("tok") as ApiResult.Error
        assertEquals("BACKEND_UNAVAILABLE", exhausted.code)
        assertTrue(exhausted.retryable)
        assertEquals(3, calls)

        // 429 RATE_LIMITED must NOT retry
        calls = 0
        status = 429
        errorBody = """{"code":"RATE_LIMITED","message":"slow down","requestId":"r4","retryable":true}"""
        val rateErr = client.fetchEntitlement("tok") as ApiResult.Error
        assertEquals("RATE_LIMITED", rateErr.code)
        assertEquals(429, rateErr.httpStatus)
        assertEquals(1, calls)
    }

    @Test
    fun reportsTimeoutWhenColdStartExceedsMaxAttempts() = runTest {
        var calls = 0
        val client = EntitlementApiClient(
            baseUrlProvider = { "https://api.example.test" },
            maxGetAttempts = 2,
            retryDelayMs = 0L,
        ) { target ->
            object : HttpURLConnection(target) {
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getResponseCode(): Int {
                    calls++
                    throw SocketTimeoutException("timeout")
                }
            }
        }
        val err = client.fetchEntitlement("tok") as ApiResult.Error
        assertEquals("NETWORK_TIMEOUT", err.code)
        assertTrue(err.retryable)
        assertEquals(2, calls)
    }
}
