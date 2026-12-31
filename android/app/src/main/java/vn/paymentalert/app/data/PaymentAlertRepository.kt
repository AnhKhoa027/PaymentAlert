package vn.paymentalert.app.data

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import vn.paymentalert.app.data.local.AnnouncementRecordEntity
import vn.paymentalert.app.data.local.DedupKeyEntity
import vn.paymentalert.app.data.local.MerchantSessionEntity
import vn.paymentalert.app.data.local.PaymentAlertDatabase
import vn.paymentalert.app.data.local.TransactionEntity
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.model.MerchantSessionStatus
import vn.paymentalert.engine.model.RecordedTransaction
import vn.paymentalert.engine.pipeline.RecordResult
import vn.paymentalert.engine.pipeline.TransactionStore
import java.io.IOException
import java.util.UUID

class PaymentAlertRepository(private val database: PaymentAlertDatabase) : TransactionStore {
    private val transactionDao = database.transactionDao()
    private val sessionDao = database.merchantSessionDao()

    fun transactionsFlow(uid: String): Flow<List<RecordedTransaction>> =
        transactionDao.observeAll(uid).map { rows -> rows.map { it.toDomain() } }

    fun latestSessionFlow(uid: String): Flow<MerchantSessionEntity?> = sessionDao.observeLatest(uid)

    override suspend fun recordIfNew(
        accountUid: String,
        transaction: RecordedTransaction,
        dedupKeys: List<String>,
        stillAuthorized: () -> Boolean,
    ): RecordResult = try {
        database.withTransaction {
            if (!stillAuthorized()) return@withTransaction RecordResult.Unauthorized
            val scopedKeys = dedupKeys.map { "$accountUid:$it" }
            val existingKeys = transactionDao.findDedupKeys(scopedKeys)
            if (existingKeys.isNotEmpty()) {
                val owner = existingKeys.first()
                if (existingKeys.all { it.transactionId == owner.transactionId }) {
                    val missing = scopedKeys - existingKeys.map { it.dedupKey }.toSet()
                    transactionDao.insertDedupKeys(missing.map { owner.copy(dedupKey = it) })
                    if (!stillAuthorized()) throw AuthorizationChanged()
                }
                return@withTransaction RecordResult.Duplicate
            }
            val activeSession = sessionDao.openSession(accountUid)?.takeIf {
                it.status == MerchantSessionStatus.ACTIVE.name
            }
            val record = transaction.copy(sessionId = activeSession?.sessionId)
            insertRecord(accountUid, record, scopedKeys)
            if (!stillAuthorized()) throw AuthorizationChanged()
            RecordResult.Inserted(record)
        }
    } catch (_: AuthorizationChanged) {
        RecordResult.Unauthorized
    } catch (_: SQLiteException) {
        RecordResult.WriteFailed
    } catch (_: IOException) {
        RecordResult.WriteFailed
    }

    private class AuthorizationChanged : RuntimeException()

    private suspend fun insertRecord(accountUid: String, transaction: RecordedTransaction, dedupKeys: List<String>) {
        transactionDao.insertTransaction(TransactionEntity(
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
            accountUid = accountUid,
        ))
        transactionDao.insertDedupKeys(dedupKeys.map { key ->
            DedupKeyEntity(key, transaction.id, transaction.bankId, transaction.recordedAtUtcMs)
        })
        if (transaction.announcementStatus == AnnouncementStatus.QUEUED) {
            transactionDao.insertAnnouncement(AnnouncementRecordEntity(
                announcementId = UUID.randomUUID().toString(),
                transactionId = transaction.id,
                status = AnnouncementStatus.QUEUED.name,
                attemptCount = 0,
                createdAtUtcMs = transaction.recordedAtUtcMs,
                completedAtUtcMs = null,
            ))
        }
    }

    suspend fun updateAnnouncementStatus(transactionId: String, status: AnnouncementStatus) {
        val now = System.currentTimeMillis().takeIf {
            status == AnnouncementStatus.COMPLETED || status == AnnouncementStatus.FAILED
        }
        database.withTransaction {
            transactionDao.updateAnnouncementStatus(transactionId, status.name, now)
            transactionDao.updateTransactionAnnouncementStatus(transactionId, status.name)
        }
    }

    suspend fun startMerchantSession(uid: String, nowMs: Long = System.currentTimeMillis()) = database.withTransaction {
        val open = sessionDao.openSession(uid)
        if (open != null) {
            if (open.status == MerchantSessionStatus.PAUSED.name) {
                sessionDao.updateOpenSession(uid, open.sessionId, MerchantSessionStatus.ACTIVE.name, null)
            }
            return@withTransaction
        }
        sessionDao.insert(MerchantSessionEntity(
            sessionId = UUID.randomUUID().toString(),
            startedAtUtcMs = nowMs,
            endedAtUtcMs = null,
            status = MerchantSessionStatus.ACTIVE.name,
            accountUid = uid,
        ))
    }

    suspend fun updateMerchantSessionStatus(uid: String, sessionId: String, newStatus: MerchantSessionStatus) {
        val endedAt = System.currentTimeMillis().takeIf { newStatus == MerchantSessionStatus.ENDED }
        sessionDao.updateOpenSession(uid, sessionId, newStatus.name, endedAt)
    }

    suspend fun deleteTransaction(uid: String, id: String) = transactionDao.deleteHistory(uid, id)
    suspend fun clearAllHistory(uid: String) = transactionDao.deleteHistory(uid)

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
