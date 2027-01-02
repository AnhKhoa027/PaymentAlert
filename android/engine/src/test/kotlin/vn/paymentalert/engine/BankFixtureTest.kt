package vn.paymentalert.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import vn.paymentalert.engine.deduplication.DeduplicationKeyBuilder
import vn.paymentalert.engine.model.NotificationPayload
import vn.paymentalert.engine.model.ParseResult
import vn.paymentalert.engine.model.ParserStatus
import vn.paymentalert.engine.model.TransactionClassification
import vn.paymentalert.engine.parser.BankRegistry
import vn.paymentalert.engine.parser.ExperimentalVietnameseBankParser
import vn.paymentalert.engine.validation.TransactionClassifier

@RunWith(Parameterized::class)
class BankFixtureTest(private val number: Int, private val row: String) {
    @Test
    fun matchesSyntheticFixture() {
        val fields = row.split('|')
        assertEquals(9, fields.size)
        val (bankId, version, designation, title, text) = fields
        val bank = checkNotNull(BankRegistry().findById(bankId))
        assertEquals("SYNTHETIC", designation)
        assertEquals(ParserStatus.EXPERIMENTAL, bank.status)
        assertEquals(version, bank.parserVersion)

        val payload = NotificationPayload(
            packageName = "example.synthetic.fixture",
            signingCertSha256 = null,
            notificationKey = "fixture-$number",
            title = title,
            text = text,
            postTimeMs = 1_700_000_000_000L,
        )
        val classification = TransactionClassification.valueOf(fields[5])
        assertEquals(classification, TransactionClassifier.classify(payload.combinedText()))
        val expectedAmount = fields[6].takeIf(String::isNotEmpty)?.toLong()
        val parser = ExperimentalVietnameseBankParser(bank)
        when (val result = parser.parse(payload)) {
            is ParseResult.Incoming -> {
                assertEquals("ACCEPT", fields[7])
                assertEquals("SAME_CALLBACK", fields[8])
                assertEquals(expectedAmount, result.transaction.amountVnd)
                val repeated = parser.parse(payload) as ParseResult.Incoming
                val key = DeduplicationKeyBuilder.build(result.transaction, payload.notificationKey)
                assertEquals(key, DeduplicationKeyBuilder.build(repeated.transaction, payload.notificationKey))
                assertNotEquals(key, DeduplicationKeyBuilder.build(repeated.transaction, "another-callback"))
            }
            is ParseResult.Ignored -> {
                assertEquals(null, expectedAmount)
                assertEquals(result.reason, fields[7])
                assertEquals("NONE", fields[8])
            }
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "fixture {0}")
        fun fixtures(): List<Array<Any>> =
            checkNotNull(BankFixtureTest::class.java.getResourceAsStream("/bank-fixtures/pipeline37.txt"))
                .bufferedReader(Charsets.UTF_8).useLines { lines ->
                    lines.filter { it.isNotBlank() && !it.startsWith('#') }
                        .mapIndexed { index, line -> arrayOf<Any>(index + 1, line) }
                        .toList().also { check(it.isNotEmpty()) }
                }
    }
}
