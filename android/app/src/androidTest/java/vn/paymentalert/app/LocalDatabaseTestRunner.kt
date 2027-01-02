package vn.paymentalert.app

import android.app.Activity
import android.app.Instrumentation
import android.database.sqlite.SQLiteDatabase
import android.os.Bundle
import android.os.SystemClock
import androidx.room.Room
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import vn.paymentalert.app.data.PaymentAlertRepository
import vn.paymentalert.app.data.local.PaymentAlertDatabase
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.model.BankDefinition
import vn.paymentalert.engine.model.EntitlementSnapshot
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.model.MerchantSessionStatus
import vn.paymentalert.engine.model.NotificationPayload
import vn.paymentalert.engine.model.ParserStatus
import vn.paymentalert.engine.model.PipelineResult
import vn.paymentalert.engine.model.RecordedTransaction
import vn.paymentalert.engine.parser.BankNotificationParser
import vn.paymentalert.engine.parser.BankRegistry
import vn.paymentalert.engine.parser.ExperimentalVietnameseBankParser
import vn.paymentalert.engine.pipeline.NotificationProcessingPipeline
import vn.paymentalert.engine.pipeline.NotificationText
import vn.paymentalert.engine.pipeline.PipelineContext
import vn.paymentalert.engine.pipeline.RecordResult
import vn.paymentalert.engine.pipeline.TransactionStore
import vn.paymentalert.engine.speech.SpeechItem
import vn.paymentalert.engine.speech.SpeechQueueCoordinator
import vn.paymentalert.engine.speech.SpeechSink
import java.util.UUID

class LocalDatabaseTestRunner : Instrumentation() {
    private var performanceEvidence = ""
    private var rebootPhase: String? = null

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        rebootPhase = arguments?.getString("rebootPhase")
        start()
    }

    override fun onStart() {
        val summary = Bundle()
        val tests = when (rebootPhase) {
            null -> listOf(::migratesExistingDatabase, ::isolatesAccountsAndSerializesWrites, ::processesSyntheticPayment)
            "seed" -> listOf(::seedBeforeReboot)
            "replay" -> listOf(::verifyAfterReboot)
            else -> {
                summary.putString("stream", "Invalid rebootPhase")
                finish(Activity.RESULT_CANCELED, summary)
                return
            }
        }
        val failures = tests.mapNotNull { test ->
            runCatching { test() }.exceptionOrNull()?.let { "${test.name}: ${it.stackTraceToString()}" }
        }
        summary.putString("stream", "\nTests: ${tests.size}; failures: ${failures.size}\n$performanceEvidence\n${failures.joinToString("\n")}")
        finish(if (failures.isEmpty()) Activity.RESULT_OK else Activity.RESULT_CANCELED, summary)
    }

    private fun migratesExistingDatabase() = runBlocking {
        val name = "p27-migration-${UUID.randomUUID()}.db"
        try {
            targetContext.openOrCreateDatabase(name, 0, null).use { db -> createLegacySchema(db) }
            fun open() = Room.databaseBuilder(targetContext, PaymentAlertDatabase::class.java, name)
                .addMigrations(PaymentAlertDatabase.migration1To2)
                .build()
            open().useRoom { db ->
                val repository = PaymentAlertRepository(db)
                check(repository.transactionsFlow("synthetic-a").first().isEmpty())
                check(repository.latestSessionFlow("synthetic-a").first() == null)
                db.openHelper.readableDatabase.query(
                    "SELECT amountVnd, accountUid FROM transactions WHERE id = 'legacy'",
                ).use { row ->
                    check(row.moveToFirst() && row.getLong(0) == 100_000L && row.isNull(1))
                }
                repository.startMerchantSession("synthetic-a")
                check(repository.recordIfNew("synthetic-a", record("new"), listOf("key")) { true } is RecordResult.Inserted)
            }
            open().useRoom { db ->
                val repository = PaymentAlertRepository(db)
                check(repository.latestSessionFlow("synthetic-a").first()?.status == MerchantSessionStatus.ACTIVE.name)
                check(repository.transactionsFlow("synthetic-a").first().single().id == "new")
                check(repository.recordIfNew("synthetic-a", record("replay"), listOf("key")) { true } == RecordResult.Duplicate)
            }
        } finally {
            targetContext.deleteDatabase(name)
        }
    }

    private fun isolatesAccountsAndSerializesWrites() = runBlocking {
        Room.inMemoryDatabaseBuilder(targetContext, PaymentAlertDatabase::class.java).build().useRoom { db ->
            val repository = PaymentAlertRepository(db)
            val first = "synthetic-a"
            val second = "synthetic-b"
            repository.startMerchantSession(first)
            val shift = checkNotNull(repository.latestSessionFlow(first).first())
            val writes = List(8) { index ->
                async(Dispatchers.IO) { repository.recordIfNew(first, record("id-$index"), listOf("event", "ref")) { true } }
            }.awaitAll()
            check(writes.count { it is RecordResult.Inserted } == 1)
            check(repository.transactionsFlow(first).first().single().sessionId == shift.sessionId)
            check(repository.recordIfNew(first, record("ref-updated"), listOf("event", "updated-ref")) { true } == RecordResult.Duplicate)
            check(repository.recordIfNew(first, record("ref-reposted"), listOf("new-event", "updated-ref")) { true } == RecordResult.Duplicate)
            check(repository.recordIfNew(first, record("repost-no-ref"), listOf("new-event")) { true } == RecordResult.Duplicate)
            check(repository.recordIfNew(second, record("other"), listOf("event", "ref")) { true } is RecordResult.Inserted)
            repository.updateMerchantSessionStatus(first, shift.sessionId, MerchantSessionStatus.PAUSED)
            var authorizations = 0
            check(repository.recordIfNew(first, record("final-check"), listOf("retry")) {
                ++authorizations == 1
            } == RecordResult.Unauthorized)
            check(repository.recordIfNew(first, record("retry"), listOf("retry")) { true } is RecordResult.Inserted)
            check(repository.transactionsFlow(first).first().single { it.id == "retry" }.sessionId == null)
            repository.updateMerchantSessionStatus(first, shift.sessionId, MerchantSessionStatus.ACTIVE)
            repository.updateMerchantSessionStatus(first, shift.sessionId, MerchantSessionStatus.ENDED)
            repository.updateMerchantSessionStatus(first, shift.sessionId, MerchantSessionStatus.ACTIVE)
            check(repository.latestSessionFlow(first).first()?.status == MerchantSessionStatus.ENDED.name)
            repository.deleteTransaction(second, "retry")
            check(repository.transactionsFlow(first).first().size == 2)
            repository.clearAllHistory(first)
            check(repository.transactionsFlow(first).first().isEmpty())
            check(repository.transactionsFlow(second).first().single().id == "other")
        }
    }

    private fun record(id: String) = RecordedTransaction(
        id = id,
        bankId = "synthetic",
        amountVnd = 100_000L,
        eventAtUtcMs = 1_700_000_000_000L,
        recordedAtUtcMs = 1_700_000_000_000L,
        parserVersion = "fixture",
        announcementStatus = AnnouncementStatus.QUEUED,
    )

    private fun seedBeforeReboot() = runBlocking {
        Room.databaseBuilder(targetContext, PaymentAlertDatabase::class.java, REBOOT_DATABASE).build().useRoom { db ->
            val repository = PaymentAlertRepository(db)
            val result = repository.recordIfNew(REBOOT_ACCOUNT, record("before-reboot"), listOf("event-one")) { true }
            check(result is RecordResult.Inserted || result == RecordResult.Duplicate)
            check(repository.transactionsFlow(REBOOT_ACCOUNT).first().single().id == "before-reboot")
        }
    }

    private fun verifyAfterReboot() = runBlocking {
        check(targetContext.getDatabasePath(REBOOT_DATABASE).isFile)
        Room.databaseBuilder(targetContext, PaymentAlertDatabase::class.java, REBOOT_DATABASE).build().useRoom { db ->
            val repository = PaymentAlertRepository(db)
            check(repository.recordIfNew(REBOOT_ACCOUNT, record("replayed"), listOf("event-one")) { true } == RecordResult.Duplicate)
            check(repository.recordIfNew(REBOOT_ACCOUNT, record("after-reboot"), listOf("event-two")) { true } is RecordResult.Inserted)
            val history = repository.transactionsFlow(REBOOT_ACCOUNT).first()
            check(history.map { it.id }.toSet() == setOf("before-reboot", "after-reboot"))
            check(history.all { it.amountVnd == 100_000L })
        }
        check(targetContext.deleteDatabase(REBOOT_DATABASE))
    }

    private fun processesSyntheticPayment() = runBlocking {
        Room.inMemoryDatabaseBuilder(targetContext, PaymentAlertDatabase::class.java).build().useRoom { db ->
            val uid = "synthetic-a"
            val source = "example.synthetic.bank"
            val cert = "AB".repeat(32)
            val bank = BankDefinition("synthetic", "Ngân hàng thử", "TH", "fixture", ParserStatus.VERIFIED,
                mapOf(source to setOf(cert)), "", notificationKeyIdentifiesTransaction = true)
            val now = 1_700_000_000_000L
            val repository = PaymentAlertRepository(db)
            repository.startMerchantSession(uid, now)
            val shift = checkNotNull(repository.latestSessionFlow(uid).first())
            val marks = LongArray(6)
            val timings = mutableListOf<List<Long>>()
            val parser = ExperimentalVietnameseBankParser(bank)
            val timedParser = object : BankNotificationParser by parser {
                override fun parse(payload: NotificationPayload) =
                    parser.parse(payload).also { marks[2] = SystemClock.elapsedRealtimeNanos() }
            }
            val timedStore = object : TransactionStore by repository {
                override suspend fun recordIfNew(
                    accountUid: String,
                    transaction: RecordedTransaction,
                    dedupKeys: List<String>,
                    stillAuthorized: () -> Boolean,
                ) = repository.recordIfNew(accountUid, transaction, dedupKeys, stillAuthorized)
                    .also { marks[3] = SystemClock.elapsedRealtimeNanos() }
            }
            val pipeline = NotificationProcessingPipeline(
                BankRegistry(listOf(bank)), { timedParser }, timedStore, { now },
            )
            val context = PipelineContext(
                consentGranted = true,
                accountUid = uid,
                entitlement = EntitlementSnapshot(
                    state = EntitlementState.TRIAL_ACTIVE,
                    validUntilUtcMs = now + 1_000L,
                    lastSyncedAtUtcMs = now,
                ),
                enabledBankIds = setOf(bank.bankId),
                announcementsPaused = false,
                listenerConnectedAtUtcMs = now - 1,
            )
            val payload = NotificationPayload(source, cert, "test-event", "", "", postTimeMs = now)
            val phrases = mutableListOf<String>()
            val sink = object : SpeechSink {
                override fun start(utteranceId: String, text: String): CompletableDeferred<Boolean> {
                    marks[5] = SystemClock.elapsedRealtimeNanos()
                    phrases.add(text)
                    return CompletableDeferred(true)
                }
                override fun stop() = Unit
            }
            val queue = SpeechQueueCoordinator()
            val signals = mutableListOf<AcceptedEventSignal>()
            suspend fun post(notification: NotificationPayload, input: PipelineContext, read: () -> NotificationText): PipelineResult {
                marks.fill(0L)
                marks[0] = SystemClock.elapsedRealtimeNanos()
                val result = pipeline.process(notification, input) {
                    marks[1] = SystemClock.elapsedRealtimeNanos()
                    read()
                }
                if (result is PipelineResult.Accepted) {
                    signals.add(checkNotNull(result.acceptedEventSignal(uid, 1)))
                    check(queue.enqueue(SpeechItem(result.transaction.id, checkNotNull(result.announcementText), false)))
                    marks[4] = SystemClock.elapsedRealtimeNanos()
                }
                queue.drain(sink)
                if (result is PipelineResult.Accepted) {
                    check(marks.all { it > 0L })
                    timings += marks.toList().zipWithNext { start, end -> (end - start).also { check(it >= 0L) } }
                }
                return result
            }
            post(payload.copy(signingCertSha256 = "11".repeat(32)), context) { error("Untrusted source read") }
            post(payload, context.copy(consentGranted = false)) { error("Consent gate read") }
            post(payload, context.copy(announcementsPaused = true)) { error("Pause gate read") }
            post(payload, context) { NotificationText("Thông báo", "Mã OTP: 000000", null) }
            val payment = { NotificationText("Thông báo", "Nhận được +100.000 VND", null) }
            val accepted = post(payload, context, payment)
            check(accepted is PipelineResult.Accepted) { accepted.toString() }
            check(post(payload, context, payment) is PipelineResult.Duplicate)
            check(post(payload.copy(postTimeMs = now + 1), context, payment) is PipelineResult.Duplicate)
            val row = repository.transactionsFlow(uid).first().single()
            check(signals.single() == AcceptedEventSignal(row.id, uid, 1))
            check(phrases.single() == "Thông báo nhận một trăm nghìn đồng.")
            repeat(31) { index ->
                check(post(payload.copy(notificationKey = "burst-$index"), context, payment) is PipelineResult.Accepted)
            }
            val rows = repository.transactionsFlow(uid).first()
            check(rows.size == 32 && rows.all { it.sessionId == shift.sessionId })
            check(rows.sumOf { it.amountVnd } == 3_200_000L)
            check(phrases.size == 32 && phrases.distinct().size == 1)
            val medianPhaseMicros = timings.first().indices.map { phase ->
                timings.map { it[phase] }.sorted()[timings.size / 2] / 1_000
            }
            performanceEvidence = "Synthetic events: ${timings.size}; phase medians (us, in order): $medianPhaseMicros; " +
                "max total (us): ${timings.maxOf { it.sum() } / 1_000}"
        }
    }

    private fun createLegacySchema(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE transactions (id TEXT NOT NULL PRIMARY KEY, bankId TEXT NOT NULL, amountVnd INTEGER NOT NULL, eventAtUtcMs INTEGER NOT NULL, recordedAtUtcMs INTEGER NOT NULL, sessionId TEXT, transactionReference TEXT, maskedAccountIdentifier TEXT, parserVersion TEXT NOT NULL, announcementStatus TEXT NOT NULL)")
        for (column in listOf("bankId", "eventAtUtcMs", "sessionId")) {
            db.execSQL("CREATE INDEX index_transactions_$column ON transactions ($column)")
        }
        db.execSQL("CREATE TABLE dedup_keys (dedupKey TEXT NOT NULL PRIMARY KEY, transactionId TEXT NOT NULL, bankId TEXT NOT NULL, createdAtUtcMs INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX index_dedup_keys_transactionId ON dedup_keys (transactionId)")
        db.execSQL("CREATE TABLE announcements (announcementId TEXT NOT NULL PRIMARY KEY, transactionId TEXT NOT NULL, status TEXT NOT NULL, attemptCount INTEGER NOT NULL, createdAtUtcMs INTEGER NOT NULL, completedAtUtcMs INTEGER)")
        db.execSQL("CREATE INDEX index_announcements_transactionId ON announcements (transactionId)")
        db.execSQL("CREATE TABLE merchant_sessions (sessionId TEXT NOT NULL PRIMARY KEY, startedAtUtcMs INTEGER NOT NULL, endedAtUtcMs INTEGER, status TEXT NOT NULL)")
        db.execSQL("CREATE TABLE bank_preferences (bankId TEXT NOT NULL PRIMARY KEY, enabled INTEGER NOT NULL, configVersion TEXT NOT NULL)")
        db.execSQL("INSERT INTO merchant_sessions VALUES ('legacy-shift', 1, NULL, 'ACTIVE')")
        db.execSQL("INSERT INTO transactions VALUES ('legacy', 'synthetic', 100000, 2, 3, 'legacy-shift', NULL, NULL, 'fixture', 'QUEUED')")
        db.version = 1
    }

    private inline fun <T> PaymentAlertDatabase.useRoom(block: (PaymentAlertDatabase) -> T): T =
        try {
            block(this)
        } finally {
            close()
        }

    companion object {
        private const val REBOOT_DATABASE = "p37-reboot-synthetic.db"
        private const val REBOOT_ACCOUNT = "synthetic-reboot"
    }
}
