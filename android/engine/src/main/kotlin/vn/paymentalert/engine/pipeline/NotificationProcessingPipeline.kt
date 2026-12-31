package vn.paymentalert.engine.pipeline

import vn.paymentalert.engine.deduplication.DeduplicationKeyBuilder
import vn.paymentalert.engine.entitlement.EntitlementStateMachine
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.model.EntitlementSnapshot
import vn.paymentalert.engine.model.NotificationPayload
import vn.paymentalert.engine.model.ParseResult
import vn.paymentalert.engine.model.PipelineResult
import vn.paymentalert.engine.model.RecordedTransaction
import vn.paymentalert.engine.model.TransactionValidationResult
import vn.paymentalert.engine.parser.BankNotificationParser
import vn.paymentalert.engine.parser.BankRegistry
import vn.paymentalert.engine.speech.AnnouncementFormatter
import vn.paymentalert.engine.validation.TransactionClassifier
import java.util.UUID

data class PipelineContext(
    val consentGranted: Boolean,
    val accountUid: String,
    val entitlement: EntitlementSnapshot,
    val enabledBankIds: Set<String>,
    val announcementsPaused: Boolean,
    val listenerConnectedAtUtcMs: Long,
    val announcementTemplate: String = AnnouncementFormatter.DEFAULT_TEMPLATE,
    val entitlementNowUtcMs: Long? = null,
    val stillAuthorized: () -> Boolean = { true },
)

data class NotificationText(val title: String, val text: String, val bigText: String?)

interface TransactionStore {
    /**
     * Checks all keys and inserts the transaction and announcement atomically for the account.
     */
    suspend fun recordIfNew(
        accountUid: String,
        transaction: RecordedTransaction,
        dedupKeys: List<String>,
        stillAuthorized: () -> Boolean,
    ): RecordResult
}

sealed interface RecordResult {
    data class Inserted(val transaction: RecordedTransaction) : RecordResult
    data object Duplicate : RecordResult
    data object Unauthorized : RecordResult
    data object WriteFailed : RecordResult
}

/**
 * Core local-first notification pipeline.
 * Strictly checks consent, entitlement, reconnect cutoff, group summary,
 * source bank identity + signing cert BEFORE reading/parsing notification text.
 */
class NotificationProcessingPipeline(
    private val bankRegistry: BankRegistry,
    private val parserFactory: (bankId: String) -> BankNotificationParser?,
    private val store: TransactionStore,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val idProvider: () -> String = { UUID.randomUUID().toString() },
) {
    suspend fun process(
        payload: NotificationPayload,
        context: PipelineContext,
        readText: (() -> NotificationText?)? = null,
    ): PipelineResult {
        val nowMs = nowProvider()

        // 1. Explicit informed consent gate (fail-closed before reading content).
        if (!context.consentGranted) {
            return PipelineResult.Ignored("consent_not_granted")
        }
        if (context.accountUid.isBlank()) return PipelineResult.Ignored("account_unavailable")
        if (context.announcementsPaused) return PipelineResult.Ignored("announcements_paused")
        if (payload.notificationKey.isBlank() || payload.postTimeMs <= 0) {
            return PipelineResult.Ignored("missing_notification_identity")
        }

        // 2. Server-verified entitlement gate with bounded offline TTL (fail-closed before reading content).
        if (!EntitlementStateMachine.canProcessNotifications(context.entitlement, context.entitlementNowUtcMs ?: nowMs)) {
            return PipelineResult.Ignored("entitlement_inactive")
        }

        // 3. Ignore group summary & old notifications posted prior to listener reconnection.
        if (payload.isGroupSummary) {
            return PipelineResult.Ignored("group_summary")
        }
        if (payload.postTimeMs < context.listenerConnectedAtUtcMs) {
            return PipelineResult.Ignored("stale_notification_before_reconnect")
        }

        // 4. Verify source bank package + signing certificate against BankRegistry.
        val bank = bankRegistry.findVerifiedBank(
            packageName = payload.packageName,
            signingCertSha256 = payload.signingCertSha256,
        ) ?: return PipelineResult.Ignored("untrusted_or_unverified_source")

        if (!context.enabledBankIds.contains(bank.bankId)) {
            return PipelineResult.Ignored("bank_disabled_by_user")
        }

        // 5. Parse notification using bank-specific parser.
        val parser = parserFactory(bank.bankId)
            ?: return PipelineResult.Ignored("parser_unavailable")
        if (parser.bankId != bank.bankId || parser.parserVersion != bank.parserVersion) {
            return PipelineResult.Ignored("parser_identity_mismatch")
        }
        if (!context.stillAuthorized()) return PipelineResult.Ignored("authorization_changed")
        val notification = if (readText == null) {
            payload
        } else {
            val fields = readText() ?: return PipelineResult.Ignored("notification_content_unavailable")
            payload.copy(title = fields.title, text = fields.text, bigText = fields.bigText)
        }
        if (listOf(notification.title, notification.text, notification.bigText.orEmpty()).any { it.length > 4_096 }) {
            return PipelineResult.Ignored("notification_text_too_long")
        }
        val parsed = when (val result = parser.parse(notification)) {
            is ParseResult.Ignored -> return PipelineResult.Ignored(result.reason)
            is ParseResult.Incoming -> result.transaction
        }
        if (parsed.bankId != bank.bankId || parsed.parserVersion != parser.parserVersion) {
            return PipelineResult.Ignored("parser_identity_mismatch")
        }

        // 6. Validate strictly as confident incoming integer-VND transaction.
        val validated = when (val result = TransactionClassifier.validateIncoming(parsed)) {
            is TransactionValidationResult.Rejected -> return PipelineResult.Ignored(result.reason)
            is TransactionValidationResult.Valid -> result.transaction
        }

        // 7. Compute deterministic dedup key (never merges separate transactions solely by amount).
        if (validated.transactionReference.isNullOrBlank() && !bank.notificationKeyIdentifiesTransaction) {
            return PipelineResult.Ignored("ambiguous_transaction_identity")
        }
        val dedupKeys = DeduplicationKeyBuilder.keys(
            validated, payload.notificationKey, bank.notificationKeyIdentifiesTransaction,
        )
        val record = RecordedTransaction(
            id = idProvider(),
            bankId = validated.bankId,
            amountVnd = validated.amountVnd,
            eventAtUtcMs = validated.eventAtUtcMs,
            recordedAtUtcMs = nowMs,
            sessionId = null,
            transactionReference = validated.transactionReference,
            maskedAccountIdentifier = validated.maskedAccountIdentifier,
            parserVersion = validated.parserVersion,
            announcementStatus = AnnouncementStatus.QUEUED,
        )

        // 8. Atomic deduplicated persistence.
        if (!context.stillAuthorized()) return PipelineResult.Ignored("authorization_changed")
        val recorded = when (val write = store.recordIfNew(context.accountUid, record, dedupKeys, context.stillAuthorized)) {
            is RecordResult.Inserted -> write.transaction
            RecordResult.Duplicate -> return PipelineResult.Duplicate(dedupKeys.first())
            RecordResult.Unauthorized -> return PipelineResult.Ignored("authorization_changed")
            RecordResult.WriteFailed -> return PipelineResult.Ignored("transaction_write_failed")
        }

        // 9. Prepare speech text only if merchant announcements are active.
        val announcementText = AnnouncementFormatter.formatIncoming(
            amountVnd = recorded.amountVnd,
            bankDisplayName = bank.displayName,
            template = context.announcementTemplate,
        )

        return PipelineResult.Accepted(
            transaction = recorded,
            dedupKey = dedupKeys.first(),
            announcementText = announcementText,
        )
    }
}
