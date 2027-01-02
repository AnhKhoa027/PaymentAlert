package vn.paymentalert.engine

import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.engine.model.BankDefinition
import vn.paymentalert.engine.model.EntitlementSnapshot
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.model.NotificationPayload
import vn.paymentalert.engine.model.ParserStatus
import vn.paymentalert.engine.model.PipelineResult
import vn.paymentalert.engine.model.RecordedTransaction
import vn.paymentalert.engine.parser.BankRegistry
import vn.paymentalert.engine.parser.ExperimentalVietnameseBankParser
import vn.paymentalert.engine.pipeline.NotificationProcessingPipeline
import vn.paymentalert.engine.pipeline.PipelineContext
import vn.paymentalert.engine.pipeline.RecordResult
import vn.paymentalert.engine.pipeline.NotificationText
import vn.paymentalert.engine.pipeline.TransactionStore

class NotificationProcessingPipelineTest {
    private val now = 1_700_000_010_000L
    private val syntheticCert = "AB".repeat(32)
    private val syntheticBank = BankDefinition(
        bankId = "synthetic_test_bank",
        displayName = "Synthetic Bank",
        shortName = "SYN",
        parserVersion = "1.0.0-test",
        status = ParserStatus.VERIFIED,
        verifiedSources = mapOf("com.example.synthetic.bank" to setOf(syntheticCert)),
        troubleshootingHintVi = "Chỉ dùng trong kiểm thử đơn vị.",
        notificationKeyIdentifiesTransaction = true,
    )

    private class FakeStore : TransactionStore {
        val seenKeys = mutableSetOf<String>()
        val records = mutableListOf<RecordedTransaction>()
        var failWrites = false

        @Synchronized
        private fun insert(accountUid: String, transaction: RecordedTransaction, dedupKeys: List<String>): RecordResult {
            if (failWrites) return RecordResult.WriteFailed
            val scopedKeys = dedupKeys.map { "$accountUid:$it" }
            if (scopedKeys.any(seenKeys::contains)) return RecordResult.Duplicate
            seenKeys.addAll(scopedKeys)
            records.add(transaction)
            return RecordResult.Inserted(transaction)
        }

        override suspend fun recordIfNew(
            accountUid: String,
            transaction: RecordedTransaction,
            dedupKeys: List<String>,
            stillAuthorized: () -> Boolean,
        ): RecordResult {
            if (!stillAuthorized()) return RecordResult.Unauthorized
            return insert(accountUid, transaction, dedupKeys)
        }
    }

    private fun baseContext(
        consentGranted: Boolean = true,
        entitlementState: EntitlementState = EntitlementState.TRIAL_ACTIVE,
        paused: Boolean = false,
    ) = PipelineContext(
        consentGranted = consentGranted,
        accountUid = "synthetic-uid",
        entitlement = EntitlementSnapshot(
            state = entitlementState,
            validUntilUtcMs = now + 86_400_000L,
            lastSyncedAtUtcMs = now,
        ),
        enabledBankIds = setOf(syntheticBank.bankId),
        announcementsPaused = paused,
        listenerConnectedAtUtcMs = now - 5_000L,
    )

    private fun validPayload(
        postTimeMs: Long = now,
        notifKey: String = "k1",
        cert: String = syntheticCert.chunked(2).joinToString(":"),
        text: String = "TK 1234567890 +250,000 VND. Ma GD: FT998877",
        summary: Boolean = false,
    ) = NotificationPayload(
        packageName = "com.example.synthetic.bank",
        signingCertSha256 = cert,
        notificationKey = notifKey,
        title = "Thông báo",
        text = text,
        postTimeMs = postTimeMs,
        isGroupSummary = summary,
    )

    @Test
    fun acceptsValidIncomingAndBlocksDuplicate() = runTest {
        val store = FakeStore()
        val pipeline = NotificationProcessingPipeline(
            bankRegistry = BankRegistry(listOf(syntheticBank)),
            parserFactory = { ExperimentalVietnameseBankParser(syntheticBank) },
            store = store,
            nowProvider = { now },
        )

        val first = pipeline.process(validPayload(notifKey = "k1"), baseContext())
        assertTrue(first is PipelineResult.Accepted)
        assertEquals(250_000L, (first as PipelineResult.Accepted).transaction.amountVnd)
        assertEquals("Thông báo nhận hai trăm năm mươi nghìn đồng.", first.announcementText)

        val dup = pipeline.process(validPayload(notifKey = "k2"), baseContext())
        assertTrue(dup is PipelineResult.Duplicate)
        assertEquals(1, store.records.size)
    }

    @Test
    fun reconnectIgnoresOlderAlertsAndRecreatedPipelineUsesTheSameDeduplicationStore() = runTest {
        val store = FakeStore()
        fun newPipeline() = NotificationProcessingPipeline(
            bankRegistry = BankRegistry(listOf(syntheticBank)),
            parserFactory = { ExperimentalVietnameseBankParser(syntheticBank) },
            store = store,
            nowProvider = { now + 2_000L },
        )

        val alert = validPayload(text = "Nhan duoc +250000 VND")
        assertTrue(newPipeline().process(alert, baseContext()) is PipelineResult.Accepted)

        val restarted = newPipeline()
        val reconnected = baseContext().copy(listenerConnectedAtUtcMs = now + 1L)
        val replay = restarted.process(alert, reconnected) { error("Stale alert content was read") }
        assertEquals(PipelineResult.Ignored("stale_notification_before_reconnect"), replay)
        assertTrue(restarted.process(alert, baseContext()) is PipelineResult.Duplicate)

        val second = alert.copy(notificationKey = "k2", postTimeMs = now + 1L)
        assertTrue(restarted.process(second, reconnected) is PipelineResult.Accepted)
        assertEquals(listOf(250_000L, 250_000L), store.records.map { it.amountVnd })
    }

    @Test
    fun stopsBeforePersistingWhenConsentMissingOrEntitlementExpiredOrUntrustedCert() = runTest {
        val store = FakeStore()
        val pipeline = NotificationProcessingPipeline(
            bankRegistry = BankRegistry(listOf(syntheticBank)),
            parserFactory = { ExperimentalVietnameseBankParser(syntheticBank) },
            store = store,
            nowProvider = { now },
        )

        var reads = 0
        val readText = {
            reads++
            NotificationText("", "Nhan duoc +150000 VND", null)
        }
        assertTrue(pipeline.process(validPayload(), baseContext(consentGranted = false), readText) is PipelineResult.Ignored)
        assertTrue(pipeline.process(validPayload(), baseContext(entitlementState = EntitlementState.TRIAL_EXPIRED), readText) is PipelineResult.Ignored)
        assertTrue(pipeline.process(validPayload(cert = "DEADBEEF"), baseContext(), readText) is PipelineResult.Ignored)
        assertTrue(pipeline.process(validPayload(summary = true), baseContext(), readText) is PipelineResult.Ignored)
        assertTrue(pipeline.process(validPayload(postTimeMs = now - 10_000L), baseContext(), readText) is PipelineResult.Ignored)
        assertEquals(0, reads)
        assertEquals(0, store.records.size)

        assertTrue(pipeline.process(validPayload(), baseContext(), readText) is PipelineResult.Accepted)
        assertEquals(1, reads)
        assertEquals(1, store.records.size)
        assertEquals(150_000L, store.records.single().amountVnd)
    }

    @Test
    fun rejectsParserFromDifferentBankOrVersionBeforeReadingContents() = runTest {
        val store = FakeStore()
        listOf(syntheticBank.copy(bankId = "another_bank"), syntheticBank.copy(parserVersion = "different")).forEach { mismatched ->
            val pipeline = NotificationProcessingPipeline(
                bankRegistry = BankRegistry(listOf(syntheticBank)),
                parserFactory = { ExperimentalVietnameseBankParser(mismatched) },
                store = store,
                nowProvider = { now },
            )
            val result = pipeline.process(validPayload(), baseContext()) { error("Notification content was read") }
            assertEquals(PipelineResult.Ignored("parser_identity_mismatch"), result)
        }
        assertTrue(store.records.isEmpty())
    }

    @Test
    fun sourceRequiresAnApprovedPackageSignerPairAndVerifiedStatus() {
        val otherCert = "CD".repeat(32)
        val bank = syntheticBank.copy(
            verifiedSources = syntheticBank.verifiedSources + ("com.example.other" to setOf(otherCert)),
        )
        assertEquals(bank, BankRegistry(listOf(bank)).findVerifiedBank("com.example.other", otherCert))
        assertEquals(null, BankRegistry(listOf(bank)).findVerifiedBank("com.example.other", syntheticCert))
        for (status in listOf(ParserStatus.EXPERIMENTAL, ParserStatus.DISABLED)) {
            val registry = BankRegistry(listOf(bank.copy(status = status)))
            assertEquals(null, registry.findVerifiedBank("com.example.other", otherCert))
        }
    }

    @Test
    fun refusesUnavailableParserAndRevokedAccessBeforeReadingText() = runTest {
        val store = FakeStore()
        val registry = BankRegistry(listOf(syntheticBank))
        val pipeline = NotificationProcessingPipeline(
            registry, { ExperimentalVietnameseBankParser(syntheticBank) }, store, { now },
        )
        val noParser = NotificationProcessingPipeline(registry, { null }, store, { now })
        val unread = { error("Notification content was read") }
        assertEquals(PipelineResult.Ignored("parser_unavailable"), noParser.process(validPayload(), baseContext(), unread))
        assertEquals(
            PipelineResult.Ignored("authorization_changed"),
            pipeline.process(validPayload(), baseContext().copy(stillAuthorized = { false }), unread),
        )
        assertEquals(
            PipelineResult.Ignored("untrusted_or_unverified_source"),
            pipeline.process(validPayload().copy(packageName = "example.synthetic.unknown"), baseContext(), unread),
        )
        assertTrue(store.records.isEmpty())
    }

    @Test
    fun pausedMerchantModeRejectsBeforeReadingAndRecording() = runTest {
        val store = FakeStore()
        val pipeline = NotificationProcessingPipeline(
            bankRegistry = BankRegistry(listOf(syntheticBank)),
            parserFactory = { ExperimentalVietnameseBankParser(syntheticBank) },
            store = store,
            nowProvider = { now },
        )

        var reads = 0
        val result = pipeline.process(validPayload(), baseContext(paused = true)) {
            reads++
            NotificationText("", "Nhận được +250000 VND", null)
        }
        assertEquals(PipelineResult.Ignored("announcements_paused"), result)
        assertEquals(0, reads)
        assertTrue(store.records.isEmpty())
    }

    @Test
    fun authorizationLostAfterReadingPreventsPersistence() = runTest {
        val store = FakeStore()
        val pipeline = NotificationProcessingPipeline(
            bankRegistry = BankRegistry(listOf(syntheticBank)),
            parserFactory = { ExperimentalVietnameseBankParser(syntheticBank) },
            store = store,
            nowProvider = { now },
        )
        var authorized = true
        val result = pipeline.process(validPayload(), baseContext().copy(stillAuthorized = { authorized })) {
            authorized = false
            NotificationText("", "Nhận được +250000 VND", null)
        }
        assertEquals(PipelineResult.Ignored("authorization_changed"), result)
        assertTrue(store.records.isEmpty())
    }

    @Test
    fun changedAmountInSameNotificationDoesNotCreateAnotherTransaction() = runTest {
        val store = FakeStore()
        val pipeline = NotificationProcessingPipeline(
            bankRegistry = BankRegistry(listOf(syntheticBank)),
            parserFactory = { ExperimentalVietnameseBankParser(syntheticBank) },
            store = store,
            nowProvider = { now },
        )
        val alert = validPayload(text = "Nhận được +250000 VND")
        assertTrue(pipeline.process(alert, baseContext()) is PipelineResult.Accepted)
        val edit = alert.copy(text = "Nhận được +260000 VND", postTimeMs = now + 1)
        assertTrue(pipeline.process(edit, baseContext()) is PipelineResult.Duplicate)
        assertEquals(listOf(250_000L), store.records.map { it.amountVnd })
    }

    @Test
    fun requiresReferenceWhenTheBankDoesNotGuaranteeStableNotificationKeys() = runTest {
        val bank = syntheticBank.copy(notificationKeyIdentifiesTransaction = false)
        val store = FakeStore()
        val pipeline = NotificationProcessingPipeline(
            bankRegistry = BankRegistry(listOf(bank)),
            parserFactory = { ExperimentalVietnameseBankParser(bank) },
            store = store,
            nowProvider = { now },
        )
        val alert = validPayload(text = "Nhận được +250000 VND")
        assertEquals(PipelineResult.Ignored("ambiguous_transaction_identity"), pipeline.process(alert, baseContext()))
        assertTrue(store.records.isEmpty())
        assertTrue(pipeline.process(validPayload(), baseContext()) is PipelineResult.Accepted)
    }

    @Test
    fun concurrentCopiesWriteOnceAndFailedWriteCanBeRetried() = runTest {
        val store = FakeStore()
        val pipeline = NotificationProcessingPipeline(
            bankRegistry = BankRegistry(listOf(syntheticBank)),
            parserFactory = { ExperimentalVietnameseBankParser(syntheticBank) },
            store = store,
            nowProvider = { now },
        )
        val alert = validPayload()
        store.failWrites = true
        assertEquals(PipelineResult.Ignored("transaction_write_failed"), pipeline.process(alert, baseContext()))
        assertTrue(store.records.isEmpty())
        store.failWrites = false

        val results = List(8) {
            async(Dispatchers.Default) { pipeline.process(alert, baseContext()) }
        }.awaitAll()
        assertEquals(1, results.count { it is PipelineResult.Accepted })
        assertEquals(7, results.count { it is PipelineResult.Duplicate })
        assertTrue(pipeline.process(alert, baseContext().copy(accountUid = "another-uid")) is PipelineResult.Accepted)
        assertEquals(2, store.records.size)
    }

    @Test
    fun expandedAndCompactCopiesCountOnceAndOversizedTextIsRejected() = runTest {
        val store = FakeStore()
        val pipeline = NotificationProcessingPipeline(
            bankRegistry = BankRegistry(listOf(syntheticBank)),
            parserFactory = { ExperimentalVietnameseBankParser(syntheticBank) },
            store = store,
            nowProvider = { now },
        )
        val alert = validPayload()
        assertEquals(
            PipelineResult.Ignored("notification_text_too_long"),
            pipeline.process(alert.copy(text = alert.text + "X".repeat(4096)), baseContext()),
        )
        assertTrue(pipeline.process(alert.copy(bigText = alert.text), baseContext()) is PipelineResult.Accepted)
    }
}
