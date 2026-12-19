package vn.paymentalert.engine

import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.engine.export.CsvExporter
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.model.RecordedTransaction

class CsvExporterTest {
    @Test
    fun neutralizesFormulaInjectionAndEscapesQuotes() {
        val tx = RecordedTransaction(
            id = "tx1",
            bankId = "mbbank",
            amountVnd = 100_000L,
            eventAtUtcMs = 1_700_000_000_000L,
            recordedAtUtcMs = 1_700_000_000_000L,
            transactionReference = "=CMD|' /C calc'!A0",
            maskedAccountIdentifier = "****\"1234",
            parserVersion = "0.1.0-exp",
            announcementStatus = AnnouncementStatus.COMPLETED,
        )
        val csv = CsvExporter.export(listOf(tx))
        assertTrue(csv.contains("\"'=CMD|' /C calc'!A0\""))
        assertTrue(csv.contains("\"****\"\"1234\""))
    }
}
