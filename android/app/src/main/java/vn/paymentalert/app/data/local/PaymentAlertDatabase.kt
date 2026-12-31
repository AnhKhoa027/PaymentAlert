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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["bankId"]),
        Index(value = ["eventAtUtcMs"]),
        Index(value = ["sessionId"]),
        Index(value = ["accountUid", "eventAtUtcMs"]),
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
    val accountUid: String?,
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

@Entity(tableName = "merchant_sessions", indices = [Index(value = ["accountUid", "startedAtUtcMs"])])
data class MerchantSessionEntity(
    @PrimaryKey val sessionId: String,
    val startedAtUtcMs: Long,
    val endedAtUtcMs: Long?,
    val status: String,
    val accountUid: String?,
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
    @Query("SELECT * FROM transactions WHERE accountUid = :uid ORDER BY eventAtUtcMs DESC")
    fun observeAll(uid: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM dedup_keys WHERE dedupKey IN (:keys)")
    suspend fun findDedupKeys(keys: List<String>): List<DedupKeyEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(entity: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDedupKeys(entities: List<DedupKeyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnouncement(entity: AnnouncementRecordEntity)

    @Query("UPDATE announcements SET status = :status, completedAtUtcMs = :completedAtUtcMs, attemptCount = attemptCount + 1 WHERE transactionId = :transactionId")
    suspend fun updateAnnouncementStatus(transactionId: String, status: String, completedAtUtcMs: Long?)

    @Query("UPDATE transactions SET announcementStatus = :status WHERE id = :transactionId")
    suspend fun updateTransactionAnnouncementStatus(transactionId: String, status: String)

    @Query("DELETE FROM transactions WHERE accountUid = :uid AND (:id IS NULL OR id = :id)")
    suspend fun deleteTransactions(uid: String, id: String?)

    @Query("DELETE FROM dedup_keys WHERE transactionId IN (SELECT id FROM transactions WHERE accountUid = :uid AND (:id IS NULL OR id = :id))")
    suspend fun deleteDedupKeys(uid: String, id: String?)

    @Query("DELETE FROM announcements WHERE transactionId IN (SELECT id FROM transactions WHERE accountUid = :uid AND (:id IS NULL OR id = :id))")
    suspend fun deleteAnnouncements(uid: String, id: String?)

    @Transaction
    suspend fun deleteHistory(uid: String, id: String? = null) {
        deleteAnnouncements(uid, id)
        deleteDedupKeys(uid, id)
        deleteTransactions(uid, id)
    }
}

@Dao
interface MerchantSessionDao {
    @Query("SELECT * FROM merchant_sessions WHERE accountUid = :uid ORDER BY startedAtUtcMs DESC, rowid DESC LIMIT 1")
    fun observeLatest(uid: String): Flow<MerchantSessionEntity?>

    @Query("SELECT * FROM merchant_sessions WHERE accountUid = :uid AND endedAtUtcMs IS NULL ORDER BY startedAtUtcMs DESC, rowid DESC LIMIT 1")
    suspend fun openSession(uid: String): MerchantSessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(session: MerchantSessionEntity)

    @Query("UPDATE merchant_sessions SET status = :status, endedAtUtcMs = :endedAt WHERE accountUid = :uid AND sessionId = :id AND endedAtUtcMs IS NULL")
    suspend fun updateOpenSession(uid: String, id: String, status: String, endedAt: Long?)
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
    version = 2,
    exportSchema = false,
)
abstract class PaymentAlertDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun merchantSessionDao(): MerchantSessionDao
    abstract fun bankPreferenceDao(): BankPreferenceDao

    companion object {
        val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Version 1 did not record ownership. Preserve its rows without assigning them to a UID.
                db.execSQL("ALTER TABLE transactions ADD COLUMN accountUid TEXT")
                db.execSQL("ALTER TABLE merchant_sessions ADD COLUMN accountUid TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_accountUid_eventAtUtcMs ON transactions (accountUid, eventAtUtcMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_merchant_sessions_accountUid_startedAtUtcMs ON merchant_sessions (accountUid, startedAtUtcMs)")
            }
        }
    }
}
