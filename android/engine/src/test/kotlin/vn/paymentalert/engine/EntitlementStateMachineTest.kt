package vn.paymentalert.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.engine.entitlement.EntitlementStateMachine
import vn.paymentalert.engine.model.EntitlementSnapshot
import vn.paymentalert.engine.model.EntitlementState

class EntitlementStateMachineTest {
    private val now = 1_700_000_000_000L
    private val oneHour = 3_600_000L

    @Test
    fun staleOrTiedGrantCannotReplaceDeniedSnapshot() {
        val allowed = EntitlementSnapshot(EntitlementState.SUBSCRIPTION_ACTIVE, now + oneHour, now, revision = 4)
        val denied = EntitlementSnapshot(EntitlementState.SUBSCRIPTION_REVOKED, null, now, revision = 5)
        val machine = EntitlementStateMachine
        assertFalse(machine.shouldUpdateCache(denied, allowed.copy(lastSyncedAtUtcMs = now - 1)))
        assertFalse(machine.shouldUpdateCache(denied, allowed))
        assertTrue(machine.shouldUpdateCache(allowed, denied))
        assertFalse(machine.shouldUpdateCache(denied, allowed.copy(lastSyncedAtUtcMs = now + 1)))
        assertFalse(machine.shouldUpdateCache(denied, allowed.copy(revision = 5, lastSyncedAtUtcMs = now + 1)))
        assertTrue(machine.shouldUpdateCache(denied, allowed.copy(revision = 6)))
        assertTrue(machine.shouldUpdateCache(allowed, denied.copy(revision = 4)))
    }

    @Test
    fun restoredCacheUsesSameBootMonotonicTimeAndExpiresAtDeadline() {
        val snapshot = EntitlementSnapshot(
            EntitlementState.TRIAL_ACTIVE, now + oneHour, now,
            maxOfflineCacheTtlMs = 2000, revision = 1, requestElapsedMs = 500, bootCount = 3,
        )
        val machine = EntitlementStateMachine
        assertEquals(now + 1000, machine.verifiedNow(snapshot.copy(), 1500, 3))
        assertEquals(null, machine.verifiedNow(snapshot, 1500, 4))
        assertEquals(null, machine.verifiedNow(snapshot, 499, 3))
        assertEquals(null, machine.verifiedNow(snapshot.copy(revision = null), 1500, 3))
        assertFalse(machine.canProcessNotifications(snapshot, machine.verifiedNow(snapshot, 2500, 3)!!))
        assertTrue(machine.shouldUpdateCache(snapshot, snapshot.copy(lastSyncedAtUtcMs = now + 5000)))
    }

    @Test
    fun activeTrialWithinOfflineTtlAllowsProcessing() {
        val snap = EntitlementSnapshot(
            state = EntitlementState.TRIAL_ACTIVE,
            validUntilUtcMs = now + 7 * 24 * oneHour,
            lastSyncedAtUtcMs = now - oneHour,
        )
        assertTrue(EntitlementStateMachine.canProcessNotifications(snap, now))
        assertEquals(EntitlementState.TRIAL_ACTIVE, EntitlementStateMachine.effectiveState(snap, now))
    }

    @Test
    fun expiredTrialBlocksProcessing() {
        val snap = EntitlementSnapshot(
            state = EntitlementState.TRIAL_ACTIVE,
            validUntilUtcMs = now - 1L,
            lastSyncedAtUtcMs = now - oneHour,
        )
        assertFalse(EntitlementStateMachine.canProcessNotifications(snap, now))
        assertEquals(EntitlementState.TRIAL_EXPIRED, EntitlementStateMachine.effectiveState(snap, now))
    }

    @Test
    fun canceledSubscriptionStaysActiveUntilValidUntil() {
        val snap = EntitlementSnapshot(
            state = EntitlementState.SUBSCRIPTION_CANCELED,
            validUntilUtcMs = now + oneHour,
            lastSyncedAtUtcMs = now,
        )
        assertTrue(EntitlementStateMachine.canProcessNotifications(snap, now))
        assertFalse(EntitlementStateMachine.canProcessNotifications(snap, now + oneHour))
    }

    @Test
    fun staleOfflineCacheFailsClosed() {
        val snap = EntitlementSnapshot(
            state = EntitlementState.SUBSCRIPTION_ACTIVE,
            validUntilUtcMs = now + 30 * 24 * oneHour,
            lastSyncedAtUtcMs = now - (25 * oneHour),
            maxOfflineCacheTtlMs = 24 * oneHour,
        )
        assertFalse(EntitlementStateMachine.canProcessNotifications(snap, now))
        assertEquals(EntitlementState.ENTITLEMENT_UNKNOWN, EntitlementStateMachine.effectiveState(snap, now))
    }

    @Test
    fun pendingOnHoldRevokedUnknownBlockProcessing() {
        listOf(
            EntitlementState.SUBSCRIPTION_PENDING,
            EntitlementState.SUBSCRIPTION_ON_HOLD,
            EntitlementState.SUBSCRIPTION_REVOKED,
            EntitlementState.ENTITLEMENT_UNKNOWN,
            EntitlementState.TRIAL_ELIGIBLE,
        ).forEach { state ->
            val snap = EntitlementSnapshot(state, now + oneHour, now)
            assertFalse("Expected $state to block processing", EntitlementStateMachine.canProcessNotifications(snap, now))
        }
    }
}
