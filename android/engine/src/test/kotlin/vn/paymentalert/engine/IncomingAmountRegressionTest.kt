package vn.paymentalert.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vn.paymentalert.engine.validation.TransactionClassifier

class IncomingAmountRegressionTest {
    @Test
    fun rejectsMalformedGroupingInsteadOfReadingOnlyTheTrailingDigits() {
        val notification = "Nhan duoc +12,34,567 VND"

        val amount = TransactionClassifier.extractIncomingAmountVnd(notification)

        assertNull("Malformed grouping must not yield a shorter amount", amount)
    }

    @Test
    fun acceptsProperlyGroupedSpacesIncludingUnicodeSeparators() {
        assertEquals(1_500L, TransactionClassifier.extractIncomingAmountVnd("Nhan duoc 1 500 VND"))
        assertEquals(12_345L, TransactionClassifier.extractIncomingAmountVnd("Nhan duoc 12\u202f345 VND"))
        assertEquals(1_500L, TransactionClassifier.extractIncomingAmountVnd("Nhan duoc +1 500 VND"))
    }

    @Test
    fun rejectsMalformedOrMixedGroupsInsteadOfReadingTheLastGroup() {
        for (notification in listOf("Nhan duoc 50 00 đ", "Nhan duoc +50 000,50 đ", "Nhan duoc +1.000 000 VND")) {
            assertNull(notification, TransactionClassifier.extractIncomingAmountVnd(notification))
        }
    }

    @Test
    fun rejectsLongMalformedTokensAndIgnoresLongBalanceFields() {
        val groups = "1 ".repeat(1_950).trim()
        assertNull(TransactionClassifier.extractIncomingAmountVnd("Nhận được +$groups VND"))
        val balance = "Số dư: +$groups VND"
        assertEquals(50_000L, TransactionClassifier.extractIncomingAmountVnd("Nhận 50 000 đ. $balance"))
    }

    @Test
    fun rejectsMultipleAmountsEvenWhenTheirValuesAreEqual() {
        val notification = "Nhan duoc +150000 VND va +150000 VND"
        assertNull(TransactionClassifier.extractIncomingAmountVnd(notification))
    }

    @Test
    fun rejectsFractionalAmountEvenWhenNoCurrencyUnitIsPresent() {
        val notification = "Nhan duoc +150000.50"

        val amount = TransactionClassifier.extractIncomingAmountVnd(notification)

        assertNull("A fractional amount must not be truncated to whole VND", amount)
    }

    @Test
    fun rejectsAnExplicitForeignCurrencyInsteadOfTreatingItAsVnd() {
        val notification = "Nhan duoc +150000 USD"

        val amount = TransactionClassifier.extractIncomingAmountVnd(notification)

        assertNull("An explicitly foreign amount must not yield a VND amount", amount)
    }

    @Test
    fun rejectsMixedCurrenciesEvenWhenAValidVndAmountAppears() {
        for (notification in listOf(
            "Nhan duoc +150000 USD va 150000 VND",
            "Nhan duoc 150000 VND va 150000 EUR",
            "Nhan duoc USD 150000 va 150000 VND",
            "Nhan duoc +\$150000 va 150000 VND",
            "Nhan duoc +150000 va 250000 VND",
        )) {
            assertNull(notification, TransactionClassifier.extractIncomingAmountVnd(notification))
        }
    }

    @Test
    fun requiresACompleteVndCurrencyToken() {
        assertNull(TransactionClassifier.extractIncomingAmountVnd("Nhan duoc +150000 VNDx"))
        assertNull(TransactionClassifier.extractIncomingAmountVnd("Nhan duoc +150000 VND2"))
        assertEquals(150_000L, TransactionClassifier.extractIncomingAmountVnd("Nhận được +150.000 đồng. Số dư: 1.000.000 VND"))
    }

    @Test
    fun rejectsUnitlessAmountsByDefault() {
        assertNull(TransactionClassifier.extractIncomingAmountVnd("Nhan duoc +150,000. Ma GD: FT1234"))
    }

}
