package vn.paymentalert.engine.parser

import vn.paymentalert.engine.model.BankDefinition
import vn.paymentalert.engine.model.ParserStatus

/**
 * Registry of target Vietnamese banks.
 *
 * All default entries are intentionally marked [ParserStatus.EXPERIMENTAL] with NO
 * fabricated package names or signing certificates. A bank may only be marked
 * [ParserStatus.VERIFIED] after authorized, sanitized real notification samples and
 * verified app signing certificates are validated.
 */
class BankRegistry(
    private val banks: List<BankDefinition> = defaultBanks(),
) {
    private val byId: Map<String, BankDefinition> = banks.associateBy { it.bankId }

    fun allBanks(): List<BankDefinition> = banks

    fun findById(bankId: String): BankDefinition? = byId[bankId]

    /**
     * Strict fail-closed identity check.
     * In production mode ([allowExperimentalPackageOverride] = false), a notification
     * is accepted ONLY when the bank is [ParserStatus.VERIFIED] AND both packageName and
     * SHA-256 signing certificate match the verified bank entry.
     */
    fun findVerifiedBank(
        packageName: String,
        signingCertSha256: String?,
        allowExperimentalPackageOverride: Boolean = false,
    ): BankDefinition? {
        if (packageName.isBlank() || signingCertSha256.isNullOrBlank()) return null
        val normalizedCert = signingCertSha256.replace(":", "").uppercase()
        return banks.firstOrNull { bank ->
            val allowedStatus = bank.status == ParserStatus.VERIFIED ||
                (allowExperimentalPackageOverride && bank.status == ParserStatus.EXPERIMENTAL)
            val packageMatches = bank.verifiedPackageNames.contains(packageName)
            val certMatches = bank.verifiedSigningCertSha256
                .map { it.replace(":", "").uppercase() }
                .contains(normalizedCert)
            allowedStatus && packageMatches && certMatches
        }
    }

    companion object {
        fun defaultBanks(): List<BankDefinition> = listOf(
            BankDefinition(
                bankId = "mbbank",
                displayName = "MB Bank",
                shortName = "MB",
                parserVersion = "0.1.0-exp",
                status = ParserStatus.EXPERIMENTAL,
                troubleshootingHintVi = "Chờ xác minh mẫu thông báo ẩn danh và chữ ký ứng dụng MB Bank chính thức.",
            ),
            BankDefinition(
                bankId = "vietcombank",
                displayName = "Vietcombank",
                shortName = "VCB",
                parserVersion = "0.1.0-exp",
                status = ParserStatus.EXPERIMENTAL,
                troubleshootingHintVi = "Chờ xác minh mẫu thông báo ẩn danh và chữ ký ứng dụng Vietcombank chính thức.",
            ),
            BankDefinition(
                bankId = "techcombank",
                displayName = "Techcombank",
                shortName = "TCB",
                parserVersion = "0.1.0-exp",
                status = ParserStatus.EXPERIMENTAL,
                troubleshootingHintVi = "Chờ xác minh mẫu thông báo ẩn danh và chữ ký ứng dụng Techcombank chính thức.",
            ),
            BankDefinition(
                bankId = "bidv",
                displayName = "BIDV",
                shortName = "BIDV",
                parserVersion = "0.1.0-exp",
                status = ParserStatus.EXPERIMENTAL,
                troubleshootingHintVi = "Chờ xác minh mẫu thông báo ẩn danh và chữ ký ứng dụng BIDV chính thức.",
            ),
            BankDefinition(
                bankId = "vietinbank",
                displayName = "VietinBank",
                shortName = "CTG",
                parserVersion = "0.1.0-exp",
                status = ParserStatus.EXPERIMENTAL,
                troubleshootingHintVi = "Chờ xác minh mẫu thông báo ẩn danh và chữ ký ứng dụng VietinBank chính thức.",
            ),
            plannedBank("agribank", "Agribank", "Agribank"),
            plannedBank("acb", "ACB", "ACB"),
            plannedBank("tpbank", "TPBank", "TPB"),
            plannedBank("vpbank", "VPBank", "VPB"),
            plannedBank("sacombank", "Sacombank", "STB"),
            plannedBank("vib", "VIB", "VIB"),
            plannedBank("hdbank", "HDBank", "HDB"),
        )

        private fun plannedBank(id: String, name: String, shortName: String) = BankDefinition(
            bankId = id,
            displayName = name,
            shortName = shortName,
            parserVersion = "",
            status = ParserStatus.DISABLED,
            troubleshootingHintVi = "Chưa triển khai nhận diện thông báo.",
        )
    }
}
