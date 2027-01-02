package vn.paymentalert.app.ui

import vn.paymentalert.app.data.remote.ApiResult

enum class DiagnosticStatus(val label: String) {
    READY("Sẵn sàng"),
    WARNING("Cần chú ý"),
    BLOCKED("Đang bị chặn"),
    ERROR("Lỗi"),
    CHECKING("Đang kiểm tra"),
    NOT_CONFIGURED("Chưa thiết lập"),
    NOT_VERIFIED("Chưa xác minh"),
    NOT_APPLICABLE("Không áp dụng"),
    UNKNOWN("Chưa xác định");

    val needsAttention: Boolean get() = this == WARNING || this == ERROR || this == BLOCKED || this == NOT_VERIFIED
}

internal fun listenerStatus(accessGranted: Boolean, connected: Boolean): DiagnosticStatus = when {
    !accessGranted -> DiagnosticStatus.BLOCKED
    connected -> DiagnosticStatus.READY
    else -> DiagnosticStatus.WARNING
}

data class DeviceDiagnosticFacts(
    val online: Boolean? = null,
    val bluetoothAudioAvailable: Boolean? = null,
    val backgroundRestricted: Boolean? = null,
    val installedVerifiedBankIds: Set<String>? = null,
    val checkedAtMs: Long? = null,
)

data class DiagnosticReading(val status: DiagnosticStatus, val reason: String)

internal fun bankSupportReading(hasVerifiedSource: Boolean, hasEnabledVerifiedSource: Boolean): DiagnosticReading = when {
    !hasVerifiedSource -> DiagnosticReading(DiagnosticStatus.NOT_VERIFIED, "Chưa có nguồn ngân hàng được xác minh.")
    !hasEnabledVerifiedSource -> DiagnosticReading(DiagnosticStatus.NOT_CONFIGURED, "Bật một nguồn đã xác minh trong Cài đặt.")
    else -> DiagnosticReading(DiagnosticStatus.READY, "Đã bật nguồn ngân hàng được xác minh.")
}

internal fun bankAppInstalled(enabledVerifiedBankIds: Set<String>, installedVerifiedBankIds: Set<String>?): Boolean? =
    installedVerifiedBankIds?.takeIf { enabledVerifiedBankIds.isNotEmpty() }
        ?.any { it in enabledVerifiedBankIds }

internal fun backendReading(result: ApiResult<*>): DiagnosticReading = when (result) {
    is ApiResult.Success -> DiagnosticReading(DiagnosticStatus.READY, "Máy chủ đã trả về trạng thái quyền sử dụng.")
    is ApiResult.Error -> when {
        result.httpStatus == 401 -> DiagnosticReading(DiagnosticStatus.WARNING, "Phiên đăng nhập đã hết hạn.")
        result.code == "OFFLINE" -> DiagnosticReading(DiagnosticStatus.WARNING, "Không có kết nối Internet.")
        result.code == "BACKEND_UNCONFIGURED" -> DiagnosticReading(DiagnosticStatus.NOT_CONFIGURED, "Chưa thể kết nối máy chủ. Vui lòng thử lại.")
        result.httpStatus == 403 ->
            DiagnosticReading(DiagnosticStatus.WARNING, "Không thể đồng bộ tài khoản. Vui lòng kiểm tra tài khoản.")
        result.code == "CAPABILITY_UNAVAILABLE" ->
            DiagnosticReading(DiagnosticStatus.WARNING, "Chưa thể đồng bộ tài khoản. Vui lòng thử lại.")
        result.code == "RATE_LIMITED" || result.httpStatus == 429 ->
            DiagnosticReading(DiagnosticStatus.WARNING, "Vui lòng thử lại sau ít phút.")
        result.code == "NETWORK_TIMEOUT" ->
            DiagnosticReading(DiagnosticStatus.WARNING, "Chưa thể kết nối máy chủ. Vui lòng thử lại.")
        result.code == "BACKEND_UNAVAILABLE" || result.httpStatus?.let { it >= 500 } == true ->
            DiagnosticReading(DiagnosticStatus.ERROR, "Chưa thể kết nối máy chủ. Vui lòng thử lại.")
        else -> DiagnosticReading(DiagnosticStatus.WARNING, "Chưa thể kết nối máy chủ. Vui lòng thử lại.")
    }
}
