package vn.paymentalert.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import vn.paymentalert.engine.speech.AnnouncementFormatter
import vn.paymentalert.engine.speech.VietnameseNumberConverter

class VietnameseNumberConverterTest {
    @Test
    fun convertsCommonVndAmounts() {
        assertEquals("không đồng", VietnameseNumberConverter.amountToVietnameseWords(0))
        assertEquals("một nghìn đồng", VietnameseNumberConverter.amountToVietnameseWords(1_000))
        assertEquals("mười lăm nghìn đồng", VietnameseNumberConverter.amountToVietnameseWords(15_000))
        assertEquals("một trăm nghìn đồng", VietnameseNumberConverter.amountToVietnameseWords(100_000))
        assertEquals("một triệu hai trăm năm mươi nghìn đồng", VietnameseNumberConverter.amountToVietnameseWords(1_250_000))
        assertEquals("mười triệu đồng", VietnameseNumberConverter.amountToVietnameseWords(10_000_000))
        assertEquals("hai mươi mốt nghìn đồng", VietnameseNumberConverter.amountToVietnameseWords(21_000))
        assertEquals("hai mươi tư nghìn đồng", VietnameseNumberConverter.amountToVietnameseWords(24_000))
        assertEquals("một trăm năm mươi nghìn đồng", VietnameseNumberConverter.amountToVietnameseWords(150_000))
        assertEquals("một triệu không trăm lẻ năm nghìn đồng", VietnameseNumberConverter.amountToVietnameseWords(1_005_000))
        assertEquals("một tỷ hai trăm ba mươi triệu đồng", VietnameseNumberConverter.amountToVietnameseWords(1_230_000_000))
    }

    @Test
    fun safeTestAnnouncementAlwaysUsesPrefix() {
        val text = AnnouncementFormatter.formatSafeTest(150_000)
        assertEquals("Thông báo thử nghiệm. Một trăm năm mươi nghìn đồng.", text)
    }

    @Test
    fun incomingTemplateProducesExpectedSentence() {
        assertEquals(
            "Thông báo nhận một trăm năm mươi nghìn đồng.",
            AnnouncementFormatter.formatIncoming(150_000),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeAmounts() {
        VietnameseNumberConverter.amountToVietnameseWords(-1)
    }
}
