package vn.paymentalert.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.engine.analytics.StatisticsCalculator
import vn.paymentalert.engine.matching.OrderAmountMatcher
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.model.OrderMatchResult
import vn.paymentalert.engine.model.RecordedTransaction
import java.time.ZonedDateTime

class OrderAmountMatcherAndAnalyticsTest {
    private fun tx(id: String, bank: String, amount: Long, utcMs: Long) = RecordedTransaction(
        id = id,
        bankId = bank,
        amountVnd = amount,
        eventAtUtcMs = utcMs,
        recordedAtUtcMs = utcMs,
        parserVersion = "0.1.0-exp",
        announcementStatus = AnnouncementStatus.COMPLETED,
    )

    @Test
    fun detectsSingleMultipleDifferentAndNoMatch() {
        val base = 1_700_000_000_000L
        val single = listOf(tx("1", "mbbank", 50_000L, base + 1000))
        assertTrue(OrderAmountMatcher.match(50_000L, single, base) is OrderMatchResult.Matched)
        assertTrue(OrderAmountMatcher.match(60_000L, single, base) is OrderMatchResult.DifferentAmount)
        assertTrue(OrderAmountMatcher.match(50_000L, single, base + 2000) is OrderMatchResult.NoMatch)

        val multiple = listOf(tx("1", "mbbank", 50_000L, base + 1000), tx("2", "vietcombank", 50_000L, base + 2000))
        assertTrue(OrderAmountMatcher.match(50_000L, multiple, base) is OrderMatchResult.MultipleMatches)
    }

    @Test
    fun computesVietnamTimezoneDayBoundariesAccurately() {
        val vn = StatisticsCalculator.VIETNAM_ZONE
        val todayNoon = ZonedDateTime.of(2026, 12, 19, 12, 0, 0, 0, vn).toInstant().toEpochMilli()
        val todayEarly = ZonedDateTime.of(2026, 12, 19, 0, 30, 0, 0, vn).toInstant().toEpochMilli()
        val yesterdayLate = ZonedDateTime.of(2026, 12, 18, 23, 30, 0, 0, vn).toInstant().toEpochMilli()

        val stats = StatisticsCalculator.calculate(
            transactions = listOf(
                tx("1", "mbbank", 100_000L, todayEarly),
                tx("2", "mbbank", 200_000L, todayNoon),
                tx("3", "vietcombank", 50_000L, yesterdayLate),
            ),
            nowUtcMs = todayNoon,
        )

        assertEquals(300_000L, stats.today.totalAmountVnd)
        assertEquals(2, stats.today.transactionCount)
        assertEquals(150_000L, stats.today.averageAmountVnd)
        assertEquals(50_000L, stats.yesterday.totalAmountVnd)
        assertEquals(350_000L, stats.last7Days.totalAmountVnd)
        assertEquals("mbbank", stats.byBank.first().bankId)
    }

    @Test
    fun rollingPeriodsCrossVietnameseMonthAndYearBoundaries() {
        val vn = StatisticsCalculator.VIETNAM_ZONE
        val midnight = ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, vn)
        val stats = StatisticsCalculator.calculate(
            transactions = listOf(
                tx("today", "fixture", 100_000L, midnight.toInstant().toEpochMilli()),
                tx("last-year", "fixture", 200_000L, midnight.toInstant().toEpochMilli() - 1),
                tx("week-start", "fixture", 300_000L, midnight.minusDays(6).toInstant().toEpochMilli()),
                tx("month-start", "fixture", 400_000L, midnight.minusDays(29).toInstant().toEpochMilli()),
                tx("before-window", "fixture", 500_000L, midnight.minusDays(29).toInstant().toEpochMilli() - 1),
            ),
            nowUtcMs = midnight.toInstant().toEpochMilli(),
        )
        assertEquals(100_000L, stats.today.totalAmountVnd)
        assertEquals(200_000L, stats.yesterday.totalAmountVnd)
        assertEquals(600_000L, stats.last7Days.totalAmountVnd)
        assertEquals(1_000_000L, stats.last30Days.totalAmountVnd)
    }
}
