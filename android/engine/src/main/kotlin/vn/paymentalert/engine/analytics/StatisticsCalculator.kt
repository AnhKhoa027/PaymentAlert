package vn.paymentalert.engine.analytics

import vn.paymentalert.engine.model.RecordedTransaction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class PeriodStats(
    val totalAmountVnd: Long,
    val transactionCount: Int,
    val averageAmountVnd: Long,
)

data class BankBreakdown(
    val bankId: String,
    val totalAmountVnd: Long,
    val transactionCount: Int,
)

data class DashboardStatistics(
    val today: PeriodStats,
    val yesterday: PeriodStats,
    val last7Days: PeriodStats,
    val last30Days: PeriodStats,
    val byBank: List<BankBreakdown>,
)

/**
 * Computes reporting statistics in Asia/Ho_Chi_Minh using integer VND arithmetic.
 */
object StatisticsCalculator {
    val VIETNAM_ZONE: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

    fun calculate(
        transactions: List<RecordedTransaction>,
        nowUtcMs: Long,
        zoneId: ZoneId = VIETNAM_ZONE,
    ): DashboardStatistics {
        val todayDate = Instant.ofEpochMilli(nowUtcMs).atZone(zoneId).toLocalDate()
        val yesterdayDate = todayDate.minusDays(1)
        val weekStart = todayDate.minusDays(6)
        val monthStart = todayDate.minusDays(29)

        val dated = transactions.map { tx ->
            Instant.ofEpochMilli(tx.eventAtUtcMs).atZone(zoneId).toLocalDate() to tx
        }

        fun summarize(items: List<RecordedTransaction>): PeriodStats {
            val count = items.size
            val total = items.fold(0L) { acc, tx -> acc + tx.amountVnd }
            val avg = if (count == 0) 0L else total / count
            return PeriodStats(totalAmountVnd = total, transactionCount = count, averageAmountVnd = avg)
        }

        val todayItems = dated.filter { it.first == todayDate }.map { it.second }
        val yesterdayItems = dated.filter { it.first == yesterdayDate }.map { it.second }
        val weekItems = dated.filter { !it.first.isBefore(weekStart) && !it.first.isAfter(todayDate) }.map { it.second }
        val monthItems = dated.filter { !it.first.isBefore(monthStart) && !it.first.isAfter(todayDate) }.map { it.second }

        val byBank = transactions
            .groupBy { it.bankId }
            .map { (bankId, items) ->
                BankBreakdown(
                    bankId = bankId,
                    totalAmountVnd = items.fold(0L) { acc, tx -> acc + tx.amountVnd },
                    transactionCount = items.size,
                )
            }
            .sortedByDescending { it.totalAmountVnd }

        return DashboardStatistics(
            today = summarize(todayItems),
            yesterday = summarize(yesterdayItems),
            last7Days = summarize(weekItems),
            last30Days = summarize(monthItems),
            byBank = byBank,
        )
    }

    fun isSameLocalDay(epochUtcMs: Long, targetDate: LocalDate, zoneId: ZoneId = VIETNAM_ZONE): Boolean {
        return Instant.ofEpochMilli(epochUtcMs).atZone(zoneId).toLocalDate() == targetDate
    }
}
