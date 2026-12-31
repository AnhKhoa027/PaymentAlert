package vn.paymentalert.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.paymentalert.app.data.local.SetupStep
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.DiagnosticStatus
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.bankAppInstalled
import vn.paymentalert.app.ui.enabledVerifiedBankIds
import vn.paymentalert.app.ui.theme.LocalPaColors
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.speech.SpeechVoiceSettings

/**
 * P24 onboarding screens: `trial` (1/5), `consent` (2/5 — OnboardingScreen),
 * `banks` (3/5), `voice-setup` (4/5), `done` (5/5).
 */
@Composable
internal fun GuidedSetupScreen(
    savedStep: SetupStep,
    state: MainUiState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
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
        } else {
            reviewedStep = SetupStep.entries[step.ordinal + 1]
        }
    }
    BackHandler(!first, back)

    val (bar, title, description) = when (step) {
        SetupStep.TRIAL -> Triple(
            "Thiết lập",
            "7 ngày dùng thử",
            "Bạn có thể trải nghiệm các tính năng khi quyền sử dụng được xác minh.",
        )
        SetupStep.NOTIFICATIONS -> Triple(
            "Quyền riêng tư",
            "Nghe đúng thông báo",
            "Cho phép Payment Alert nhận thông báo từ ứng dụng ngân hàng mà bạn chọn.",
        )
        SetupStep.BANKS -> Triple(
            "Chọn nguồn",
            "Ngân hàng sử dụng",
            "Chọn ứng dụng phù hợp. Chỉ nguồn đã xác minh mới được dùng để đọc.",
        )
        SetupStep.VOICE -> Triple(
            "Âm thanh",
            "Nghe thử giọng đọc",
            "Điều chỉnh để bạn có thể nghe rõ khi đang bán hàng.",
        )
        SetupStep.DIAGNOSTICS -> Triple(
            "Hoàn tất",
            "Thiết lập của bạn\nđã được lưu",
            "Xem lại tình trạng hệ thống trước khi bắt đầu nhận thông báo.",
        )
        SetupStep.COMPLETE -> return
    }
    val syncing = first && (state.backendReading == null || state.backendReading.status == DiagnosticStatus.CHECKING)
    val hPad = screenHorizontalPadding()
    val colors = MaterialTheme.colorScheme
    val paColors = LocalPaColors.current

    Column(modifier.fillMaxSize().background(colors.background)) {
        PaymentAlertTopBar(bar, if (first) null else back)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PaSetupProgress(step.ordinal + 1)
            if (step == SetupStep.DIAGNOSTICS) {
                PaSetupScene(Icons.Outlined.CheckCircle, "Đã lưu thiết lập", height = 200.dp)
            }
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground,
            )
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            when (step) {
                SetupStep.TRIAL -> {
                    val verifiedTrial = state.entitlementActive && state.entitlementState == EntitlementState.TRIAL_ACTIVE
                    PaTrialTicket {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Gói hiện tại", fontSize = 12.sp, color = colors.onSurfaceVariant)
                            PaBadge(
                                label = when {
                                    syncing -> "Đang kiểm tra"
                                    verifiedTrial -> "Đã kích hoạt"
                                    else -> state.entitlementStatusLabel
                                },
                                tone = if (verifiedTrial) PaBadgeTone.GREEN else PaBadgeTone.AMBER,
                            )
                        }
                        if (verifiedTrial && state.entitlementDaysRemaining != null) {
                            Text(
                                buildAnnotatedString {
                                    withStyle(SpanStyle(fontSize = 54.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-2).sp, color = paColors.accentGreen)) {
                                        append("${state.entitlementDaysRemaining}")
                                    }
                                    withStyle(SpanStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)) {
                                        append(" ngày")
                                    }
                                },
                            )
                            PaProgressBar(
                                fraction = (state.entitlementDaysRemaining / 7f).coerceIn(0f, 1f),
                                fillColor = paColors.accentGreen,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Đang hiệu lực", fontSize = 12.sp, color = colors.onSurfaceVariant)
                                state.currentPlanExpiry?.let {
                                    Text("Hết hạn $it", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                                }
                            }
                            state.prefs.entitlement.trialStartedAtUtcMs?.let {
                                Text("Bắt đầu ${CurrencyFormat.formatTimeVn(it)}", fontSize = 12.sp, color = colors.onSurfaceVariant)
                            }
                        } else {
                            Text(
                                if (syncing) "Đang xác minh quyền sử dụng…" else state.planStatusLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                            )
                        }
                    }
                    PaFlatList {
                        PaListRow(
                            title = "Tự động kích hoạt",
                            subtitle = "Không cần bấm thêm nút",
                            leading = { PaIconTile(Icons.Outlined.CheckCircle, transparent = true) },
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        PaListRow(
                            title = "Không tự động thu phí",
                            subtitle = "Bạn kiểm soát quyền sử dụng",
                            leading = { PaIconTile(Icons.Outlined.Shield, transparent = true) },
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        PaListRow(
                            title = "Quản lý gói",
                            subtitle = "Có thể xem lại trong Cài đặt",
                            leading = { PaIconTile(Icons.Outlined.Wallet, transparent = true) },
                        )
                    }
                    val status = state.backendReading?.status
                    if (status != null && status != DiagnosticStatus.READY && status != DiagnosticStatus.CHECKING) {
                        PaSecondaryButton("Thử đồng bộ lại", viewModel::syncEntitlementFromServer)
                    }
                }
                SetupStep.NOTIFICATIONS -> {
                    PaSetupScene(Icons.Outlined.Notifications, "Bạn kiểm soát quyền")
                    PaNotice("Bạn có thể thu hồi quyền bất cứ lúc nào. Khi mất quyền, ứng dụng dừng đọc.")
                    if (state.notificationAccessGranted) {
                        PaBadge("Đã cấp quyền")
                    } else {
                        PaSecondaryButton("Mở cài đặt quyền thông báo", viewModel::openNotificationAccessSettings)
                    }
                }
                SetupStep.BANKS -> {
                    PaSectionHeader("Ngân hàng")
                    PaBankList(state, viewModel::toggleBank)
                    PaNotice("Các tích hợp chưa xác minh không được đọc giao dịch thật.", warning = true)
                }
                SetupStep.VOICE -> {
                    PaSetupScene(Icons.AutoMirrored.Outlined.VolumeUp, "Giọng tiếng Việt")
                    PaCard {
                        Text("Mẫu thông báo", fontSize = 12.sp, color = colors.onSurfaceVariant)
                        Text(
                            "Bạn vừa nhận được\n150.000 đồng.",
                            fontSize = 21.sp,
                            lineHeight = 27.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        PaSoftButton(
                            label = "Nghe thử",
                            icon = Icons.Outlined.PlayArrow,
                            onClick = { viewModel.triggerSafeTestAnnouncement(voice = SpeechVoiceSettings(speed, state.prefs.speechPitch)) },
                            enabled = state.ttsStatus.vietnameseAvailable,
                        )
                        if (!state.ttsStatus.vietnameseAvailable) {
                            Text(state.ttsStatus.readiness.messageVi, fontSize = 12.sp, color = colors.onSurfaceVariant)
                            PaSecondaryButton("Chọn giọng đọc Android", viewModel::openTtsSettings)
                        }
                    }
                    VoiceSlider("Tốc độ đọc", speed, 0.6f..1.8f) { speed = it }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Chậm", fontSize = 12.sp, color = colors.onSurfaceVariant)
                        Text("Nhanh", fontSize = 12.sp, color = colors.onSurfaceVariant)
                    }
                }
                SetupStep.DIAGNOSTICS -> {
                    val bankReady = bankAppInstalled(state.enabledVerifiedBankIds, state.deviceDiagnostics.installedVerifiedBankIds) == true
                    PaCard(padding = 0.dp) {
                        PaListRow(
                            title = "Tài khoản",
                            subtitle = if (state.onboardingAccount) "Đã xác thực" else "Chưa xác thực",
                            leading = { PaIconTile(Icons.Outlined.PersonOutline) },
                            trailing = { PaBadge(if (state.onboardingAccount) "OK" else "Cần kiểm tra", warning = !state.onboardingAccount) },
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        PaListRow(
                            title = "Âm thanh",
                            subtitle = if (state.ttsStatus.vietnameseAvailable) "Sẵn sàng nghe thử" else "Cần giọng tiếng Việt",
                            leading = { PaIconTile(Icons.AutoMirrored.Outlined.VolumeUp) },
                            trailing = { PaBadge(if (state.ttsStatus.vietnameseAvailable) "OK" else "Cần kiểm tra", warning = !state.ttsStatus.vietnameseAvailable) },
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        PaListRow(
                            title = "Nguồn thông báo",
                            subtitle = if (bankReady) "Đã có nguồn đã xác minh" else "Chưa có ngân hàng đã xác minh",
                            leading = { PaIconTile(Icons.Outlined.AccountBalance) },
                            trailing = { PaBadge(if (bankReady) "OK" else "Cần kiểm tra", warning = !bankReady) },
                        )
                    }
                }
                SetupStep.COMPLETE -> Unit
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
        Box(Modifier.fillMaxWidth().background(colors.background).padding(horizontal = hPad, vertical = 12.dp)) {
            PrimaryButton(
                label = if (step == SetupStep.DIAGNOSTICS) "Vào trang chủ" else "Tiếp tục",
                icon = Icons.AutoMirrored.Outlined.ArrowForward,
                onClick = next,
                enabled = !syncing,
            )
        }
    }
}

@Composable
internal fun PaSetupProgress(current: Int, total: Int = 5) {
    val paColors = LocalPaColors.current
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Bước $current/$total",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = paColors.accentGreen,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .semantics { progressBarRangeInfo = ProgressBarRangeInfo(current.toFloat(), 0f..total.toFloat()) },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(total) { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (index < current) paColors.accentGreen else colors.outlineVariant),
                )
            }
        }
    }
}
