package vn.paymentalert.engine.speech

import java.text.Normalizer
import java.util.Locale

object SpeechTemplateValidator {
    const val MAX_LENGTH = 140
    const val AMOUNT = "{amount}"
    const val LEGACY_BANK = "{bank}"
    const val INVALID_MESSAGE = "Mẫu câu chứa nội dung không phù hợp. Vui lòng sử dụng ngôn từ lịch sự."

    val presets = listOf(
        "Đã nhận {amount}.",
        "Bạn vừa nhận được {amount}.",
        "Thanh toán thành công {amount}.",
        "Có giao dịch mới, số tiền {amount}.",
        "Cảm ơn quý khách, đã nhận {amount}.",
    )

    private val allowed = Regex("""[\p{IsLatin}\p{M} .,!?;:’'()–-]*""")
    private val explicitVietnamese = Regex("""(?:^|[^\p{L}])(?:địt|đụ|lồn|cặc|buồi|đéo)(?:$|[^\p{L}])""")
    private val separators = Regex("""[^a-z]+""")
    private val marks = Regex("""\p{M}+""")
    private val prohibited = listOf(
        "do ngu", "oc cho", "con cho", "mat day", "dit me", "du ma", "dm may",
        "lon me", "cut me", "bat nat", "giet het", "giet may", "danh chet",
        "dam chet", "tao se giet", "dan moi", "lu moi", "lu rac ruoi",
        "giao cau", "hiep dam", "khieu dam", "so tien gia", "khong nhan",
        "chua nhan", "da gui di", "chuyen ra", "hoan tien", "bi tru", "da tru",
        "da chi", "tien ra", "giao dich that bai", "thanh toan that bai",
        "gap doi", "gap ba", "gap muoi", "chia doi", "mot nua", "loai ha dang",
        "dan ha dang", "lu ban thiu", "bon cuop nuoc", "toan la lu ngu",
    ).map { phrase -> phrase.split(" ").joinToString("[- ]*") }
    private val abuse = Regex("""(?:^| )(?:${prohibited.joinToString("|")})(?: |$)""")
    private val quotedMoney = Regex(
        """\b(?:mot|hai|ba|bon|tu|nam|sau|bay|tam|chin|muoi|lam|tram|nghin|ngan|trieu|ty|ti|khong) +(dong|nghin|ngan|trieu|ty|ti|vnd)\b""",
    )

    fun validated(raw: String): String? {
        if (raw.length > MAX_LENGTH || raw.any { Character.getType(it) == Character.FORMAT.toInt() }) return null
        val template = Normalizer.normalize(raw, Normalizer.Form.NFKC).trim()
        if (template.length > MAX_LENGTH || template.split(AMOUNT).size != 2 ||
            template.split(LEGACY_BANK).size > 2) return null
        val words = template.replace(AMOUNT, " ").replace(LEGACY_BANK, " ")
        if (!allowed.matches(words) || explicitVietnamese.containsMatchIn(words.lowercase(Locale.ROOT))) return null
        val normalized = Normalizer.normalize(words.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(marks, "").replace('đ', 'd')
        val separated = normalized.replace(separators, " ").trim()
        val joinedSpelling = separated.replace(Regex("""(?<=\b[a-z]) (?=[a-z]\b)"""), "")
        if (abuse.containsMatchIn(separated) || abuse.containsMatchIn(joinedSpelling) ||
            quotedMoney.containsMatchIn(separated)) return null
        return template
    }

    fun safeStored(raw: String): String = validated(raw) ?: AnnouncementFormatter.DEFAULT_TEMPLATE

    fun preview(raw: String): String? = validated(raw)?.let {
        AnnouncementFormatter.render(it, "150.000 đồng", "ngân hàng")
    }
}
