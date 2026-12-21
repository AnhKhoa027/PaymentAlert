package vn.paymentalert.app.data.remote

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import vn.paymentalert.engine.entitlement.EntitlementStateMachine
import vn.paymentalert.engine.model.EntitlementSnapshot
import java.io.IOException
import java.util.UUID

internal data class AccountIdentity(val uid: String, val generation: Long)

internal class AccountEntitlementCoordinator(
    private val currentAccount: () -> AccountIdentity?,
    private val read: suspend (String) -> EntitlementSnapshot,
    private val write: suspend (String, EntitlementSnapshot, () -> Boolean) -> Unit,
    private val clear: suspend (String) -> Unit,
    private val elapsedMs: () -> Long,
    private val bootCount: () -> Int?,
    private val onAccessLost: () -> Unit = {},
    private val onVerificationChanged: () -> Unit = {},
) {
    private val mutex = Mutex()
    private val fenceLock = Any()
    @Volatile private var invalidation = 0L
    @Volatile private var blockedAccount: AccountIdentity? = null
    private class PendingDenial(val account: AccountIdentity)
    @Volatile private var pendingDenials = emptySet<PendingDenial>()
    private data class ConfirmedLease(val account: AccountIdentity, val snapshot: EntitlementSnapshot)
    @Volatile private var confirmedLease: ConfirmedLease? = null
    private val initialAccount = currentAccount()
    private val processKey = "${UUID.randomUUID()}:"

    private fun sessionKey(account: AccountIdentity) = "$processKey${account.generation}"

    fun verifiedNow(snapshot: EntitlementSnapshot): Long? {
        val account = currentAccount() ?: return null
        val key = snapshot.cacheSessionKey ?: return null
        if (account == blockedAccount || pendingDenials.any { it.account == account }) return null
        val confirmed = confirmedLease?.takeIf { it.account == account }?.snapshot
        if (confirmed != null &&
            snapshot.copy(autoRenewing = confirmed.autoRenewing, productId = confirmed.productId) != confirmed) return null
        if (snapshot.ownerUid != account.uid ||
            (key != sessionKey(account) && (account != initialAccount || key.startsWith(processKey)))) return null
        return EntitlementStateMachine.verifiedNow(snapshot, elapsedMs(), bootCount())
    }

    suspend fun invalidate(account: AccountIdentity, beforeClear: () -> Unit = {}) {
        synchronized(fenceLock) {
            if (currentAccount() != account) return
            invalidation++
            blockedAccount = account
        }
        onAccessLost()
        withContext(NonCancellable) {
            beforeClear()
            mutex.withLock { clear(account.uid) }
        }
    }

    suspend fun discardPrevious(previous: AccountIdentity) = withContext(NonCancellable) {
        mutex.withLock {
            val current = currentAccount()
            val cached = read(previous.uid)
            if (current?.uid != previous.uid || cached.cacheSessionKey != sessionKey(current)) {
                clear(previous.uid)
            }
        }
    }

    suspend fun refresh(
        request: suspend (AccountIdentity) -> ApiResult<EntitlementSnapshot>,
    ): ApiResult<EntitlementSnapshot> {
        val generation = invalidation
        val account = currentAccount()
            ?: return ApiResult.Error("UNAUTHENTICATED", "Vui lòng đăng nhập Google.")
        fun isCurrent() = currentAccount() == account && invalidation == generation
        val start = elapsedMs()
        val boot = bootCount()
        val result = request(account)
        val accessDenied = result is ApiResult.Error &&
            (result.code == "ACCOUNT_DELETION_REQUESTED" || result.httpStatus == 401 || result.httpStatus == 403)
        if (accessDenied) {
            synchronized(fenceLock) {
                if (!isCurrent()) return accountChanged
                invalidation++
                blockedAccount = account
            }
            onAccessLost()
            return try {
                withContext(NonCancellable) {
                    mutex.withLock { clear(account.uid) }
                }
                result
            } catch (_: IOException) {
                cacheUnavailable
            }
        }
        val pending = if (result is ApiResult.Success) synchronized(fenceLock) {
            val incoming = result.data
            val confirmed = confirmedLease?.takeIf { it.account == account }?.snapshot
            val now = incoming.lastSyncedAtUtcMs
            if (isCurrent() && incoming.ownerUid == account.uid && incoming.revision != null &&
                now != null && !EntitlementStateMachine.canProcessNotifications(incoming, now) &&
                (confirmed == null || EntitlementStateMachine.shouldUpdateCache(confirmed, incoming))) {
                PendingDenial(account).also { pendingDenials = pendingDenials + it }
            } else null
        } else null
        try {
            return if (pending == null) {
                applyResponse(account, start, boot, result, false, ::isCurrent)
            } else withContext(NonCancellable) {
                onAccessLost()
                applyResponse(account, start, boot, result, true, ::isCurrent)
            }
        } catch (_: IOException) {
            synchronized(fenceLock) {
                if (!isCurrent()) return accountChanged
                blockedAccount = account
                if (pending != null && result is ApiResult.Success) {
                    val confirmed = confirmedLease?.takeIf { it.account == account }?.snapshot
                    if (confirmed == null || EntitlementStateMachine.shouldUpdateCache(confirmed, result.data)) {
                        confirmedLease = ConfirmedLease(account, result.data)
                    }
                }
            }
            if (pending == null) onAccessLost()
            withContext(NonCancellable) {
                try {
                    mutex.withLock {
                        if (isCurrent() && blockedAccount == account) clear(account.uid)
                    }
                } catch (_: IOException) {
                    // Keep the in-memory fence while the storage is unavailable.
                }
            }
            return cacheUnavailable
        } finally {
            if (pending != null) {
                synchronized(fenceLock) { pendingDenials = pendingDenials - pending }
            }
            onVerificationChanged()
        }
    }

    private suspend fun applyResponse(
        account: AccountIdentity,
        start: Long,
        boot: Int?,
        result: ApiResult<EntitlementSnapshot>,
        alreadyStopped: Boolean,
        isCurrent: () -> Boolean,
    ): ApiResult<EntitlementSnapshot> = mutex.withLock {
        if (!isCurrent()) return@withLock accountChanged
        if (result is ApiResult.Error) return@withLock result
        val snapshot = (result as ApiResult.Success).data
        val revision = snapshot.revision
        if (snapshot.ownerUid != account.uid || revision == null) {
            return@withLock ApiResult.Error("INVALID_RESPONSE", "Phản hồi quyền sử dụng không hợp lệ.")
        }
        val current = read(account.uid)
        if (!isCurrent()) return@withLock accountChanged
        val confirmed = confirmedLease?.takeIf { it.account == account }?.snapshot
        val confirmedRevision = confirmed?.revision
        if (confirmed != null && confirmedRevision != null &&
            (revision < confirmedRevision ||
                (revision == confirmedRevision && snapshot.state != confirmed.state &&
                    !EntitlementStateMachine.shouldUpdateCache(confirmed, snapshot)))) {
            return@withLock ApiResult.Success(confirmed)
        }
        val selected = withContext(NonCancellable) {
            if (!EntitlementStateMachine.shouldUpdateCache(current, snapshot)) return@withContext current
            val stamped = snapshot.copy(
                requestElapsedMs = start, bootCount = boot, cacheSessionKey = sessionKey(account),
            )
            val now = EntitlementStateMachine.verifiedNow(stamped, elapsedMs(), bootCount())
            val denied = now == null || !EntitlementStateMachine.canProcessNotifications(stamped, now)
            synchronized(fenceLock) {
                if (!isCurrent()) return@withContext current
                if (denied) blockedAccount = account
                confirmedLease = ConfirmedLease(account, stamped)
            }
            if (denied && !alreadyStopped) onAccessLost()
            write(account.uid, stamped, isCurrent)
            synchronized(fenceLock) {
                if (isCurrent()) blockedAccount = null
            }
            stamped
        }
        if (isCurrent()) ApiResult.Success(selected) else accountChanged
    }

    private val accountChanged =
        ApiResult.Error("ACCOUNT_CHANGED", "Quyền sử dụng đã thay đổi. Vui lòng thử lại.")
    private val cacheUnavailable =
        ApiResult.Error("ENTITLEMENT_CACHE_UNAVAILABLE", "Không thể lưu trạng thái quyền sử dụng. Vui lòng thử lại.")
}
