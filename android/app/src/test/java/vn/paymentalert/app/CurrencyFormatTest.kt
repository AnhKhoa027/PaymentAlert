package vn.paymentalert.app

import org.junit.Assert.assertEquals
import org.junit.Test
import vn.paymentalert.app.ui.CurrencyFormat

class CurrencyFormatTest {
    @Test
    fun formatsAndMasksVndAmounts() {
        assertEquals("150.000 đ", CurrencyFormat.formatVnd(150_000L, masked = false))
        assertEquals("•••.••• đ", CurrencyFormat.formatVnd(150_000L, masked = true))
    }
}
