package vn.paymentalert.engine.entitlement

import vn.paymentalert.engine.model.EntitlementSnapshot
import vn.paymentalert.engine.model.EntitlementState

/**
 * Pure entitlement state machine enforcing FR17 rules:
 * - Fail-closed when state is unknown, expired, pending, on-hold, or revoked.
 * - Offline cache is honored only within its bounded [EntitlementSnapshot.maxOfflineCacheTtlMs]
 *   AND before [EntitlementSnapshot.validUntilUtcMs].
 * - Cancellation ([EntitlementState.SUBSCRIPTION_CANCELED]) remains active until [validUntilUtcMs].
 */
object EntitlementStateMachine {
    private val ACTIVE_STATES = setOf(
        EntitlementState.TRIAL_ACTIVE,
        EntitlementState.SUBSCRIPTION_ACTIVE,
        EntitlementState.SUBSCRIPTION_GRACE_PERIOD,
        EntitlementState.SUBSCRIPTION_CANCELED,
    )

    fun effectiveState(snapshot: EntitlementSnapshot, nowUtcMs: Long): EntitlementState {
        // Offline cache expired -> fail closed until re-synced with server.
        val lastSynced = snapshot.lastSyncedAtUtcMs ?: return EntitlementState.ENTITLEMENT_UNKNOWN
        if (nowUtcMs < lastSynced) {
            // Clock rollback guard: do not blindly extend entitlement if clock jumped backward significantly.
            if (lastSynced - nowUtcMs > CLOCK_SKEW_TOLERANCE_MS) {
                return EntitlementState.ENTITLEMENT_UNKNOWN
            }
        } else if (nowUtcMs - lastSynced > snapshot.maxOfflineCacheTtlMs) {
            return EntitlementState.ENTITLEMENT_UNKNOWN
        }

        val validUntil = snapshot.validUntilUtcMs
        return when (snapshot.state) {
            EntitlementState.TRIAL_ACTIVE -> {
                if (validUntil != null && nowUtcMs < validUntil) EntitlementState.TRIAL_ACTIVE
                else EntitlementState.TRIAL_EXPIRED
            }
            EntitlementState.SUBSCRIPTION_ACTIVE,
            EntitlementState.SUBSCRIPTION_GRACE_PERIOD,
            EntitlementState.SUBSCRIPTION_CANCELED,
            -> {
                if (validUntil != null && nowUtcMs < validUntil) snapshot.state
                else EntitlementState.SUBSCRIPTION_EXPIRED
            }
            else -> snapshot.state
        }
    }

    fun canProcessNotifications(snapshot: EntitlementSnapshot, nowUtcMs: Long): Boolean {
        return effectiveState(snapshot, nowUtcMs) in ACTIVE_STATES
    }

    fun shouldUpdateCache(current: EntitlementSnapshot, incoming: EntitlementSnapshot): Boolean {
        val receivedAt = incoming.lastSyncedAtUtcMs ?: return false
        val cachedAt = current.lastSyncedAtUtcMs ?: return true
        if (receivedAt != cachedAt) return receivedAt > cachedAt

        // Conflicting snapshots with the same server clock value cannot restore access.
        return !canProcessNotifications(incoming, receivedAt) && canProcessNotifications(current, cachedAt)
    }

    fun statusLabelVi(state: EntitlementState): String = when (state) {
        EntitlementState.TRIAL_ELIGIBLE -> "Đủ điều kiện dùng thử 7 ngày"
        EntitlementState.TRIAL_ACTIVE -> "Đang dùng thử 7 ngày"
        EntitlementState.TRIAL_EXPIRED -> "Đã hết hạn dùng thử"
        EntitlementState.SUBSCRIPTION_PENDING -> "Đang chờ xác nhận thanh toán"
        EntitlementState.SUBSCRIPTION_ACTIVE -> "Gói thuê bao đang hoạt động"
        EntitlementState.SUBSCRIPTION_GRACE_PERIOD -> "Đang trong thời gian ân hạn"
        EntitlementState.SUBSCRIPTION_ON_HOLD -> "Tài khoản thanh toán đang tạm giữ"
        EntitlementState.SUBSCRIPTION_CANCELED -> "Đã hủy gia hạn (còn hạn sử dụng)"
        EntitlementState.SUBSCRIPTION_EXPIRED -> "Gói thuê bao đã hết hạn"
        EntitlementState.SUBSCRIPTION_REVOKED -> "Gói thuê bao đã bị thu hồi"
        EntitlementState.ENTITLEMENT_UNKNOWN -> "Chưa xác minh được quyền sử dụng"
    }

    private const val CLOCK_SKEW_TOLERANCE_MS: Long = 5L * 60L * 1000L // 5 phút
}
