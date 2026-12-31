package vn.paymentalert.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import vn.paymentalert.engine.deduplication.DeduplicationKeyBuilder
import vn.paymentalert.engine.model.ParsedTransaction
import vn.paymentalert.engine.model.TransactionClassification
import vn.paymentalert.engine.model.TransactionDirection

class DeduplicationKeyBuilderTest {
    private fun sampleTx(
        amount: Long = 50_000L,
        ref: String? = null,
        eventAt: Long = 1_700_000_000_000L,
        account: String? = "****1234",
    ) = ParsedTransaction(
        bankId = "mbbank",
        amountVnd = amount,
        direction = TransactionDirection.INCOMING,
        classification = TransactionClassification.INCOMING_TRANSACTION,
        eventAtUtcMs = eventAt,
        transactionReference = ref,
        maskedAccountIdentifier = account,
        parserVersion = "0.1.0-exp",
        confidence = 0.95,
    )

    @Test
    fun sameReferenceProducesSameKeyAcrossUpdatedNotifications() {
        val k1 = DeduplicationKeyBuilder.build(sampleTx(ref = "FT123456", eventAt = 1000L), "key-a")
        val k2 = DeduplicationKeyBuilder.build(sampleTx(ref = "ft123456", eventAt = 2000L, account = null), "key-b")
        assertEquals(k1, k2)
    }

    @Test
    fun distinctTransactionsWithSameAmountProduceDifferentKeys() {
        val k1 = DeduplicationKeyBuilder.build(sampleTx(amount = 50_000L, eventAt = 1000L), "notif-1")
        val k2 = DeduplicationKeyBuilder.build(sampleTx(amount = 50_000L, eventAt = 2000L), "notif-2")
        assertNotEquals(k1, k2)
    }
}
