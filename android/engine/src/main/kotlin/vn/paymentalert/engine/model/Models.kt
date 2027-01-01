package vn.paymentalert.engine.model

enum class ParserStatus {
    EXPERIMENTAL,
    VERIFIED,
    TEMPORARILY_UNSUPPORTED,
    DISABLED,
}

enum class TransactionDirection {
    INCOMING,
    OUTGOING,
    UNKNOWN,
}

enum class TransactionClassification {
    INCOMING_TRANSACTION,
    OUTGOING_TRANSACTION,
    OTP,
    PROMOTIONAL,
    BALANCE_UPDATE,
    REVERSAL_OR_CORRECTION,
    UNSUPPORTED,
    UNKNOWN,
}

enum class AnnouncementStatus {
    QUEUED,
    SPEAKING,
    COMPLETED,
    FAILED,
    SKIPPED,
}

enum class MerchantSessionStatus {
    ACTIVE,
    PAUSED,
    ENDED,
}

enum class EntitlementState {
    TRIAL_ELIGIBLE,
    TRIAL_ACTIVE,
    TRIAL_EXPIRED,
    SUBSCRIPTION_PENDING,
    SUBSCRIPTION_ACTIVE,
    SUBSCRIPTION_GRACE_PERIOD,
    SUBSCRIPTION_ON_HOLD,
    SUBSCRIPTION_CANCELED,
    SUBSCRIPTION_EXPIRED,
    SUBSCRIPTION_REVOKED,
    ENTITLEMENT_UNKNOWN,
}

data class BankDefinition(
    val bankId: String,
    val displayName: String,
    val shortName: String,
    val parserVersion: String,
    val status: ParserStatus,
    val verifiedSources: Map<String, Set<String>> = emptyMap(),
    val troubleshootingHintVi: String,
    val notificationKeyIdentifiesTransaction: Boolean = false,
)

/**
 * Ephemeral in-memory input extracted from an Android StatusBarNotification.
 * Never persisted to Room, logged, or transmitted over the network.
 */
data class NotificationPayload(
    val packageName: String,
    val signingCertSha256: String?,
    val notificationKey: String,
    val title: String,
    val text: String,
    val bigText: String? = null,
    val postTimeMs: Long,
    val isGroupSummary: Boolean = false,
) {
    fun combinedText(): String = listOf(title, bigText.orEmpty(), text)
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
        .joinToString(" ")
        .trim()
}

data class ParsedTransaction(
    val bankId: String,
    val amountVnd: Long,
    val direction: TransactionDirection,
    val classification: TransactionClassification,
    val eventAtUtcMs: Long,
    val transactionReference: String? = null,
    val maskedAccountIdentifier: String? = null,
    val parserVersion: String,
    val confidence: Double,
)

sealed interface ParseResult {
    data class Incoming(val transaction: ParsedTransaction) : ParseResult
    data class Ignored(val classification: TransactionClassification, val reason: String) : ParseResult
}

sealed interface TransactionValidationResult {
    data class Valid(val transaction: ParsedTransaction) : TransactionValidationResult
    data class Rejected(val reason: String) : TransactionValidationResult
}

data class EntitlementSnapshot(
    val state: EntitlementState,
    val validUntilUtcMs: Long?,
    val lastSyncedAtUtcMs: Long?,
    val maxOfflineCacheTtlMs: Long = DEFAULT_MAX_OFFLINE_CACHE_TTL_MS,
    val autoRenewing: Boolean = false,
    val productId: String? = null,
    val revision: Long? = null,
    val ownerUid: String? = null,
    val requestElapsedMs: Long? = null,
    val bootCount: Int? = null,
    val cacheSessionKey: String? = null,
    val trialStartedAtUtcMs: Long? = null,
    val subscriptionStartedAtUtcMs: Long? = null,
) {
    companion object {
        const val DEFAULT_MAX_OFFLINE_CACHE_TTL_MS: Long = 24L * 60L * 60L * 1000L // 24 giờ
    }
}

data class RecordedTransaction(
    val id: String,
    val bankId: String,
    val amountVnd: Long,
    val eventAtUtcMs: Long,
    val recordedAtUtcMs: Long,
    val sessionId: String? = null,
    val transactionReference: String? = null,
    val maskedAccountIdentifier: String? = null,
    val parserVersion: String,
    val announcementStatus: AnnouncementStatus,
)

sealed interface PipelineResult {
    data class Accepted(
        val transaction: RecordedTransaction,
        val dedupKey: String,
        val announcementText: String?,
    ) : PipelineResult

    data class Ignored(val reason: String) : PipelineResult
    data class Duplicate(val dedupKey: String) : PipelineResult
}

sealed interface OrderMatchResult {
    data class Matched(val transaction: RecordedTransaction) : OrderMatchResult
    data class MultipleMatches(val matches: List<RecordedTransaction>) : OrderMatchResult
    data class DifferentAmount(val closest: RecordedTransaction, val differenceVnd: Long) : OrderMatchResult
    data object NoMatch : OrderMatchResult
}
