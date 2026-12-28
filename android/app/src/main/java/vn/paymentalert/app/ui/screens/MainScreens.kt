package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.data.remote.SupportTopic
import vn.paymentalert.app.data.remote.signInActionLabel
import vn.paymentalert.app.service.TtsReadiness
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.DiagnosticStatus
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.bankAppInstalled
import vn.paymentalert.app.ui.enabledVerifiedBankIds
import vn.paymentalert.app.ui.listenerStatus
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.model.OrderMatchResult
import vn.paymentalert.engine.model.ParserStatus

@Composable
fun OnboardingScreen(onAcceptConsent: () -> Unit, onDeclineConsent: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaymentAlertTopBar("Quyền riêng tư")
        PaSetupProgress(1)
        Text("Nghe đúng thông báo", style = MaterialTheme.typography.headlineSmall)
        Text("Cho phép PaymentAlert nhận thông báo tiền đến từ ứng dụng ngân hàng bạn chọn.")
        PaSetupScene(Icons.Outlined.Notifications, "Bạn kiểm soát quyền")
        PaCard {
            Text("Chỉ đọc sau khi bạn đồng ý", style = MaterialTheme.typography.titleSmall)
            Text("Chỉ nhận diện các nguồn đã xác minh và loại bỏ thông báo OTP.")
            Text("Nội dung thông báo và lịch sử giao dịch lưu trên điện thoại.")
        }
        PaNotice("Bạn có thể thu hồi quyền bất cứ lúc nào trong Cài đặt.")
        PrimaryButton("Đồng ý đọc thông báo", onAcceptConsent)
        OutlinedButton(onClick = onDeclineConsent, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Để sau")
        }
    }
}

@Composable
fun BanksScreen(state: MainUiState, viewModel: MainViewModel, onBack: () -> Unit) {
    val verified = state.banks.count { it.status == ParserStatus.VERIFIED }
    val experimental = state.banks.count { it.status == ParserStatus.EXPERIMENTAL }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PaymentAlertTopBar("Ngân hàng", onBack)
        PaCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Nguồn thông báo", style = MaterialTheme.typography.bodySmall)
                    Text("Ngân hàng", style = MaterialTheme.typography.headlineSmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                    state.banks.filter { bankLogoResource(it.bankId) != null }.take(3).forEach {
                        PaBankLogo(it.bankId, 37.dp)
                    }
                }
            }
            PaBadge("$verified nguồn đã xác minh", verified == 0)
            Text("$experimental nguồn thử nghiệm", style = MaterialTheme.typography.bodySmall)
        }
        SettingsSection("Danh sách nguồn") { PaBankList(state, viewModel::toggleBank) }
        PaNotice("Chỉ nguồn đã xác minh được phép đọc thông báo. Logo dùng để nhận diện ngân hàng.")
    }
}

@Composable
internal fun PaBankList(state: MainUiState, onToggle: (String, Boolean) -> Unit) {
    PaCard(padding = 0.dp) {
        if (state.banks.isEmpty()) EmptyState("Chưa có nguồn ngân hàng.")
        state.banks.forEachIndexed { index, bank ->
            if (index > 0) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val verified = bank.status == ParserStatus.VERIFIED
            val label = when (bank.status) {
                ParserStatus.VERIFIED -> when (bank.bankId in state.deviceDiagnostics.installedVerifiedBankIds.orEmpty()) {
                    true -> "Đã xác minh · Đã cài"
                    false -> if (state.deviceDiagnostics.installedVerifiedBankIds == null) "Đã xác minh · Chưa kiểm tra cài đặt"
                        else "Đã xác minh · Chưa cài"
                }
                ParserStatus.EXPERIMENTAL -> "Thử nghiệm"
                ParserStatus.DISABLED -> "Chưa hỗ trợ"
                ParserStatus.TEMPORARILY_UNSUPPORTED -> "Tạm ngừng hỗ trợ"
            }
            val checked = bank.bankId in state.prefs.enabledBankIds
            ListItem(
                headlineContent = { Text(bank.displayName, style = MaterialTheme.typography.titleSmall) },
                supportingContent = if (verified) { { Text(label) } } else null,
                leadingContent = { PaBankLogo(bank.bankId) },
                trailingContent = {
                    if (verified) Switch(checked, { onToggle(bank.bankId, it) },
                        modifier = Modifier.semantics { contentDescription = bank.displayName })
                    else PaBadge(label, warning = bank.status == ParserStatus.EXPERIMENTAL)
                },
            )
        }
    }
}


@Composable
fun OrderMatchScreen(viewModel: MainViewModel, masked: Boolean, onBack: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    var invalidAmount by rememberSaveable { mutableStateOf(false) }
    var result by remember { mutableStateOf<OrderMatchResult?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaymentAlertTopBar("Đối soát", onBack)
        Text("Kiểm tra số tiền", style = MaterialTheme.typography.headlineSmall)
        Text("So khớp số tiền dự kiến với thông báo tiền đến nhận được trong 30 phút gần đây. Không thay thế xác nhận quyết toán từ ngân hàng.", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
            value = input,
            onValueChange = {
                input = it
                invalidAmount = false
                result = null
            },
            label = { Text("Số tiền đơn hàng (VND)") },
            isError = invalidAmount,
            supportingText = { if (invalidAmount) Text("Nhập số nguyên dương, ví dụ 150000.") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                val amount = CurrencyFormat.parseOrderAmount(input)
                invalidAmount = amount == null
                result = amount?.let { viewModel.matchOrderAmount(it) }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Kiểm tra khớp tiền")
        }
        when (val r = result) {
            is OrderMatchResult.Matched -> PaNotice("Phát hiện 1 thông báo trùng khớp số tiền: ${CurrencyFormat.formatVnd(r.transaction.amountVnd, masked)} (${r.transaction.bankId.uppercase()}).")
            is OrderMatchResult.MultipleMatches -> PaNotice("Phát hiện ${r.matches.size} thông báo cùng số tiền — vui lòng kiểm tra thủ công để tránh nhầm đơn.")
            is OrderMatchResult.DifferentAmount -> PaNotice("Chưa khớp đúng. Giao dịch gần nhất lệch ${CurrencyFormat.formatVnd(r.differenceVnd, masked)}.")
            OrderMatchResult.NoMatch -> EmptyState("Chưa phát hiện thông báo phù hợp trong 30 phút qua.")
            null -> Unit
        }
        PaNotice("Đối soát dựa trên thông báo. Kiểm tra ứng dụng ngân hàng khi cần xác nhận giao dịch.", warning = true)
    }
}

private enum class DiagnosticGroup(val label: String) {
    NOTIFICATIONS("Quyền thông báo"), SERVICE("Dịch vụ nhận diện"), VOICE("Giọng đọc"),
    ACCOUNT("Tài khoản và gói sử dụng"), BANK("Ngân hàng"), CONNECTION("Kết nối"),
}

@Composable
fun DiagnosticsScreen(state: MainUiState, viewModel: MainViewModel, onBack: () -> Unit, backLabel: String = "Quay lại") {
    val signedIn = state.onboardingAccount
    val facts = state.deviceDiagnostics
    val bankInstalled = bankAppInstalled(state.enabledVerifiedBankIds, facts.installedVerifiedBankIds)
    val networkStatus = when (facts.online) {
        true -> DiagnosticStatus.READY
        false -> DiagnosticStatus.WARNING
        null -> DiagnosticStatus.UNKNOWN
    }
    val backendStatus = state.backendReading?.status ?: when {
        vn.paymentalert.app.BuildConfig.API_BASE_URL.isBlank() -> DiagnosticStatus.NOT_CONFIGURED
        !signedIn -> DiagnosticStatus.NOT_APPLICABLE
        else -> DiagnosticStatus.UNKNOWN
    }
    val checks = diagnosticChecks(state, signedIn, networkStatus, backendStatus, bankInstalled)
    val sections = listOf(
        DiagnosticGroup.NOTIFICATIONS to Icons.Outlined.Notifications,
        DiagnosticGroup.SERVICE to Icons.Outlined.MonitorHeart,
        DiagnosticGroup.VOICE to Icons.AutoMirrored.Outlined.VolumeUp,
        DiagnosticGroup.ACCOUNT to Icons.Outlined.AccountCircle,
        DiagnosticGroup.BANK to Icons.Outlined.AccountBalance,
        DiagnosticGroup.CONNECTION to Icons.Outlined.Wifi,
    ).map { (group, icon) -> Triple(group, icon, checks.filter { it.group == group }) }
    var selectedGroup by rememberSaveable { mutableStateOf<DiagnosticGroup?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (backLabel != "Quay lại") Text("Bước 6 / 6", style = MaterialTheme.typography.bodySmall)
        PaymentAlertTopBar("Chẩn đoán", onBack.takeIf { backLabel == "Quay lại" }) {
            IconButton(onClick = viewModel::checkBackend) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Kiểm tra lại")
            }
        }
        val attentionCount = checks.count { it.status.needsAttention || it.status == DiagnosticStatus.NOT_CONFIGURED }
        PaCard {
            PaIconTile(Icons.Outlined.MonitorHeart, PaTone.GOLD, 64.dp)
            Text(if (attentionCount > 0) "Cần kiểm tra $attentionCount mục" else "Kết quả kiểm tra",
                style = MaterialTheme.typography.titleLarge)
            PaBadge(if (state.listeningReady) "Sẵn sàng lắng nghe" else "Chưa sẵn sàng", !state.listeningReady)
        }
        Text("Kết quả kiểm tra", style = MaterialTheme.typography.titleMedium)
        PaCard(padding = 0.dp) {
            sections.forEach { (group, icon, items) ->
                val summary = items.firstOrNull { it.status == DiagnosticStatus.ERROR }
                    ?: items.firstOrNull { it.status.needsAttention || it.status == DiagnosticStatus.NOT_CONFIGURED }
                    ?: items.first()
                SettingsItem(icon, group.label, "${summary.status.label} · ${summary.reason}") { selectedGroup = group }
            }
        }
        if (backLabel != "Quay lại") PrimaryButton(backLabel, onBack)
        TextButton(onClick = {
            viewModel.shareDiagnosticSummary(
                buildList {
                    add("PaymentAlert ${vn.paymentalert.app.BuildConfig.VERSION_NAME}")
                    add("Android API ${android.os.Build.VERSION.SDK_INT}")
                    checks.forEach { add("${it.title} · ${it.status.label}") }
                }.joinToString("\n"),
            )
        }) { Text("Chia sẻ chẩn đoán") }
    }

    sections.firstOrNull { it.first == selectedGroup }?.let { (group, _, items) ->
        AlertDialog(
            onDismissRequest = { selectedGroup = null },
            title = { Text(group.label) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items.forEach { DiagnosticRow(it.title, it.status, it.reason) }
                    when (group) {
                        DiagnosticGroup.NOTIFICATIONS -> {
                            if (!state.notificationAccessGranted) {
                                Text("Nếu Android giới hạn quyền theo nguồn cài, hãy dùng kênh phân phối đáng tin cậy.")
                            }
                            TextButton(onClick = viewModel::openNotificationAccessSettings) { Text("Mở quyền thông báo Android") }
                        }
                        DiagnosticGroup.VOICE -> {
                            TextButton(onClick = viewModel::openTtsSettings) { Text("Mở cài đặt giọng đọc") }
                            TextButton(onClick = { viewModel.triggerSafeTestAnnouncement() }, enabled = state.ttsStatus.vietnameseAvailable) {
                                Text("Đọc thử")
                            }
                        }
                        else -> Unit
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedGroup = null }) { Text("Đóng") } },
        )
    }
}

private fun configured(ready: Boolean) = if (ready) DiagnosticStatus.READY else DiagnosticStatus.NOT_CONFIGURED

private data class DiagnosticCheck(
    val group: DiagnosticGroup,
    val title: String,
    val status: DiagnosticStatus,
    val reason: String,
)

private fun diagnosticChecks(
    state: MainUiState,
    signedIn: Boolean,
    networkStatus: DiagnosticStatus,
    backendStatus: DiagnosticStatus,
    bankInstalled: Boolean?,
): List<DiagnosticCheck> {
    val access = state.notificationAccessGranted
    val tts = state.ttsStatus.readiness
    val facts = state.deviceDiagnostics
    val banksEnabled = state.enabledVerifiedBankIds.isNotEmpty()
    return listOf(
        DiagnosticCheck(DiagnosticGroup.NOTIFICATIONS, "Quyền truy cập thông báo", configured(access),
            if (access) "Android đã cấp quyền." else "Mở Cài đặt quyền thông báo của Android."),
        DiagnosticCheck(DiagnosticGroup.SERVICE, "Kết nối dịch vụ thông báo", listenerStatus(access, state.listenerConnected), when {
            !access -> "Dịch vụ cần quyền truy cập thông báo."
            state.listenerConnected -> "Dịch vụ đã kết nối."
            else -> "Quyền đã cấp, đang chờ Android kết nối dịch vụ."
        }),
        DiagnosticCheck(DiagnosticGroup.NOTIFICATIONS, "Đồng ý đọc thông báo", configured(state.notificationConsentGranted),
            if (state.notificationConsentGranted) "Đã đồng ý." else "Xem và lựa chọn trong Cài đặt PaymentAlert."),
        DiagnosticCheck(DiagnosticGroup.VOICE, "Công cụ giọng đọc", when (tts) {
            TtsReadiness.INITIALIZING -> DiagnosticStatus.CHECKING
            TtsReadiness.ENGINE_NOT_AVAILABLE -> DiagnosticStatus.NOT_CONFIGURED
            TtsReadiness.INITIALIZATION_FAILED -> DiagnosticStatus.ERROR
            else -> DiagnosticStatus.READY
        }, if (state.ttsStatus.initialized) "Đã kết nối công cụ giọng đọc." else tts.messageVi),
        DiagnosticCheck(DiagnosticGroup.VOICE, "Giọng tiếng Việt", when (tts) {
            TtsReadiness.INITIALIZING -> DiagnosticStatus.CHECKING
            TtsReadiness.LANGUAGE_UNSUPPORTED, TtsReadiness.VOICE_DATA_MISSING -> DiagnosticStatus.WARNING
            TtsReadiness.READY, TtsReadiness.OFFLINE_VOICE_UNAVAILABLE -> DiagnosticStatus.READY
            else -> DiagnosticStatus.NOT_APPLICABLE
        }, if (tts == TtsReadiness.OFFLINE_VOICE_UNAVAILABLE) "Công cụ hỗ trợ tiếng Việt." else tts.messageVi),
        DiagnosticCheck(DiagnosticGroup.VOICE, "Giọng tiếng Việt ngoại tuyến", when {
            tts == TtsReadiness.INITIALIZING -> DiagnosticStatus.CHECKING
            state.ttsStatus.vietnameseAvailable -> DiagnosticStatus.READY
            tts == TtsReadiness.OFFLINE_VOICE_UNAVAILABLE -> DiagnosticStatus.WARNING
            else -> DiagnosticStatus.NOT_APPLICABLE
        }, tts.messageVi),
        DiagnosticCheck(DiagnosticGroup.VOICE, "Âm lượng phương tiện", if (state.mediaVolumePercent > 0) DiagnosticStatus.READY else DiagnosticStatus.WARNING,
            if (state.mediaVolumePercent > 0) "${state.mediaVolumePercent}%" else "Đang tắt tiếng. Hãy tăng âm lượng phương tiện."),
        DiagnosticCheck(DiagnosticGroup.VOICE, "Âm thanh Bluetooth", when (facts.bluetoothAudioAvailable) {
            true -> DiagnosticStatus.READY
            false -> DiagnosticStatus.NOT_APPLICABLE
            null -> DiagnosticStatus.UNKNOWN
        }, when (facts.bluetoothAudioAvailable) {
            true -> "Có thiết bị đầu ra Bluetooth. Nghe thử để kiểm tra loa đang phát."
            false -> "Chưa có loa Bluetooth kết nối."
            null -> "Chưa kiểm tra thiết bị đầu ra."
        }),
        DiagnosticCheck(DiagnosticGroup.ACCOUNT, "Tài khoản Google", configured(signedIn),
            if (signedIn) "Có phiên Google trên thiết bị." else "Đăng nhập để kiểm tra gói."),
        DiagnosticCheck(DiagnosticGroup.CONNECTION, "Internet", networkStatus, when (facts.online) {
            true -> "Android xác nhận có kết nối Internet."
            false -> "Kết nối chưa được xác nhận. Bạn vẫn có thể xem lịch sử trên máy."
            null -> "Chưa kiểm tra kết nối."
        }),
        DiagnosticCheck(DiagnosticGroup.CONNECTION, "Máy chủ thuê bao", backendStatus, state.backendReading?.reason ?: when {
            backendStatus == DiagnosticStatus.NOT_CONFIGURED -> "Bản cài chưa có địa chỉ máy chủ."
            !signedIn -> "Đăng nhập để kiểm tra quyền từ máy chủ."
            else -> "Chọn Kiểm tra lại để xác minh kết nối máy chủ."
        }),
        DiagnosticCheck(DiagnosticGroup.ACCOUNT, "Quyền thuê bao", if (signedIn && !state.entitlementActive) DiagnosticStatus.WARNING else configured(state.entitlementActive),
            state.entitlementStatusLabel),
        DiagnosticCheck(DiagnosticGroup.BANK, "Ngân hàng hỗ trợ", configured(banksEnabled),
            if (banksEnabled) "Đã bật cấu hình được xác minh." else "Chưa bật ngân hàng được xác minh."),
        DiagnosticCheck(DiagnosticGroup.BANK, "Ứng dụng ngân hàng", when (bankInstalled) {
            true -> DiagnosticStatus.READY
            false -> DiagnosticStatus.WARNING
            null -> if (banksEnabled) DiagnosticStatus.UNKNOWN else DiagnosticStatus.NOT_APPLICABLE
        }, when (bankInstalled) {
            true -> "Đã tìm thấy ứng dụng ngân hàng đã bật và được xác minh."
            false -> "Kiểm tra ứng dụng tương ứng với ngân hàng đã bật."
            null -> if (banksEnabled) "Chưa kiểm tra ứng dụng ngân hàng." else "Cần bật ngân hàng được xác minh để kiểm tra."
        }),
        DiagnosticCheck(DiagnosticGroup.SERVICE, "Hạn chế chạy nền", when (facts.backgroundRestricted) {
            true -> DiagnosticStatus.WARNING
            false -> DiagnosticStatus.READY
            null -> DiagnosticStatus.UNKNOWN
        }, when (facts.backgroundRestricted) {
            true -> "Kiểm tra mục sử dụng pin của PaymentAlert trong Cài đặt Android."
            false -> "Android không báo hạn chế chạy nền."
            null -> "Chưa xác định hạn chế chạy nền."
        }),
    )
}

@Composable
private fun DiagnosticRow(title: String, status: DiagnosticStatus, reason: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (status == DiagnosticStatus.CHECKING) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
        } else {
            val (icon, color) = when (status) {
                DiagnosticStatus.READY -> Icons.Outlined.CheckCircle to MaterialTheme.colorScheme.primary
                DiagnosticStatus.WARNING -> Icons.Outlined.Warning to MaterialTheme.colorScheme.tertiary
                DiagnosticStatus.ERROR -> Icons.Outlined.Error to MaterialTheme.colorScheme.error
                else -> Icons.Outlined.Info to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Icon(icon, contentDescription = null, tint = color)
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text("${status.label} · $reason", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun SubscriptionScreen(
    state: MainUiState, viewModel: MainViewModel, onBack: () -> Unit,
    accountOnly: Boolean = false, onPlan: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? android.app.Activity
    val signedIn by viewModel.signedIn.collectAsState()
    val signInBusy by viewModel.signInBusy.collectAsState()
    val deletionInProgress by viewModel.deletionInProgress.collectAsState()
    val supportInProgress by viewModel.supportInProgress.collectAsState()
    var confirmDeletion by rememberSaveable { mutableStateOf(false) }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var chooseSupportTopic by rememberSaveable { mutableStateOf(false) }
    var terms by rememberSaveable { mutableStateOf(false) }
    var privacy by rememberSaveable { mutableStateOf(false) }
    val syncing = state.backendReading?.status == DiagnosticStatus.CHECKING
    val manageSubscription = state.entitlementState in setOf(
        EntitlementState.SUBSCRIPTION_ACTIVE, EntitlementState.SUBSCRIPTION_GRACE_PERIOD,
        EntitlementState.SUBSCRIPTION_PENDING, EntitlementState.SUBSCRIPTION_ON_HOLD,
        EntitlementState.SUBSCRIPTION_CANCELED,
    )
    androidx.compose.runtime.LaunchedEffect(accountOnly) { if (!accountOnly) viewModel.refreshBillingProducts() }

    var paymentInfo by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PaymentAlertTopBar(if (accountOnly) "Tài khoản" else "Gói sử dụng", onBack)
        if (accountOnly && signedIn) {
            PaCard(padding = 0.dp) { ListItem(
                headlineContent = { Text(state.accountName?.takeIf(String::isNotBlank) ?: "Tài khoản Google") },
                supportingContent = state.accountEmail?.let { email -> { Text(email) } },
                leadingContent = { SettingsIcon(Icons.Outlined.AccountCircle) },
            )
            }
            PaHero {
                Text(state.planStatusLabel, style = MaterialTheme.typography.titleLarge)
                if (state.entitlementActive) state.entitlementDaysRemaining?.let { Text("Còn $it ngày sử dụng") }
                state.currentPlanExpiry?.let { Text("Có hiệu lực đến $it") }
                Button(onClick = onPlan) { Text("Xem gói sử dụng") }
            }
            if (!syncing) {
                SettingsItem(Icons.Outlined.Refresh, "Trạng thái đồng bộ", state.backendReading?.reason,
                    viewModel::syncEntitlementFromServer)
            } else Text("Đang đồng bộ thông tin tài khoản.")
            SettingsItem(Icons.Outlined.Security, "Chính sách quyền riêng tư") { privacy = true }
            if (!supportInProgress && !deletionInProgress) {
                SettingsItem(Icons.Outlined.Info, "Trợ giúp và hỗ trợ") { chooseSupportTopic = true }
                SettingsItem(Icons.AutoMirrored.Outlined.ExitToApp, "Đăng xuất") { confirmSignOut = true }
            }
            if (activity != null && !deletionInProgress) {
                androidx.compose.material3.HorizontalDivider()
                SettingsItem(Icons.Outlined.Delete, "Xóa tài khoản") { confirmDeletion = true }
            } else if (deletionInProgress) Text("Đang gửi yêu cầu xóa…")
        }
        if (!accountOnly) {
            PaHero {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SettingsIcon(Icons.Outlined.AddCircle)
                        Text("PaymentAlert Plus", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(state.planStatusLabel)
                    if (state.entitlementActive) state.entitlementDaysRemaining?.let { Text("Còn $it ngày sử dụng") }
                    if (state.entitlementActive) {
                        state.prefs.entitlement.validUntilUtcMs?.let { expiry ->
                            val date = java.time.Instant.ofEpochMilli(expiry)
                                .atZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate()
                                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                            Text("Ngày hết hạn $date")
                        }
                    }
                    if (signedIn) {
                        TextButton(onClick = viewModel::syncEntitlementFromServer, enabled = !syncing) {
                            Text(if (syncing) "Đang đồng bộ thông tin tài khoản." else "Cập nhật trạng thái gói")
                        }
                    }
            }
            Text("Đọc thông báo tiền đến bằng giọng Việt ngoại tuyến từ ngân hàng đã hỗ trợ.")
            if (manageSubscription) {
                PrimaryButton("Quản lý gói trên Google Play", viewModel::openPlaySubscriptions)
            } else {
                val billingMessage = state.billingMessage
                val loadingPrices = billingMessage == "Đang tải giá từ Google Play…" || billingMessage == "Đang kết nối Google Play…"
                if (!loadingPrices) listOf("P1M" to "Gói tháng", "P1Y" to "Gói năm").forEach { (period, label) ->
                    val product = state.billingProducts.firstOrNull { it.billingPeriod == period }
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(label, style = MaterialTheme.typography.titleMedium)
                            Text(product?.formattedPrice ?: "Gói này hiện chưa khả dụng", style = MaterialTheme.typography.bodyMedium)
                            if (product != null) Text(if (period == "P1M") "Tự gia hạn mỗi tháng" else "Tự gia hạn mỗi năm")
                            if (signedIn && activity != null && product != null) {
                                PrimaryButton("Đăng ký $label", { viewModel.purchaseSubscription(activity, product) })
                            }
                        }
                    }
                }
                if (loadingPrices) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp))
                        Text("Đang tải giá từ Google Play…")
                    }
                } else if (billingMessage != null) {
                    TextButton(onClick = viewModel::refreshBillingProducts) { Text("Tải lại giá gói") }
                }
            }
        }
        if (!signedIn && activity != null) {
            PrimaryButton(if (signInBusy) "Đang đăng nhập…" else signInActionLabel(context), { viewModel.signIn(activity) }, !signInBusy)
        }
        if (!accountOnly) {
            TextButton(onClick = viewModel::restorePurchases, enabled = signedIn) { Text("Khôi phục giao dịch mua") }
            SettingsItem(Icons.Outlined.Info, "Thông tin thanh toán") { paymentInfo = true }
        }
    }
    if (paymentInfo) AlertDialog(
        onDismissRequest = { paymentInfo = false },
        title = { Text("Thông tin thanh toán") },
        text = {
            Column {
                Text("Gói tự gia hạn qua Google Play. MoMo và phương thức khác có thể hiển thị tùy tài khoản và khu vực.")
                TextButton(onClick = { paymentInfo = false; terms = true }) { Text("Điều khoản sử dụng") }
            }
        },
        confirmButton = { TextButton(onClick = { paymentInfo = false }) { Text("Đóng") } },
    )
    if (terms) LegalDialog(LegalTopic.TERMS) { terms = false }
    if (privacy) LegalDialog(LegalTopic.PRIVACY) { privacy = false }
    if (confirmSignOut && signedIn) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Đăng xuất tài khoản?") },
            text = { Text("Tính năng đọc tự động sẽ tạm dừng. Lịch sử giao dịch vẫn lưu trên thiết bị.") },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; viewModel.signOut() }) { Text("Đăng xuất") }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Hủy") } },
        )
    }
    if (confirmDeletion && signedIn && activity != null) {
        AlertDialog(
            onDismissRequest = { confirmDeletion = false },
            title = { Text("Gửi yêu cầu xóa tài khoản?") },
            text = { Text("Xác thực lại bằng Google để gửi yêu cầu. Bạn có thể xóa lịch sử trên thiết bị trong mục Giao dịch.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeletion = false
                    viewModel.requestAccountDeletion(activity)
                }) { Text("Xác thực và gửi") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeletion = false }) { Text("Hủy") }
            },
        )
    }
    if (chooseSupportTopic && signedIn) {
        AlertDialog(
            onDismissRequest = { chooseSupportTopic = false },
            title = { Text("Chọn chủ đề hỗ trợ") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Chọn một chủ đề để gửi yêu cầu. Ứng dụng chỉ gửi chủ đề và phiên bản.")
                    SupportTopic.entries.forEach { topic ->
                        TextButton(
                            onClick = {
                                chooseSupportTopic = false
                                viewModel.submitSupport(topic)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(topic.label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { chooseSupportTopic = false }) { Text("Hủy") } },
        )
    }
}
