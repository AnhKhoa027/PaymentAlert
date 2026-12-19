package vn.paymentalert.engine.export

import vn.paymentalert.engine.analytics.StatisticsCalculator
import vn.paymentalert.engine.model.RecordedTransaction
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Exports local transaction history to RFC-4180 CSV with spreadsheet formula-injection protection.
 */
object CsvExporter {
    private val FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun export(
        transactions: List<RecordedTransaction>,
        zoneId: ZoneId = StatisticsCalculator.VIETNAM_ZONE,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("id,event_time_vn,bank_id,amount_vnd,reference,masked_account,session_id,parser_version,announcement_status")
        for (tx in transactions) {
            val formattedTime = Instant.ofEpochMilli(tx.eventAtUtcMs).atZone(zoneId).format(FORMATTER)
            val cols = listOf(
                tx.id,
                formattedTime,
                tx.bankId,
                tx.amountVnd.toString(),
                tx.transactionReference.orEmpty(),
                tx.maskedAccountIdentifier.orEmpty(),
                tx.sessionId.orEmpty(),
                tx.parserVersion,
                tx.announcementStatus.name,
            )
            sb.appendLine(cols.joinToString(",") { escapeCsvCell(it) })
        }
        return sb.toString()
    }

    internal fun escapeCsvCell(raw: String): String {
        val neutralized = if (raw.isNotEmpty() && raw[0] in listOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else {
            raw
        }
        val escaped = neutralized.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
