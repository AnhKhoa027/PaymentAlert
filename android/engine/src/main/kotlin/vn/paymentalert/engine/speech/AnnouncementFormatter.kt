package vn.paymentalert.engine.speech

/**
 * Formats Vietnamese voice announcements and enforces safe test-mode labeling.
 */
object AnnouncementFormatter {
    const val DEFAULT_TEMPLATE: String = "Thông báo nhận {amount}."
    const val SAFE_TEST_PREFIX: String = "Thông báo thử nghiệm."

    fun formatIncoming(
        amountVnd: Long,
        bankDisplayName: String? = null,
        template: String = DEFAULT_TEMPLATE,
    ): String {
        val spokenAmount = VietnameseNumberConverter.amountToVietnameseWords(amountVnd)
        return render(SpeechTemplateValidator.safeStored(template), spokenAmount, bankDisplayName.orEmpty())
    }

    internal fun render(template: String, spokenAmount: String, bankName: String): String {
        val result = template
            .replace("{amount}", spokenAmount)
            .replace("{bank}", bankName)
            .replace(Regex("""\s+"""), " ")
            .trim()
        return if (result.endsWith(".")) result else "$result."
    }

    /**
     * All synthetic test announcements MUST explicitly start with [SAFE_TEST_PREFIX]
     * so they can never be mistaken for real bank transaction announcements.
     */
    fun formatSafeTest(amountVnd: Long): String {
        val body = VietnameseNumberConverter.amountToVietnameseWords(amountVnd).replaceFirstChar { it.uppercaseChar() }
        return "$SAFE_TEST_PREFIX $body."
    }
}
