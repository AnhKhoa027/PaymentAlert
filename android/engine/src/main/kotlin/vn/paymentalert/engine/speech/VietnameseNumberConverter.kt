package vn.paymentalert.engine.speech

/**
 * Converts non-negative integer VND amounts into natural Vietnamese words.
 * Example: 150_000L -> "một trăm năm mươi nghìn đồng"
 */
object VietnameseNumberConverter {
    private val DIGITS = arrayOf(
        "không", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín",
    )
    private val GROUP_UNITS = arrayOf("", "nghìn", "triệu", "tỷ")

    fun amountToVietnameseWords(amountVnd: Long): String {
        require(amountVnd >= 0L) { "Amount must be non-negative: $amountVnd" }
        return "${numberToWords(amountVnd)} đồng"
    }

    fun numberToWords(number: Long): String {
        require(number >= 0L) { "Number must be non-negative: $number" }
        if (number == 0L) return "không"

        val groups = mutableListOf<Int>()
        var remaining = number
        while (remaining > 0L) {
            groups.add((remaining % 1000L).toInt())
            remaining /= 1000L
        }

        val parts = mutableListOf<String>()
        for (i in groups.lastIndex downTo 0) {
            val groupValue = groups[i]
            if (groupValue == 0) continue

            val showLeadingZeroHundreds = i < groups.lastIndex && groupValue < 100
            val groupText = readThreeDigits(groupValue, showLeadingZeroHundreds)
            val unitIndex = i % 3
            val unit = when {
                i == 0 -> ""
                unitIndex == 0 -> "tỷ"
                else -> GROUP_UNITS[unitIndex]
            }

            if (unit.isNotEmpty()) {
                parts.add("$groupText $unit")
            } else {
                parts.add(groupText)
            }
        }

        // Preserve "tỷ" marker even when a group directly above "tỷ" is followed by zero lower groups.
        return parts.joinToString(" ").replace(Regex("""\s+"""), " ").trim()
    }

    private fun readThreeDigits(value: Int, showZeroHundreds: Boolean): String {
        val hundreds = value / 100
        val tens = (value % 100) / 10
        val ones = value % 10
        val parts = mutableListOf<String>()

        if (hundreds > 0 || showZeroHundreds) {
            parts.add("${DIGITS[hundreds]} trăm")
        }

        when {
            tens > 1 -> {
                parts.add("${DIGITS[tens]} mươi")
                when (ones) {
                    1 -> parts.add("mốt")
                    4 -> parts.add("tư")
                    5 -> parts.add("lăm")
                    0 -> Unit
                    else -> parts.add(DIGITS[ones])
                }
            }
            tens == 1 -> {
                parts.add("mười")
                when (ones) {
                    5 -> parts.add("lăm")
                    0 -> Unit
                    else -> parts.add(DIGITS[ones])
                }
            }
            tens == 0 && ones > 0 -> {
                if (hundreds > 0 || showZeroHundreds) {
                    parts.add("lẻ")
                }
                parts.add(DIGITS[ones])
            }
        }

        return parts.joinToString(" ")
    }
}
