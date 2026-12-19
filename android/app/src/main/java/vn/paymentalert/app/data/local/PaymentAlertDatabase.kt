package vn.paymentalert.app.data.local

import androidx.room.Database
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["bankId"]),
        Index(value = ["eventAtUtcMs"]),
        Index(value = ["sessionId"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val bankId: String,
    val amountVnd: Long,
    val eventAtUtcMs: Long,
    val recordedAtUtcMs: Long,
    val sessionId: String?,
    val transactionReference: String?,
    val maskedAccountIdentifier: String?,
    val parserVersion: String,
    val announcementStatus: String,
)

@Entity(
    tableName = "dedup_keys",
    indices = [Index(value = ["transactionId"])],
)
data class DedupKeyEntity(
    @PrimaryKey val dedupKey: String,
    val transactionId: String,
    val bankId: String,
    val createdAtUtcMs: Long,
)

@Entity(tableName = "merchant_sessions")
data class MerchantSessionEntity(
    @PrimaryKey val sessionId: String,
    val startedAtUtcMs: Long,
    val endedAtUtcMs: Long?,
    val status: String,
)

@Entity(
    tableName = "announcements",
    indices = [Index(value = ["transactionId"])],
)
data class AnnouncementRecordEntity(
    @PrimaryKey val announcementId: String,
    val transactionId: String,
    val status: String,
    val attemptCount: Int,
    val createdAtUtcMs: Long,
    val completedAtUtcMs: Long?,
)

@Entity(tableName = "bank_preferences")
data class BankPreferenceEntity(
    @PrimaryKey val bankId: String,
    val enabled: Boolean,
    val configVersion: String,
)

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY eventAtUtcMs DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY eventAtUtcMs DESC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(entity: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDedupKey(entity: DedupKeyEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnouncement(entity: AnnouncementRecordEntity)

    @Query("UPDATE announcements SET status = :status, completedAtUtcMs = :completedAtUtcMs, attemptCount = attemptCount + 1 WHERE transactionId = :transactionId")
    suspend fun updateAnnouncementStatus(transactionId: String, status: String, completedAtUtcMs: Long?)

    @Query("UPDATE transactions SET announcementStatus = :status WHERE id = :transactionId")
    suspend fun updateTransactionAnnouncementStatus(transactionId: String, status: String)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM dedup_keys WHERE transactionId = :transactionId")
    suspend fun deleteDedupByTransactionId(transactionId: String)

    @Query("DELETE FROM announcements WHERE transactionId = :transactionId")
    suspend fun deleteAnnouncementByTransactionId(transactionId: String)

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM dedup_keys")
    suspend fun clearDedupKeys()

    @Query("DELETE FROM announcements")
    suspend fun clearAnnouncements()

    @Transaction
    suspend fun recordIfNew(
        transaction: TransactionEntity,
        dedupKey: DedupKeyEntity,
        announcement: AnnouncementRecordEntity?,
    ): Boolean {
        val insertedId = insertDedupKey(dedupKey)
        if (insertedId == -1L) return false
        insertTransaction(transaction)
        if (announcement != null) {
            insertAnnouncement(announcement)
        }
        return true
    }

    @Transaction
    suspend fun deleteTransactionCascade(id: String) {
        deleteAnnouncementByTransactionId(id)
        deleteDedupByTransactionId(id)
        deleteById(id)
    }

    @Transaction
    suspend fun clearAllFinancialHistory() {
        clearAnnouncements()
        clearDedupKeys()
        clearTransactions()
    }
}

@Dao
interface MerchantSessionDao {
    @Query("SELECT * FROM merchant_sessions ORDER BY startedAtUtcMs DESC LIMIT 1")
    fun observeLatest(): Flow<MerchantSessionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: MerchantSessionEntity)
}

@Dao
interface BankPreferenceDao {
    @Query("SELECT * FROM bank_preferences")
    fun observeAll(): Flow<List<BankPreferenceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pref: BankPreferenceEntity)
}

@Database(
    entities = [
        TransactionEntity::class,
        DedupKeyEntity::class,
        MerchantSessionEntity::class,
        AnnouncementRecordEntity::class,
        BankPreferenceEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class PaymentAlertDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun merchantSessionDao(): MerchantSessionDao
    abstract fun bankPreferenceDao(): BankPreferenceDao
}
