package vn.paymentalert.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import vn.paymentalert.app.data.remote.AccountEntitlementCoordinator
import vn.paymentalert.app.data.remote.AccountIdentity
import vn.paymentalert.app.data.remote.ApiResult
import vn.paymentalert.engine.model.EntitlementSnapshot
import vn.paymentalert.engine.model.EntitlementState
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AccountEntitlementCoordinatorTest {
    private val active = EntitlementState.SUBSCRIPTION_ACTIVE
    private val revoked = EntitlementState.SUBSCRIPTION_REVOKED
    private val serverTime = 1_700_000_000_000L
    private var account: AccountIdentity? = AccountIdentity("account-a", 0)
    private var elapsed = 100L
    private var boot = 2
    private var cached = EntitlementSnapshot(EntitlementState.ENTITLEMENT_UNKNOWN, null, null)
    private var failRead = false
    private var beforeWrite: suspend () -> Unit = {}
    private var afterWrite: suspend () -> Unit = {}
    private var beforeClear: suspend () -> Unit = {}
    private var afterAccessLost: () -> Unit = {}
    private var accessLost = 0
    private var published = 0
    private val coordinator = coordinator()

    private fun coordinator() = AccountEntitlementCoordinator(
        currentAccount = { account },
        read = { uid ->
            if (failRead) throw IOException()
            if (cached.ownerUid == uid) cached else EntitlementSnapshot(EntitlementState.ENTITLEMENT_UNKNOWN, null, null)
        },
        write = { _, snapshot, isCurrent ->
            beforeWrite()
            if (isCurrent()) cached = snapshot.copy(autoRenewing = false, productId = null)
            afterWrite()
        },
        clear = { uid ->
            beforeClear()
            if (cached.ownerUid == uid) cached = cached.copy(requestElapsedMs = null, bootCount = null)
        },
        elapsedMs = { elapsed },
        bootCount = { boot },
        onAccessLost = { accessLost++; afterAccessLost() },
        onVerificationChanged = { published++ },
    )

    private fun snapshot(revision: Long, state: EntitlementState = active, time: Long = serverTime) =
        ApiResult.Success(
            EntitlementSnapshot(
                state, serverTime + 60_000, time, maxOfflineCacheTtlMs = 1000,
                revision = revision, ownerUid = "account-a",
            ),
        )

    @Test
    fun oldAuthenticationDenialDoesNotClearFreshLeaseForTheSameUid() = runTest {
        coordinator.refresh { snapshot(1) }
        afterAccessLost = {
            account = AccountIdentity("account-a", 1)
            launch(start = CoroutineStart.UNDISPATCHED) { coordinator.refresh { snapshot(2) } }
        }

        coordinator.refresh { ApiResult.Error("UNAUTHENTICATED", "Phiên hết hạn", httpStatus = 401) }

        assertEquals(2L, cached.revision)
        assertNotNull(coordinator.verifiedNow(cached))
    }

    @Test
    fun oldAuthenticationDenialDoesNotClearLeaseResyncedInTheSameSession() = runTest {
        coordinator.refresh { snapshot(1) }
        afterAccessLost = {
            launch(start = CoroutineStart.UNDISPATCHED) { coordinator.refresh { snapshot(2) } }
        }

        coordinator.refresh { ApiResult.Error("UNAUTHENTICATED", "Phiên hết hạn", httpStatus = 401) }

        assertEquals(2L, cached.revision)
        assertNotNull(coordinator.verifiedNow(cached))
    }

    @Test
    fun slowGrantWithNewerServerClockCannotReplaceRevocationOrAuthorizeAStaleRead() = runTest {
        coordinator.refresh { snapshot(1) }
        val staleRead = cached
        val release = CompletableDeferred<Unit>()
        val slow = async {
            coordinator.refresh {
                release.await()
                snapshot(1, time = serverTime + 2)
            }
        }
        runCurrent()
        coordinator.refresh { snapshot(2, revoked, serverTime + 1) }
        release.complete(Unit)
        assertEquals(revoked, (slow.await() as ApiResult.Success).data.state)
        assertEquals(2L, cached.revision)
        assertNull(coordinator.verifiedNow(staleRead))
        assertEquals(1, accessLost)
    }

    @Test
    fun logoutAndSameUidLoginFenceBothSuccessAndAuthenticationError() = runTest {
        val release = CompletableDeferred<Unit>()
        val slowGrant = async { coordinator.refresh { release.await(); snapshot(6) } }
        val slowError = async {
            coordinator.refresh { release.await(); ApiResult.Error("UNAUTHENTICATED", "", 401) }
        }
        runCurrent()
        coordinator.invalidate(account!!) { account = null }
        account = AccountIdentity("account-a", 2)
        coordinator.refresh { snapshot(7) }
        release.complete(Unit)
        assertEquals("ACCOUNT_CHANGED", (slowGrant.await() as ApiResult.Error).code)
        assertEquals("ACCOUNT_CHANGED", (slowError.await() as ApiResult.Error).code)
        assertEquals(7L, cached.revision)
        assertNotNull(coordinator.verifiedNow(cached))
    }

    @Test
    fun switchingDuringWriteCannotPublishOldSessionCache() = runTest {
        val release = CompletableDeferred<Unit>()
        beforeWrite = { release.await() }
        val pending = async { coordinator.refresh { snapshot(3) } }
        runCurrent()
        account = AccountIdentity("account-b", 1)
        release.complete(Unit)
        assertEquals("ACCOUNT_CHANGED", (pending.await() as ApiResult.Error).code)
        assertNull(coordinator.verifiedNow(cached))
        assertEquals("INVALID_RESPONSE", (coordinator.refresh { snapshot(4) } as ApiResult.Error).code)
    }

    @Test
    fun recreationRequiresSameUidAndBootAndReconnectRenewsSameRevision() = runTest {
        coordinator.refresh { snapshot(3) }
        val restored = coordinator()
        elapsed += 1000
        val now = restored.verifiedNow(cached)!!
        assertEquals(serverTime + 1000, now)
        assertEquals(false, vn.paymentalert.engine.entitlement.EntitlementStateMachine.canProcessNotifications(cached, now))
        boot++
        assertNull(restored.verifiedNow(cached))
        restored.refresh { snapshot(3, time = serverTime + 1200) }
        assertEquals(serverTime + 1200, restored.verifiedNow(cached))
        account = AccountIdentity("account-b", 1)
        assertNull(restored.verifiedNow(cached))
    }

    @Test
    fun verifiedDenialIsClearedEvenWhenItsCallerIsCancelled() = runTest {
        coordinator.refresh { snapshot(3) }
        val stale = cached
        val finishClear = CompletableDeferred<Unit>()
        beforeClear = { finishClear.await() }
        val caller = launch { coordinator.refresh { ApiResult.Error("UNAUTHENTICATED", "", 401) } }
        runCurrent()
        assertNull(coordinator.verifiedNow(stale))
        caller.cancel()
        finishClear.complete(Unit)
        caller.cancelAndJoin()
        assertNull(coordinator().verifiedNow(cached))
    }

    @Test
    fun logoutFencesPlaybackAndSessionBeforePendingDiskWriteCompletes() = runTest {
        coordinator.refresh { snapshot(1) }
        val stale = cached
        val finishWrite = CompletableDeferred<Unit>()
        beforeWrite = { finishWrite.await() }
        val pending = async { coordinator.refresh { snapshot(2) } }
        runCurrent()

        val logout = launch { coordinator.invalidate(account!!) { account = null } }
        runCurrent()
        assertNull(account)
        assertNull(coordinator.verifiedNow(stale))
        assertEquals(1, accessLost)

        finishWrite.complete(Unit)
        assertEquals("ACCOUNT_CHANGED", (pending.await() as ApiResult.Error).code)
        logout.join()
        assertNull(cached.requestElapsedMs)
    }

    @Test
    fun denialWithIdenticalTimestampsInvalidatesPreviouslyReadGrant() = runTest {
        coordinator.refresh { snapshot(1) }
        val stale = cached
        coordinator.refresh { snapshot(1, revoked) }
        assertEquals(revoked, cached.state)
        assertNull(coordinator.verifiedNow(stale))
    }

    @Test
    fun paidLeaseRemainsUsableAfterReadingThePersistedAuthorizationFields() = runTest {
        coordinator.refresh {
            ApiResult.Success(snapshot(1).data.copy(autoRenewing = true, productId = "paymentalert_monthly"))
        }
        assertNotNull(coordinator.verifiedNow(cached))
    }

    @Test
    fun currentSessionAuthenticationDenialClosesAccessRegardlessOfRequestOrder() = runTest {
        val finishAuth = CompletableDeferred<Unit>()
        val pending = async {
            coordinator.refresh {
                finishAuth.await()
                ApiResult.Error("INVALID_TOKEN", "", 401)
            }
        }
        runCurrent()
        coordinator.refresh { snapshot(1) }
        assertNotNull(coordinator.verifiedNow(cached))
        finishAuth.complete(Unit)
        pending.await()
        assertNull(coordinator.verifiedNow(cached))
    }

    @Test
    fun returningToAFormerUidAfterRecreationDoesNotRestoreItsOldLease() = runTest {
        val first = account!!
        coordinator.refresh { snapshot(1) }
        account = AccountIdentity("account-b", 1)
        coordinator.discardPrevious(first)
        account = AccountIdentity("account-a", 2)
        assertNull(coordinator().verifiedNow(cached))
    }

    @Test
    fun revocationStopsBeforeDiskWaitAndSurvivesCallerCancellation() = runTest {
        coordinator.refresh { snapshot(1) }
        val pendingWrite = CompletableDeferred<Unit>()
        beforeWrite = { pendingWrite.await() }
        val grant = launch { coordinator.refresh { snapshot(2) } }
        runCurrent()
        val revoke = launch { coordinator.refresh { snapshot(3, revoked) } }
        runCurrent()
        assertEquals(1, accessLost)
        assertNull(coordinator.verifiedNow(cached))

        revoke.cancel()
        pendingWrite.complete(Unit)
        grant.join()
        revoke.join()
        assertEquals(revoked, cached.state)
    }

    @Test
    fun recoverySignalsVerificationAfterDataStoreHasPublishedTheLease() = runTest {
        coordinator.refresh { snapshot(1) }
        coordinator.refresh { ApiResult.Error("INVALID_TOKEN", "", 401) }
        val finishWrite = CompletableDeferred<Unit>()
        afterWrite = { finishWrite.await() }
        val recovery = launch { coordinator.refresh { snapshot(1, time = serverTime + 1) } }
        runCurrent()
        assertEquals(serverTime + 1, cached.lastSyncedAtUtcMs)
        assertNull(coordinator.verifiedNow(cached))
        assertEquals(1, published)

        finishWrite.complete(Unit)
        recovery.join()
        assertEquals(2, published)
        assertNotNull(coordinator.verifiedNow(cached))
    }

    @Test
    fun diskReadFailureCannotRestoreAnOlderLeaseAfterVerifiedRevocation() = runTest {
        coordinator.refresh { snapshot(1) }
        val stale = cached
        failRead = true
        val result = coordinator.refresh { snapshot(2, revoked) }
        assertEquals("ENTITLEMENT_CACHE_UNAVAILABLE", (result as ApiResult.Error).code)
        assertNull(coordinator.verifiedNow(stale))

        failRead = false
        coordinator.refresh { snapshot(1, time = serverTime + 2) }
        assertNull(coordinator.verifiedNow(cached))
        coordinator.refresh { snapshot(2, revoked, serverTime + 3) }
        assertEquals(revoked, cached.state)
        assertEquals(2L, cached.revision)
    }

    @Test
    fun transientAuthServiceOutagePreservesValidCacheWhileUnauthorizedClearsIt() = runTest {
        coordinator.refresh { snapshot(1) }
        val lease = cached
        val outage = coordinator.refresh {
            ApiResult.Error("AUTH_SERVICE_UNAVAILABLE", "temp", httpStatus = 503, retryable = true)
        }
        assertEquals(503, (outage as ApiResult.Error).httpStatus)
        val verifiedDuringOutage = coordinator.verifiedNow(lease)
        assertNotNull(verifiedDuringOutage)
        assertEquals(
            true,
            vn.paymentalert.engine.entitlement.EntitlementStateMachine.canProcessNotifications(
                lease,
                verifiedDuringOutage!!,
            ),
        )
        assertEquals(0, accessLost)

        val denied = coordinator.refresh {
            ApiResult.Error("INVALID_TOKEN", "revoked", httpStatus = 401, retryable = false)
        }
        assertEquals(401, (denied as ApiResult.Error).httpStatus)
        assertNull(coordinator.verifiedNow(lease))
        assertEquals(1, accessLost)
    }
}
