package vn.paymentalert.engine

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
import vn.paymentalert.engine.pipeline.NotificationText
import vn.paymentalert.engine.pipeline.TransactionStore

class NotificationProcessingPipelineTest {
    private val now = 1_700_000_010_000L
    private val syntheticBank = BankDefinition(
        bankId = "synthetic_test_bank",
        displayName = "Synthetic Bank",
        shortName = "SYN",
        parserVersion = "1.0.0-test",
        status = ParserStatus.VERIFIED,
        verifiedPackageNames = setOf("com.example.synthetic.bank"),
        verifiedSigningCertSha256 = setOf("ABCDEF123456"),
        troubleshootingHintVi = "Chỉ dùng trong kiểm thử đơn vị.",
    )

    private class FakeStore : TransactionStore {
        val seenKeys = mutableSetOf<String>()
        val records = mutableListOf<RecordedTransaction>()
        override suspend fun recordIfNew(transaction: RecordedTransaction, dedupKey: String): Boolean {
            if (!seenKeys.add(dedupKey)) return false
            records.add(transaction)
            return true
        }
    }

    private fun baseContext(
        consentGranted: Boolean = true,
        entitlementState: EntitlementState = EntitlementState.TRIAL_ACTIVE,
        paused: Boolean = false,
    ) = PipelineContext(
        consentGranted = consentGranted,
        entitlement = EntitlementSnapshot(
            state = entitlementState,
            validUntilUtcMs = now + 86_400_000L,
            lastSyncedAtUtcMs = now,
        ),
        enabledBankIds = setOf(syntheticBank.bankId),
        activeSessionId = "sess-1",
        announcementsPaused = paused,
        listenerConnectedAtUtcMs = now - 5_000L,
    )

    private fun validPayload(
        postTimeMs: Long = now,
        notifKey: String = "k1",
        cert: String = "AB:CD:EF:12:34:56",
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
    fun pausedMerchantModeStillRecordsButSkipsAnnouncementText() = runTest {
        val store = FakeStore()
        val pipeline = NotificationProcessingPipeline(
            bankRegistry = BankRegistry(listOf(syntheticBank)),
            parserFactory = { ExperimentalVietnameseBankParser(syntheticBank) },
            store = store,
            nowProvider = { now },
        )

        val result = pipeline.process(validPayload(), baseContext(paused = true))
        assertTrue(result is PipelineResult.Accepted)
        assertNull((result as PipelineResult.Accepted).announcementText)
        assertEquals(1, store.records.size)
    }
}
