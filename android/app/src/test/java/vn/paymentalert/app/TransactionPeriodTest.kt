package vn.paymentalert.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.ui.screens.TransactionPeriod
import java.time.LocalDate

class TransactionPeriodTest {
    private val today = LocalDate.of(2026, 12, 21)

    @Test fun weekDaysMatchInclusiveRangeWithoutFutureDates() {
        val week = TransactionPeriod.WEEK
        assertEquals((6L downTo 0).map(today::minusDays), week.days(today))
        assertTrue(week.includes(today.minusDays(6), today))
        assertFalse(week.includes(today.minusDays(7), today))
        assertFalse(week.includes(today.plusDays(1), today))
    }

    @Test fun yesterdayHasOneDay() {
        val yesterday = TransactionPeriod.YESTERDAY
        assertEquals(listOf(today.minusDays(1)), yesterday.days(today))
        assertTrue(yesterday.includes(today.minusDays(1), today))
        assertFalse(yesterday.includes(today, today))
    }
}
