package vn.paymentalert.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.engine.model.NotificationPayload
import vn.paymentalert.engine.model.ParseResult
import vn.paymentalert.engine.model.ParsedTransaction
import vn.paymentalert.engine.model.ParserStatus
import vn.paymentalert.engine.model.TransactionClassification
import vn.paymentalert.engine.model.TransactionDirection
import vn.paymentalert.engine.model.TransactionValidationResult
import vn.paymentalert.engine.parser.BankRegistry
import vn.paymentalert.engine.parser.ExperimentalVietnameseBankParser
import vn.paymentalert.engine.validation.TransactionClassifier

class TransactionClassifierAndParserTest {
    private val bank = BankRegistry.defaultBanks().first()
    private val parser = ExperimentalVietnameseBankParser(bank)

    @Test
    fun defaultBanksHaveNoVerifiedSourceUntilEvidenceIsAvailable() {
        val banks = BankRegistry.defaultBanks()
        assertEquals(5, banks.count { it.status == ParserStatus.EXPERIMENTAL })
        assertEquals(7, banks.count { it.status == ParserStatus.DISABLED })
        assertEquals(12, banks.map { it.bankId }.distinct().size)
        banks.forEach { b ->
            assertTrue(b.verifiedSources.isEmpty())
        }
    }

    @Test
    fun rejectsOtpPromotionalOutgoingReversalAndBalanceOnly() {
        assertEquals(TransactionClassification.OTP, TransactionClassifier.classify("Ma OTP xac thuc giao dich cua ban la 123456"))
        assertEquals(TransactionClassification.PROMOTIONAL, TransactionClassifier.classify("Ưu đãi hoàn tiền đến 500,000 VND khi mở thẻ"))
        assertEquals(TransactionClassification.OUTGOING_TRANSACTION, TransactionClassifier.classify("TK 1234 -50,000 VND thanh toan hoa don"))
        assertEquals(TransactionClassification.REVERSAL_OR_CORRECTION, TransactionClassifier.classify("Hoàn giao dịch +50,000 VND"))
        assertEquals(TransactionClassification.BALANCE_UPDATE, TransactionClassifier.classify("So du hien tai: 1,500,000 VND"))
        assertEquals(TransactionClassification.UNKNOWN, TransactionClassifier.classify("Thong bao he thong bao tri"))
    }

    @Test
    fun transactionOutcomeAndBalanceFieldsTakePrecedenceOverPlusSign() {
        val cases = mapOf(
            "Hoàn tiền +50.000đ" to TransactionClassification.REVERSAL_OR_CORRECTION,
            "Phí dịch vụ +50.000đ" to TransactionClassification.UNSUPPORTED,
            "Ghi có +50.000đ thất bại" to TransactionClassification.UNSUPPORTED,
            "Ghi có +50.000đ đang xử lý" to TransactionClassification.UNSUPPORTED,
            "Số dư hiện tại: +50 000 đ" to TransactionClassification.BALANCE_UPDATE,
        )
        for ((text, expected) in cases) {
            assertEquals(text, expected, TransactionClassifier.classify(text))
        }
        assertEquals(TransactionClassification.INCOMING_TRANSACTION, TransactionClassifier.classify("Nhận 50 000 đ"))
        assertEquals(50_000L, TransactionClassifier.extractIncomingAmountVnd("Nhận 50 000 đ. Số dư: +1 000 000 đ"))
    }

    @Test
    fun parsesClearIncomingSyntheticNotificationAndMasksAccount() {
        val payload = NotificationPayload(
            packageName = "com.example.synthetic.bank",
            signingCertSha256 = "AABBCC",
            notificationKey = "notif-1",
            title = "Bien dong so du",
            text = "TK 0123456789 +150,000 VND. So du: 2,500,000 VND. Ma GD: FT2412345678",
            postTimeMs = 1_700_000_000_000L,
        )
        val result = parser.parse(payload)
        assertTrue(result is ParseResult.Incoming)
        val tx = (result as ParseResult.Incoming).transaction
        assertEquals(150_000L, tx.amountVnd)
        assertEquals("FT2412345678", tx.transactionReference)
        assertEquals("****6789", tx.maskedAccountIdentifier)
    }

    @Test
    fun rejectsAmbiguousMultipleAmountsAndDecimalFractions() {
        assertNull(TransactionClassifier.extractIncomingAmountVnd("Nhan +100,000 VND hoac +200,000 VND"))
        assertNull(TransactionClassifier.extractIncomingAmountVnd("Nhan +100.50 VND"))
        assertNull(TransactionClassifier.extractIncomingAmountVnd("Nhan +150000,50"))
        assertNull(TransactionClassifier.extractIncomingAmountVnd("Nhan +1,234.567 VND"))
        assertNull(TransactionClassifier.extractIncomingAmountVnd("Nhan +12,34,567 VND"))
    }

    @Test
    fun onlyAnExplicitVndTransactionFieldSuppliesTheAmount() {
        for (amount in listOf("100000 VND", "100.000 VND", "100,000 VND", "100.000 ₫")) {
            assertEquals(100_000L, TransactionClassifier.extractIncomingAmountVnd(
                "Nhận được\n\u00a0$amount. Số dư hiện tại: 2.000.000 VND",
            ))
        }
        for (other in listOf(
            "Nhận được thông báo. Số dư hiện tại: 100.000 VND",
            "Nhận được thông báo. Hạn mức 100.000 VND",
            "Nhận được −100.000 VND",
            "Nhận được +100000",
            "Nhận được +0 VND",
            "Nhận được +9223372036854775808 VND",
            "Nhận được +100000 USD",
        )) {
            assertNull(other, TransactionClassifier.extractIncomingAmountVnd(other))
        }
    }

    @Test
    fun rejectsConfidenceOutsideTheValidRange() {
        val transaction = ParsedTransaction(
            bankId = bank.bankId,
            amountVnd = 150_000L,
            direction = TransactionDirection.INCOMING,
            classification = TransactionClassification.INCOMING_TRANSACTION,
            eventAtUtcMs = 1_700_000_000_000L,
            parserVersion = bank.parserVersion,
            confidence = TransactionClassifier.MIN_CONFIDENCE,
        )
        assertTrue(TransactionClassifier.validateIncoming(transaction) is TransactionValidationResult.Valid)
        for (confidence in listOf(Double.NaN, Double.POSITIVE_INFINITY, 1.01, 0.84)) {
            val result = TransactionClassifier.validateIncoming(transaction.copy(confidence = confidence))
            assertEquals("confidence=$confidence", TransactionValidationResult.Rejected("low_confidence"), result)
        }
    }

    @Test
    fun preservesValidAmountWhenSentenceHasTrailingPeriodOrTime() {
        assertEquals(150_000L, TransactionClassifier.extractIncomingAmountVnd("Nhan duoc +150,000. Ma GD: FT1234", allowUnitlessVnd = true))
        assertEquals(150_000L, TransactionClassifier.extractIncomingAmountVnd("Nhan +150.000 VND luc 14.30"))
    }
}
