package vn.paymentalert.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import vn.paymentalert.engine.speech.SpeechVoiceSettings
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.paymentalert.app.data.local.SetupStep
import vn.paymentalert.app.ui.DiagnosticStatus
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.enabledVerifiedBankIds
import vn.paymentalert.app.ui.bankAppInstalled
import vn.paymentalert.app.ui.theme.PaLime
import vn.paymentalert.engine.model.EntitlementState

@Composable
internal fun GuidedSetupScreen(savedStep: SetupStep, state: MainUiState, viewModel: MainViewModel, modifier: Modifier) {
    var speed by rememberSaveable(state.prefs.speechRate) { mutableFloatStateOf(state.prefs.speechRate) }
    var reviewedStep by rememberSaveable(savedStep) { mutableStateOf<SetupStep?>(null) }
    val step = reviewedStep ?: savedStep
    val first = step == SetupStep.TRIAL
    val back = { reviewedStep = SetupStep.entries[step.ordinal - 1] }
    val next = {
        if (step == savedStep) {
            if (step == SetupStep.VOICE && speed != state.prefs.speechRate) {
                viewModel.updateSpeechSettings(speed, state.prefs.speechPitch, state.prefs.announcementTemplate)
            }
            viewModel.advanceSetup(step)
        }
        else reviewedStep = SetupStep.entries[step.ordinal + 1]
    }
    BackHandler(!first, back)
    val (bar, title, description) = when (step) {
        SetupStep.TRIAL -> Triple("Thiết lập tài khoản", "Sẵn sàng bán hàng", "Tài khoản của bạn đã được xác thực.")
        SetupStep.NOTIFICATIONS -> Triple("Quyền thông báo", "Nghe đúng thông báo", "Cho phép nhận diện thông báo tiền đến từ ngân hàng đã xác minh.")
        SetupStep.BANKS -> Triple("Chọn nguồn", "Ngân hàng sử dụng", "Chọn ứng dụng phù hợp. Chỉ nguồn đã xác minh mới được dùng để đọc.")
        SetupStep.VOICE -> Triple("Âm thanh", "Nghe thử giọng đọc", "Điều chỉnh để bạn có thể nghe rõ khi đang bán hàng.")
        SetupStep.DIAGNOSTICS -> Triple("Hoàn tất", "Thiết lập của bạn", "Xem lại tình trạng hệ thống trước khi bắt đầu nhận thông báo.")
        SetupStep.COMPLETE -> return
    }
    val syncing = first && (state.backendReading == null || state.backendReading.status == DiagnosticStatus.CHECKING)
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaymentAlertTopBar(bar, if (first) null else back)
        PaSetupProgress(step.ordinal + 2)
        if (step == SetupStep.DIAGNOSTICS) PaSetupScene(Icons.Outlined.CheckCircle, "Hoàn tất các bước kiểm tra")
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when (step) {
            SetupStep.TRIAL -> {
                PaHero {
                    val verifiedTrial = state.entitlementActive && state.entitlementState == EntitlementState.TRIAL_ACTIVE
                    Text(if (syncing) "Đang xác minh quyền sử dụng…" else state.planStatusLabel)
                    if (verifiedTrial) {
                        state.entitlementDaysRemaining?.let {
                            Text("$it ngày", Modifier.align(Alignment.CenterHorizontally),
                                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 56.sp, lineHeight = 64.sp), color = PaLime)
                        }
                        Text("Trải nghiệm dùng thử", Modifier.align(Alignment.CenterHorizontally))
                        state.currentPlanExpiry?.let { Text("Có hiệu lực đến $it") }
                    }
                }
                PaCard {
                    Text("Gói dùng thử không tự động thu phí", style = MaterialTheme.typography.titleSmall)
                    Text("Quản lý quyền sử dụng trong Cài đặt.", style = MaterialTheme.typography.bodySmall)
                }
                val status = state.backendReading?.status
                if (status != null && status != DiagnosticStatus.READY && status != DiagnosticStatus.CHECKING) {
                    OutlinedButton(onClick = viewModel::syncEntitlementFromServer) { Text("Thử đồng bộ lại") }
                }
            }
            SetupStep.NOTIFICATIONS -> {
                PaSetupScene(Icons.Outlined.Notifications, "Bạn kiểm soát quyền")
                PaNotice("Bạn có thể thu hồi quyền trong Cài đặt. Khi mất quyền, ứng dụng dừng đọc.")
                if (state.notificationAccessGranted) PaBadge("Đã cấp quyền")
                else PrimaryButton("Mở cài đặt quyền thông báo", viewModel::openNotificationAccessSettings)
            }
            SetupStep.BANKS -> {
                PaBankList(state, viewModel::toggleBank)
                PaNotice("Các tích hợp chưa xác minh không được đọc giao dịch thật.", warning = true)
            }
            SetupStep.VOICE -> {
                PaSetupScene(Icons.AutoMirrored.Outlined.VolumeUp, "Giọng tiếng Việt", wave = true)
                PaCard {
                    Text(state.ttsStatus.readiness.messageVi)
                    OutlinedButton(onClick = viewModel::openTtsSettings) { Text("Chọn giọng đọc Android") }
                    OutlinedButton(
                        onClick = { viewModel.triggerSafeTestAnnouncement(voice = SpeechVoiceSettings(speed, state.prefs.speechPitch)) },
                        enabled = state.ttsStatus.vietnameseAvailable,
                    ) {
                        Text("Nghe thử minh họa")
                    }
                    VoiceSlider("Tốc độ đọc", speed, 0.6f..1.8f) { speed = it }
                }
            }
            SetupStep.DIAGNOSTICS -> PaCard {
                PaBadge(if (state.onboardingAccount) "Tài khoản đã xác thực" else "Chưa xác thực tài khoản", !state.onboardingAccount)
                PaBadge(if (state.ttsStatus.vietnameseAvailable) "Có giọng tiếng Việt" else "Cần giọng tiếng Việt",
                    !state.ttsStatus.vietnameseAvailable)
                val bankReady = bankAppInstalled(state.enabledVerifiedBankIds, state.deviceDiagnostics.installedVerifiedBankIds) == true
                PaBadge(if (bankReady) "Đã có nguồn phù hợp" else "Cần kiểm tra nguồn thông báo", !bankReady)
                PaBadge(if (state.listeningReady) "Sẵn sàng lắng nghe" else "Chưa đủ điều kiện lắng nghe", !state.listeningReady)
            }
            SetupStep.COMPLETE -> Unit
        }
        PrimaryButton(if (step == SetupStep.DIAGNOSTICS) "Vào trang chủ" else "Tiếp tục", next, !syncing)
    }
}

@Composable
internal fun PaSetupProgress(current: Int) {
    val total = SetupStep.entries.size
    Text("Bước $current/$total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    Row(
        Modifier.fillMaxWidth().semantics { progressBarRangeInfo = ProgressBarRangeInfo(current.toFloat(), 0f..total.toFloat()) },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        repeat(total) { index ->
            Box(Modifier.weight(1f).height(5.dp).background(
                if (index < current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape,
            ))
        }
    }
}

@Composable
internal fun PaSetupScene(icon: ImageVector, label: String, wave: Boolean = false) {
    PaHero {
        Box(Modifier.fillMaxWidth().heightIn(min = 160.dp), contentAlignment = Alignment.Center) {
            if (wave) PaWave(Modifier.size(215.dp, 66.dp))
            PaIconTile(icon, size = 64.dp)
            Text(label, Modifier.align(Alignment.BottomEnd), style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}
