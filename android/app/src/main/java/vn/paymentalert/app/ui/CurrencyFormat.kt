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
