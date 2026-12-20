package vn.paymentalert.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vn.paymentalert.app.ui.CurrencyFormat

class CurrencyFormatTest {
    @Test
    fun formatsAndMasksVndAmounts() {
        assertEquals("150.000 đ", CurrencyFormat.formatVnd(150_000L, masked = false))
        assertEquals("•••.••• đ", CurrencyFormat.formatVnd(150_000L, masked = true))
    }

    @Test
    fun parsesOnlyPositiveWholeVndForOrderMatching() {
        assertEquals(150_000L, CurrencyFormat.parseOrderAmount("150000"))
        assertEquals(1L, CurrencyFormat.parseOrderAmount(" 1 "))
        for (invalid in listOf("", "0", "-100", "+100", "1.50", "1,50", "1 500", "100 USD", "9223372036854775808")) {
            assertNull(invalid, CurrencyFormat.parseOrderAmount(invalid))
        }
    }
}
