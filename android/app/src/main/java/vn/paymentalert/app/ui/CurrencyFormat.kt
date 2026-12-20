package vn.paymentalert.app.ui

import vn.paymentalert.engine.analytics.StatisticsCalculator
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

object CurrencyFormat {
    private val symbols = DecimalFormatSymbols(Locale.forLanguageTag("vi-VN")).apply {
        groupingSeparator = '.'
    }
    private val vndFormatter = DecimalFormat("#,###", symbols)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    private val orderAmountDigits = Regex("[0-9]+")

    internal fun parseOrderAmount(input: String): Long? {
        val digits = input.trim()
        if (!orderAmountDigits.matches(digits)) return null
        return digits.toLongOrNull()?.takeIf { it > 0 }
    }

    fun formatVnd(amountVnd: Long, masked: Boolean = false): String {
        if (masked) return "•••.••• đ"
        return "${vndFormatter.format(amountVnd)} đ"
    }

    fun formatTimeVn(epochUtcMs: Long): String {
        return Instant.ofEpochMilli(epochUtcMs)
            .atZone(StatisticsCalculator.VIETNAM_ZONE)
            .format(dateTimeFormatter)
    }
}
