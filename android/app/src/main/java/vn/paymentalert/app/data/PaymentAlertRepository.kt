package vn.paymentalert.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import vn.paymentalert.app.data.local.AnnouncementRecordEntity
import vn.paymentalert.app.data.local.DedupKeyEntity
import vn.paymentalert.app.data.local.MerchantSessionDao
import vn.paymentalert.app.data.local.MerchantSessionEntity
import vn.paymentalert.app.data.local.TransactionDao
import vn.paymentalert.app.data.local.TransactionEntity
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.model.MerchantSessionStatus
import vn.paymentalert.engine.model.RecordedTransaction
import vn.paymentalert.engine.pipeline.TransactionStore
import java.util.UUID

class PaymentAlertRepository(
    private val transactionDao: TransactionDao,
    private val sessionDao: MerchantSessionDao,
) : TransactionStore {

    val transactionsFlow: Flow<List<RecordedTransaction>> =
        transactionDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    val latestSessionFlow: Flow<MerchantSessionEntity?> = sessionDao.observeLatest()

    override suspend fun recordIfNew(transaction: RecordedTransaction, dedupKey: String): Boolean {
        val entity = TransactionEntity(
            id = transaction.id,
            bankId = transaction.bankId,
            amountVnd = transaction.amountVnd,
            eventAtUtcMs = transaction.eventAtUtcMs,
            recordedAtUtcMs = transaction.recordedAtUtcMs,
            sessionId = transaction.sessionId,
            transactionReference = transaction.transactionReference,
            maskedAccountIdentifier = transaction.maskedAccountIdentifier,
            parserVersion = transaction.parserVersion,
            announcementStatus = transaction.announcementStatus.name,
        )
        val dedupEntity = DedupKeyEntity(
            dedupKey = dedupKey,
            transactionId = transaction.id,
            bankId = transaction.bankId,
            createdAtUtcMs = transaction.recordedAtUtcMs,
        )
        val announcementEntity = if (transaction.announcementStatus == AnnouncementStatus.QUEUED) {
            AnnouncementRecordEntity(
                announcementId = UUID.randomUUID().toString(),
                transactionId = transaction.id,
                status = AnnouncementStatus.QUEUED.name,
                attemptCount = 0,
                createdAtUtcMs = transaction.recordedAtUtcMs,
                completedAtUtcMs = null,
            )
        } else {
            null
        }
        return transactionDao.recordIfNew(entity, dedupEntity, announcementEntity)
    }

    suspend fun updateAnnouncementStatus(transactionId: String, status: AnnouncementStatus) {
        val now = if (status == AnnouncementStatus.COMPLETED || status == AnnouncementStatus.FAILED) {
            System.currentTimeMillis()
        } else {
            null
        }
        transactionDao.updateAnnouncementStatus(transactionId, status.name, now)
        transactionDao.updateTransactionAnnouncementStatus(transactionId, status.name)
    }

    suspend fun startMerchantSession(nowMs: Long = System.currentTimeMillis()): String {
        val id = UUID.randomUUID().toString()
        sessionDao.upsert(
            MerchantSessionEntity(
                sessionId = id,
                startedAtUtcMs = nowMs,
                endedAtUtcMs = null,
                status = MerchantSessionStatus.ACTIVE.name,
            ),
        )
        return id
    }

    suspend fun updateMerchantSessionStatus(session: MerchantSessionEntity, newStatus: MerchantSessionStatus) {
        sessionDao.upsert(
            session.copy(
                status = newStatus.name,
                endedAtUtcMs = if (newStatus == MerchantSessionStatus.ENDED) System.currentTimeMillis() else session.endedAtUtcMs,
            ),
        )
    }

    suspend fun deleteTransaction(id: String) = transactionDao.deleteTransactionCascade(id)

    suspend fun clearAllHistory() = transactionDao.clearAllFinancialHistory()

    private fun TransactionEntity.toDomain() = RecordedTransaction(
        id = id,
        bankId = bankId,
        amountVnd = amountVnd,
        eventAtUtcMs = eventAtUtcMs,
        recordedAtUtcMs = recordedAtUtcMs,
        sessionId = sessionId,
        transactionReference = transactionReference,
        maskedAccountIdentifier = maskedAccountIdentifier,
        parserVersion = parserVersion,
        announcementStatus = runCatching { AnnouncementStatus.valueOf(announcementStatus) }
            .getOrDefault(AnnouncementStatus.SKIPPED),
    )
}
