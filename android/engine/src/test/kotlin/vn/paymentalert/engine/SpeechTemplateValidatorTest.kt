package vn.paymentalert.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import vn.paymentalert.engine.speech.AnnouncementFormatter
import vn.paymentalert.engine.speech.SpeechTemplateValidator

class SpeechTemplateValidatorTest {
    @Test fun acceptsPresetsAndNeutralReferences() {
        SpeechTemplateValidator.presets.forEach { assertNotNull(SpeechTemplateValidator.validated(it)) }
        assertNotNull(SpeechTemplateValidator.validated("Cửa hàng Việt Nam đã nhận {amount} từ {bank}."))
        assertNotNull(SpeechTemplateValidator.validated("Đã nhận đủ {amount}. Cảm ơn bạn!"))
        assertEquals("Đã nhận 150.000 đồng.", SpeechTemplateValidator.preview("Đã nhận {amount}."))
    }

    @Test fun rejectsMissingRepeatedAndExecutableTokens() {
        listOf("Xin chào.", "{amount} {amount}", "<speak>{amount}</speak>", "\${amount}", "{amount} {secret}",
            "{amount} {bank} {bank}", "{amount}\u202E", "a".repeat(140) + "{amount}").forEach {
            assertNull(SpeechTemplateValidator.validated(it))
        }
    }

    @Test fun rejectsAbuseAndMisleadingAmountsEvenWithCommonObfuscation() {
        listOf("Đồ ngu, đã nhận {amount}", "Đ.Ồ N-G-U {amount}", "Đ​ồ ngũ {amount}", "d1t m3 {amount}",
            "Giết hết người Việt {amount}", "Đã chuyển ra {amount}", "Đã nhận 200.000 đồng. {amount}",
            "Đã nhận một triệu đồng, {amount}", "Nhận gấp đôi {amount}", "Thanh toán thất bại {amount}").forEach {
            assertNull(SpeechTemplateValidator.validated(it))
        }
    }

    @Test fun unsafeLegacyTemplateFallsBackToSafeSpeech() {
        assertEquals(AnnouncementFormatter.formatIncoming(150_000L),
            AnnouncementFormatter.formatIncoming(150_000L, template = "<script>{amount}</script>"))
    }
}
