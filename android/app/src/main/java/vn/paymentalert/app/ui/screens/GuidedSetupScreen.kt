package vn.paymentalert.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.data.local.SetupStep
import vn.paymentalert.app.ui.DiagnosticStatus
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.model.ParserStatus

@Composable
internal fun GuidedSetupScreen(savedStep: SetupStep, state: MainUiState, viewModel: MainViewModel, modifier: Modifier) {
    var reviewedStep by rememberSaveable(savedStep) { mutableStateOf<SetupStep?>(null) }
    val step = reviewedStep ?: savedStep
    val first = step == SetupStep.TRIAL
    val back = { reviewedStep = SetupStep.entries[step.ordinal - 1] }
    val next = {
        if (step == savedStep) viewModel.advanceSetup(step)
        else reviewedStep = SetupStep.entries[step.ordinal + 1]
    }
    BackHandler(!first, back)
    val (title, icon, description) = when (step) {
        SetupStep.TRIAL -> Triple("Gói dùng thử", Icons.Outlined.AddCircle, "Tài khoản đủ điều kiện được dùng thử miễn phí 7 ngày.")
        SetupStep.NOTIFICATIONS -> Triple("Quyền thông báo", Icons.Outlined.Notifications,
            "Cho phép nhận diện thông báo tiền đến từ ngân hàng đã xác minh.")
        SetupStep.BANKS -> Triple("Chọn ngân hàng", Icons.Outlined.AccountBalance,
            "Chọn ngân hàng bạn dùng để nhận tiền.")
        SetupStep.VOICE -> Triple("Giọng đọc tiếng Việt", Icons.AutoMirrored.Outlined.VolumeUp,
            state.ttsStatus.readiness.messageVi)
        SetupStep.DIAGNOSTICS -> Triple("Hoàn tất thiết lập", Icons.Outlined.CheckCircle,
            "Bạn có thể kiểm tra lại quyền, ngân hàng và giọng đọc trong Cài đặt.")
        else -> return
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val current = step.ordinal + 2
        val total = SetupStep.entries.size
        Text("Bước $current / $total", style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(progress = { current.toFloat() / total }, modifier = Modifier.fillMaxWidth())
        SettingsIcon(icon)
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text(description)
        when (step) {
            SetupStep.TRIAL -> {
                Text(state.planStatusLabel, style = MaterialTheme.typography.titleMedium)
                if (state.entitlementState == EntitlementState.TRIAL_ACTIVE) {
                    state.entitlementDaysRemaining?.let { Text("Còn $it ngày dùng thử") }
                }
                val status = state.backendReading?.status
                if (status != null && status != DiagnosticStatus.READY && status != DiagnosticStatus.CHECKING) {
                    OutlinedButton(onClick = viewModel::syncEntitlementFromServer) { Text("Thử đồng bộ lại") }
                }
            }
            SetupStep.NOTIFICATIONS -> {
                if (state.notificationAccessGranted) Text("Đã cấp quyền thông báo.")
                else OutlinedButton(onClick = viewModel::openNotificationAccessSettings) { Text("Mở cài đặt quyền thông báo") }
            }
            SetupStep.BANKS -> {
                val banks = state.banks.filter { it.status == ParserStatus.VERIFIED }
                if (banks.isEmpty()) Text("Hiện chưa có ngân hàng được hỗ trợ.")
                banks.forEach { bank ->
                    SettingSwitch(Icons.Outlined.AccountBalance, bank.displayName, bank.bankId in state.prefs.enabledBankIds) {
                        viewModel.toggleBank(bank.bankId, it)
                    }
                }
            }
            SetupStep.VOICE -> {
                OutlinedButton(onClick = viewModel::openTtsSettings) { Text("Chọn giọng đọc Android") }
                OutlinedButton(onClick = { viewModel.triggerSafeTestAnnouncement() }, enabled = state.ttsStatus.vietnameseAvailable) {
                    Text("Nghe thử")
                }
            }
            else -> Unit
        }
        val syncing = first && (state.backendReading == null || state.backendReading.status == DiagnosticStatus.CHECKING)
        Button(onClick = next, modifier = Modifier.fillMaxWidth(), enabled = !syncing) {
            Text(if (step == SetupStep.DIAGNOSTICS) "Vào trang chủ" else "Tiếp tục thiết lập")
        }
        if (!first) OutlinedButton(onClick = back, modifier = Modifier.fillMaxWidth()) { Text("Quay lại") }
    }
}
