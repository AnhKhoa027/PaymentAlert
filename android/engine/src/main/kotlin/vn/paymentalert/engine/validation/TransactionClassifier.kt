package vn.paymentalert.engine.validation

import vn.paymentalert.engine.model.ParsedTransaction
import vn.paymentalert.engine.model.TransactionClassification
import vn.paymentalert.engine.model.TransactionDirection
import vn.paymentalert.engine.model.TransactionValidationResult
import java.text.Normalizer

/**
 * Classifies bank notification text conservatively (fail-closed).
 * Rejects OTP, promotional, outgoing, reversal, balance-only, and ambiguous messages.
 */
object TransactionClassifier {
    private const val NUMBER_TOKEN = """\d[\d.,]*+(?: \d[\d.,]*+)*+"""
    private val OTP_KEYWORDS = listOf(
        "otp", "ma xac thuc", "ma xac nhan", "smart otp", "soft otp", "verification code", "khong chia se ma",
    )
    private val PROMO_KEYWORDS = listOf(
        "uu dai", "khuyen mai", "hoan tien den", "giam ngay", "tang ngay", "voucher",
        "mo the", "vay nhanh", "trung thuong", "dac quyen", "quang cao", "cashback",
    )
    private val REVERSAL_KEYWORDS = listOf(
        "hoan tien", "hoan giao dich", "huy giao dich", "dieu chinh", "reversal", "chargeback", "thu hoi",
    )
    private val UNSUPPORTED_EVENT = Regex(
        """\b(?:phi dich vu|thu phi|that bai|bi tu choi|(?:khong|chua) thanh cong|(?:dang|cho) xu ly|failed|pending)\b""",
    )
    private val OUTGOING_PATTERNS = listOf(
        Regex("""-\s*(?:₫\s*)?$NUMBER_TOKEN\s*(?:(?:vnd|d|dong)\b|₫)"""),
        Regex("""\b(tru|bi tru|chuyen di|thanh toan|rut tien|ghi no|debit)\b"""),
    )
    private val INCOMING_PATTERNS = listOf(
        Regex("""\+\s*\d[\d.,]*"""),
        Regex("""\b(nhan duoc|nhan tien|chuyen den|cong tien|ghi co|credit)\b"""),
        Regex("""\bnhan\s*[:=]?\s*[+-]?\s*[₫]?\s*\d"""),
    )
    private val BALANCE_KEYWORDS = listOf("so du", "sd:", "sd ", "balance", "du:", "du ")

    private val VND_UNITS = setOf("vnd", "dong", "d")
    private val CURRENCY_CODES = java.util.Currency.getAvailableCurrencies()
        .mapTo(mutableSetOf()) { it.currencyCode.lowercase(java.util.Locale.ROOT) }
    private val BALANCE_AMOUNT = Regex(
        """\b(?:so du(?: hien tai| kha dung)?|sd|balance|du(?=\s*:))\s*[:=]?\s*[+-]?\s*(?:₫\s*)?$NUMBER_TOKEN(?:\s*(?:(?:vnd|dong|d)\b|₫))?""",
    )
    private val AMOUNT_TOKEN = Regex(
        """(?:(?<sign>[+-])\s*|(?<![\p{L}\p{N}.,]))(?:(?<symbol>\p{Sc})\s*)?(?<num>$NUMBER_TOKEN)""",
    )
    private val AMOUNT_SUFFIX = Regex("""\s*(?:[\p{L}\p{N}_]+|\p{Sc})""")
    private val CURRENCY_PREFIX = Regex("""(?<![\p{L}\p{N}_])([a-z]{3})\s*[+-]?\s*$""")
    private val INCOMING_AMOUNT_LABEL = Regex(
        """\b(?:nhan(?: duoc| tien)?|chuyen den|cong tien|ghi co|credit)\s*[:=]?\s*$""",
    )
    // A grouped amount uses the same separator between every group of three digits.
    private val STRICT_INTEGER_VND_REGEX = Regex("""\d+|\d{1,3}([., ])\d{3}(?:\1\d{3})*+""")

    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
            .replace('đ', 'd')
            .replace('−', '-')
            .replace('－', '-')
            .replace(Regex("""[\s\p{Z}]+"""), " ")
            .trim()
    }

    fun classify(rawText: String): TransactionClassification {
        if (rawText.isBlank()) return TransactionClassification.UNKNOWN
        val norm = normalize(rawText)

        if (OTP_KEYWORDS.any { norm.contains(it) }) {
            return TransactionClassification.OTP
        }
        if (PROMO_KEYWORDS.any { norm.contains(it) }) {
            return TransactionClassification.PROMOTIONAL
        }
        if (REVERSAL_KEYWORDS.any { norm.contains(it) }) {
            return TransactionClassification.REVERSAL_OR_CORRECTION
        }
        if (UNSUPPORTED_EVENT.containsMatchIn(norm)) {
            return TransactionClassification.UNSUPPORTED
        }

        val transactionText = BALANCE_AMOUNT.replace(norm, " ")
        val hasOutgoing = OUTGOING_PATTERNS.any { it.containsMatchIn(transactionText) }
        val hasIncoming = INCOMING_PATTERNS.any { it.containsMatchIn(transactionText) }

        return when {
            hasOutgoing && hasIncoming -> TransactionClassification.UNKNOWN
            hasOutgoing -> TransactionClassification.OUTGOING_TRANSACTION
            hasIncoming -> TransactionClassification.INCOMING_TRANSACTION
            BALANCE_KEYWORDS.any { norm.contains(it) } -> TransactionClassification.BALANCE_UPDATE
            else -> TransactionClassification.UNKNOWN
        }
    }

    /**
     * Extracts one unambiguous VND value. Only a verified bank format that guarantees
     * VND may opt in to accepting its signed amounts without a currency unit.
     */
    fun extractIncomingAmountVnd(rawText: String, allowUnitlessVnd: Boolean = false): Long? {
        val scrubbed = BALANCE_AMOUNT.replace(normalize(rawText), " ")
        var amount: Long? = null
        for (match in AMOUNT_TOKEN.findAll(scrubbed)) {
            val sign = match.groups["sign"]?.value
            val symbol = match.groups["symbol"]?.value
            val number = match.groups["num"]!!.value
            val numberEnd = match.range.last + 1
            val suffix = AMOUNT_SUFFIX.matchAt(scrubbed, numberEnd)?.value?.trim()
            val hasVndUnit = suffix in VND_UNITS || suffix == "₫" || symbol == "₫"
            val preceding = scrubbed.substring(0, match.range.first)
            val prefix = CURRENCY_PREFIX.find(preceding)?.groupValues?.get(1)
            val hasForeignUnit = (symbol != null && symbol != "₫") ||
                (prefix in CURRENCY_CODES && prefix !in VND_UNITS) ||
                (suffix in CURRENCY_CODES && suffix !in VND_UNITS) ||
                (suffix != null && suffix != "₫" && suffix.any { Character.getType(it) == Character.CURRENCY_SYMBOL.toInt() })

            if (hasForeignUnit) return null
            if (sign == null && !hasVndUnit) continue
            if (sign == "-") return null
            if (sign == null && !INCOMING_AMOUNT_LABEL.containsMatchIn(preceding)) return null

            val digits = if (hasVndUnit) {
                number
            } else {
                if (!allowUnitlessVnd || (suffix != null && !number.endsWith('.'))) return null
                number.removeSuffix(".").takeIf { it.count(Char::isDigit) >= 4 } ?: return null
            }
            if (amount != null) return null
            amount = parseIntegerVnd(digits) ?: return null
        }
        return amount?.takeIf { it <= MAX_SUPPORTED_AMOUNT_VND }
    }

    internal fun parseIntegerVnd(digitsWithSeparators: String): Long? {
        val cleaned = digitsWithSeparators.trim()
        if (!STRICT_INTEGER_VND_REGEX.matches(cleaned)) return null
        val digitsOnly = cleaned.filter(Char::isDigit)
        return digitsOnly.toLongOrNull()?.takeIf { it > 0L }
    }

    fun validateIncoming(tx: ParsedTransaction): TransactionValidationResult {
        if (tx.classification != TransactionClassification.INCOMING_TRANSACTION) {
            return TransactionValidationResult.Rejected("not_incoming_classification")
        }
        if (tx.direction != TransactionDirection.INCOMING) {
            return TransactionValidationResult.Rejected("not_incoming_direction")
        }
        if (tx.amountVnd <= 0L || tx.amountVnd > MAX_SUPPORTED_AMOUNT_VND) {
            return TransactionValidationResult.Rejected("invalid_amount")
        }
        if (tx.confidence !in MIN_CONFIDENCE..1.0) {
            return TransactionValidationResult.Rejected("low_confidence")
        }
        if (tx.bankId.isBlank() || tx.parserVersion.isBlank()) {
            return TransactionValidationResult.Rejected("missing_parser_metadata")
        }
        return TransactionValidationResult.Valid(tx)
    }

    const val MIN_CONFIDENCE: Double = 0.85
    const val MAX_SUPPORTED_AMOUNT_VND: Long = 100_000_000_000L // 100 tỷ VND
}
