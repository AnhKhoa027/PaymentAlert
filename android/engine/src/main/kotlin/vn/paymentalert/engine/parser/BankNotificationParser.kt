package vn.paymentalert.engine.parser

import vn.paymentalert.engine.model.BankDefinition
import vn.paymentalert.engine.model.NotificationPayload
import vn.paymentalert.engine.model.ParseResult
import vn.paymentalert.engine.model.ParsedTransaction
import vn.paymentalert.engine.model.TransactionClassification
import vn.paymentalert.engine.model.TransactionDirection
import vn.paymentalert.engine.validation.TransactionClassifier

interface BankNotificationParser {
    val bankId: String
    val parserVersion: String
    /** Incoming results use a stable, bank-scoped transaction reference when the format supports one. */
    fun parse(payload: NotificationPayload): ParseResult
}

/**
 * JVM-testable experimental parser operating on synthetic Vietnamese bank notification patterns.
 * Fails closed whenever classification or monetary value is ambiguous.
 * Never retains raw notification text in the returned model.
 */
class ExperimentalVietnameseBankParser(
    private val bank: BankDefinition,
) : BankNotificationParser {
    override val bankId: String = bank.bankId
    override val parserVersion: String = bank.parserVersion

    override fun parse(payload: NotificationPayload): ParseResult {
        val text = payload.combinedText()
        if (text.isBlank()) {
            return ParseResult.Ignored(TransactionClassification.UNKNOWN, "empty_text")
        }

        val classification = TransactionClassifier.classify(text)
        if (classification != TransactionClassification.INCOMING_TRANSACTION) {
            return ParseResult.Ignored(classification, "classification_$classification")
        }

        val amountVnd = TransactionClassifier.extractIncomingAmountVnd(text)
            ?: return ParseResult.Ignored(TransactionClassification.UNKNOWN, "ambiguous_or_missing_amount")

        val ref = REF_REGEX.find(text)?.groups?.get("ref")?.value?.trim()?.take(64)
        val maskedAccount = ACCOUNT_REGEX.find(text)?.groups?.get("acct")?.value?.trim()?.let(::maskAccount)

        val confidence = if (ref != null) 0.95 else 0.90
        return ParseResult.Incoming(
            ParsedTransaction(
                bankId = bankId,
                amountVnd = amountVnd,
                direction = TransactionDirection.INCOMING,
                classification = TransactionClassification.INCOMING_TRANSACTION,
                eventAtUtcMs = payload.postTimeMs,
                transactionReference = ref,
                maskedAccountIdentifier = maskedAccount,
                parserVersion = parserVersion,
                confidence = confidence,
            ),
        )
    }

    private fun maskAccount(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 4) "****${digits.takeLast(4)}" else "****"
    }

    companion object {
        private val REF_REGEX = Regex(
            """\b(?:ma\s*gd|mã\s*gd|ref|ft|trace)\s*[:#-]?\s*(?<ref>[A-Za-z0-9_-]{4,40})""",
            RegexOption.IGNORE_CASE,
        )
        private val ACCOUNT_REGEX = Regex(
            """\b(?:tk|tài\s*khoản|tai\s*khoan|acct)\s*[:#-]?\s*(?<acct>[*Xx0-9]{4,24})""",
            RegexOption.IGNORE_CASE,
        )
    }
}
