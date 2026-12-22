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
    val entitlement: EntitlementSnapshot,
    val enabledBankIds: Set<String>,
    val activeSessionId: String?,
    val announcementsPaused: Boolean,
    val listenerConnectedAtUtcMs: Long,
    val announcementTemplate: String = AnnouncementFormatter.DEFAULT_TEMPLATE,
    val allowExperimentalPackageOverride: Boolean = false,
    val entitlementNowUtcMs: Long? = null,
    val stillAuthorized: () -> Boolean = { true },
)

data class NotificationText(val title: String, val text: String, val bigText: String?)

interface TransactionStore {
    /**
     * Atomically checks [dedupKey], inserts [transaction] + [dedupKey] + optional announcement row.
     * Returns true if inserted, false if [dedupKey] already exists.
     */
    suspend fun recordIfNew(transaction: RecordedTransaction, dedupKey: String): Boolean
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
        readText: (() -> NotificationText)? = null,
    ): PipelineResult {
        val nowMs = nowProvider()

        // 1. Explicit informed consent gate (fail-closed before reading content).
        if (!context.consentGranted) {
            return PipelineResult.Ignored("consent_not_granted")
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
            allowExperimentalPackageOverride = context.allowExperimentalPackageOverride,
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
        val notification = readText?.invoke()?.let {
            payload.copy(title = it.title, text = it.text, bigText = it.bigText)
        } ?: payload
        val parsed = when (val result = parser.parse(notification)) {
            is ParseResult.Ignored -> return PipelineResult.Ignored(result.reason)
            is ParseResult.Incoming -> result.transaction
        }

        // 6. Validate strictly as confident incoming integer-VND transaction.
        val validated = when (val result = TransactionClassifier.validateIncoming(parsed)) {
            is TransactionValidationResult.Rejected -> return PipelineResult.Ignored(result.reason)
            is TransactionValidationResult.Valid -> result.transaction
        }

        // 7. Compute deterministic dedup key (never merges separate transactions solely by amount).
        val dedupKey = DeduplicationKeyBuilder.build(validated, payload.notificationKey)
        val shouldAnnounce = !context.announcementsPaused
        val record = RecordedTransaction(
            id = idProvider(),
            bankId = validated.bankId,
            amountVnd = validated.amountVnd,
            eventAtUtcMs = validated.eventAtUtcMs,
            recordedAtUtcMs = nowMs,
            sessionId = context.activeSessionId,
            transactionReference = validated.transactionReference,
            maskedAccountIdentifier = validated.maskedAccountIdentifier,
            parserVersion = validated.parserVersion,
            announcementStatus = if (shouldAnnounce) AnnouncementStatus.QUEUED else AnnouncementStatus.SKIPPED,
        )

        // 8. Atomic deduplicated persistence.
        if (!context.stillAuthorized()) return PipelineResult.Ignored("authorization_changed")
        val inserted = store.recordIfNew(record, dedupKey)
        if (!inserted) {
            return PipelineResult.Duplicate(dedupKey)
        }

        // 9. Prepare speech text only if merchant announcements are active.
        val announcementText = if (shouldAnnounce) {
            AnnouncementFormatter.formatIncoming(
                amountVnd = record.amountVnd,
                bankDisplayName = bank.displayName,
                template = context.announcementTemplate,
            )
        } else {
            null
        }

        return PipelineResult.Accepted(
            transaction = record,
            dedupKey = dedupKey,
            announcementText = announcementText,
        )
    }
}
