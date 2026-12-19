package vn.paymentalert.engine.matching

import vn.paymentalert.engine.model.OrderMatchResult
import vn.paymentalert.engine.model.RecordedTransaction
import kotlin.math.abs

/**
 * Compares an expected order amount against recent recognized incoming notifications.
 * Never claims final bank settlement, and refuses automatic match when multiple
 * transactions share the same expected amount.
 */
object OrderAmountMatcher {
    fun match(
        expectedAmountVnd: Long,
        recentIncoming: List<RecordedTransaction>,
        sinceUtcMs: Long,
    ): OrderMatchResult {
        if (expectedAmountVnd <= 0L) return OrderMatchResult.NoMatch
        val window = recentIncoming
            .filter { it.eventAtUtcMs >= sinceUtcMs }
            .sortedByDescending { it.eventAtUtcMs }

        if (window.isEmpty()) return OrderMatchResult.NoMatch

        val exactMatches = window.filter { it.amountVnd == expectedAmountVnd }
        return when {
            exactMatches.size == 1 -> OrderMatchResult.Matched(exactMatches.first())
            exactMatches.size > 1 -> OrderMatchResult.MultipleMatches(exactMatches)
            else -> {
                val closest = window.minBy { abs(it.amountVnd - expectedAmountVnd) }
                OrderMatchResult.DifferentAmount(
                    closest = closest,
                    differenceVnd = closest.amountVnd - expectedAmountVnd,
                )
            }
        }
    }
}
