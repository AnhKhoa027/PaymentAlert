package vn.paymentalert.app.ui

import vn.paymentalert.app.data.remote.ApiResult

enum class DiagnosticStatus(val label: String) {
    READY("Sẵn sàng"),
    WARNING("Cần chú ý"),
    ERROR("Lỗi"),
    CHECKING("Đang kiểm tra"),
    NOT_CONFIGURED("Chưa thiết lập"),
    NOT_APPLICABLE("Không áp dụng"),
    UNKNOWN("Chưa xác định");

    val needsAttention: Boolean get() = this == WARNING || this == ERROR
}

internal fun listenerStatus(accessGranted: Boolean, connected: Boolean): DiagnosticStatus = when {
    !accessGranted -> DiagnosticStatus.NOT_APPLICABLE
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

internal fun bankAppInstalled(enabledVerifiedBankIds: Set<String>, installedVerifiedBankIds: Set<String>?): Boolean? =
    installedVerifiedBankIds?.takeIf { enabledVerifiedBankIds.isNotEmpty() }
        ?.any { it in enabledVerifiedBankIds }

internal fun backendReading(result: ApiResult<*>): DiagnosticReading = when (result) {
    is ApiResult.Success -> DiagnosticReading(DiagnosticStatus.READY, "Máy chủ đã trả về trạng thái quyền sử dụng.")
    is ApiResult.Error -> when {
        result.httpStatus == 401 || result.httpStatus == 403 ->
            DiagnosticReading(DiagnosticStatus.WARNING, "Máy chủ từ chối phiên hoặc quyền. Hãy kiểm tra tài khoản.")
        result.code == "CAPABILITY_UNAVAILABLE" ->
            DiagnosticReading(DiagnosticStatus.WARNING, "Máy chủ hiện chạy ở chế độ đọc. Thao tác ghi chưa được cấp phép.")
        result.code == "RATE_LIMITED" || result.httpStatus == 429 ->
            DiagnosticReading(DiagnosticStatus.WARNING, "Máy chủ đang giới hạn tần suất yêu cầu. Vui lòng thử lại sau.")
        result.code == "NETWORK_TIMEOUT" ->
            DiagnosticReading(DiagnosticStatus.WARNING, "Máy chủ phản hồi chậm (có thể đang khởi động lại). Đang giữ cache hợp lệ.")
        result.code == "BACKEND_UNAVAILABLE" || result.httpStatus?.let { it >= 500 } == true ->
            DiagnosticReading(DiagnosticStatus.ERROR, "Máy chủ thuê bao tạm thời không khả dụng.")
        else -> DiagnosticReading(DiagnosticStatus.WARNING, "Chưa xác minh được quyền qua máy chủ.")
    }
}
