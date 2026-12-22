package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.data.local.SetupStep
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.engine.model.ParserStatus

@Composable
internal fun GuidedSetupScreen(step: SetupStep, state: MainUiState, viewModel: MainViewModel, modifier: Modifier) {
    if (step == SetupStep.DIAGNOSTICS) {
        Column(modifier) {
            DiagnosticsScreen(state, viewModel, onBack = { viewModel.advanceSetup(step) }, backLabel = "Vào trang chủ")
        }
        return
    }
    val (title, description) = when (step) {
        SetupStep.TRIAL -> "Dùng thử 7 ngày" to "Kích hoạt dùng thử miễn phí nếu tài khoản đủ điều kiện."
        SetupStep.NOTIFICATIONS -> "Quyền truy cập thông báo" to if (state.notificationAccessGranted) {
            "Android đã cấp quyền truy cập thông báo."
        } else {
            "Cấp quyền để nhận diện thông báo chuyển khoản từ ngân hàng đã xác minh. Ứng dụng bỏ qua OTP và thông báo không liên quan."
        }
        SetupStep.BANKS -> "Chọn ngân hàng" to "Chọn ngân hàng đã được xác minh để nhận thông báo."
        SetupStep.VOICE -> "Giọng đọc tiếng Việt" to state.ttsStatus.readiness.messageVi
        else -> return
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaymentAlertLogo()
        Text("Bước ${step.ordinal + 2} / ${SetupStep.entries.size}", style = MaterialTheme.typography.bodySmall)
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(description)
        when (step) {
            SetupStep.TRIAL -> {
                Text(state.entitlementStatusLabel)
                Button(onClick = viewModel::activateTrialOnServer, enabled = !state.entitlementActive) {
                    Text("Kích hoạt dùng thử")
                }
            }
            SetupStep.NOTIFICATIONS -> {
                if (!state.notificationAccessGranted) {
                    Button(onClick = viewModel::openNotificationAccessSettings) { Text("Mở cài đặt quyền thông báo") }
                    Text("Nếu Android báo hạn chế vì nguồn cài đặt, hãy dùng kênh phân phối đáng tin cậy.")
                }
            }
            SetupStep.BANKS -> {
                val banks = state.banks.filter { it.status == ParserStatus.VERIFIED }
                if (banks.isEmpty()) Text("Chưa có ngân hàng được hỗ trợ.")
                banks.forEach { bank ->
                    OutlinedButton(onClick = { viewModel.toggleBank(bank.bankId, bank.bankId !in state.prefs.enabledBankIds) }) {
                        Text(if (bank.bankId in state.prefs.enabledBankIds) "Bỏ chọn ${bank.displayName}" else "Chọn ${bank.displayName}")
                    }
                }
            }
            SetupStep.VOICE -> {
                OutlinedButton(onClick = viewModel::openTtsSettings) { Text("Mở cài đặt giọng đọc Android") }
                Button(onClick = { viewModel.triggerSafeTestAnnouncement() }, enabled = state.ttsStatus.vietnameseAvailable) {
                    Text("Đọc thử 150.000 đồng")
                }
            }
        }
        OutlinedButton(onClick = { viewModel.advanceSetup(step) }, modifier = Modifier.fillMaxWidth()) {
            Text("Tiếp tục thiết lập")
        }
    }
}
