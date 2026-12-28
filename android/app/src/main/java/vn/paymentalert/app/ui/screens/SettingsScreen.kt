package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import vn.paymentalert.app.data.remote.SupportTopic
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.BuildConfig
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel

internal enum class SettingsPage(val label: String) {
    AUDIO("Âm thanh và giọng đọc"), HOURS("Ca bán hàng"), THEME("Giao diện"), LANGUAGE("Ngôn ngữ"),
    PRIVACY("Quyền riêng tư"), DATA("Dữ liệu"), HELP("Trợ giúp"), ABOUT("Thông tin phiên bản"),
}

@Composable
internal fun SettingsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    page: SettingsPage?,
    onPage: (SettingsPage?) -> Unit,
    onNavigateBanks: () -> Unit,
    onNavigateDiagnostics: () -> Unit,
    onNavigateSubscription: () -> Unit,
    onNavigateQr: () -> Unit,
    onNavigateAccount: () -> Unit,
    onNavigateMatch: () -> Unit,
    onNavigateShiftHistory: (String) -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateTransactions: () -> Unit,
) {
    val current = page
    BackHandler(enabled = current != null) { onPage(null) }
    if (current != null) {
        SettingsDetail(current, state, viewModel, { onPage(null) }, onNavigateDiagnostics, onNavigateAccount, onNavigateHome, onNavigateTransactions, onNavigateMatch, onNavigateShiftHistory)
        return
    }
    var terms by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PaymentAlertTopBar("Cài đặt") { PaIconButton(Icons.Outlined.Settings, "Chẩn đoán", onNavigateDiagnostics) }
        PaCard(padding = 0.dp) {
            SettingsItem(
                Icons.Outlined.AccountCircle,
                state.accountName ?: if (state.onboardingAccount) "Tài khoản Google" else "Chưa đăng nhập",
                state.accountEmail ?: state.planStatusLabel,
                onNavigateAccount,
            )
        }
        androidx.compose.material3.Surface(
            onClick = onNavigateSubscription, shape = MaterialTheme.shapes.large,
            color = Color(0xFF25594B), contentColor = Color.White,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PaIconTile(Icons.Outlined.AutoAwesome, PaTone.GOLD)
                Column(Modifier.weight(1f)) {
                    Text("PaymentAlert Plus", style = MaterialTheme.typography.titleMedium)
                    Text("Quyền sử dụng và trạng thái gói", style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
            }
        }
        SettingsSection("Công cụ của bạn") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionButton("Âm thanh", Icons.AutoMirrored.Outlined.VolumeUp, { onPage(SettingsPage.AUDIO) },
                        Modifier.weight(1f), "Mẫu câu và giọng đọc")
                    QuickActionButton("Ngân hàng", Icons.Outlined.AccountBalance, onNavigateBanks,
                        Modifier.weight(1f), "Quản lý nguồn", PaTone.BLUE)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionButton("Mã QR", Icons.Outlined.QrCode, onNavigateQr, Modifier.weight(1f), "Ảnh nhận tiền", PaTone.GOLD)
                    QuickActionButton("Ca bán hàng", Icons.Outlined.Schedule, { onPage(SettingsPage.HOURS) },
                        Modifier.weight(1f), "Ca và đối soát", PaTone.ROSE)
                }
            }
        }
        SettingsSection("Hỗ trợ") {
            PaCard(padding = 0.dp) {
                SettingsItem(Icons.Outlined.MonitorHeart, "Chẩn đoán hệ thống", "Kiểm tra kết nối và quyền", onNavigateDiagnostics)
                SettingsItem(Icons.AutoMirrored.Outlined.HelpOutline, "Trợ giúp và hỗ trợ", "Câu hỏi thường gặp") { onPage(SettingsPage.HELP) }
            }
        }
        SettingsSection("Ứng dụng") {
            SettingsItem(Icons.Outlined.DarkMode, SettingsPage.THEME.label) { onPage(SettingsPage.THEME) }
            SettingsItem(Icons.Outlined.Language, SettingsPage.LANGUAGE.label) { onPage(SettingsPage.LANGUAGE) }
            SettingsItem(Icons.Outlined.Security, SettingsPage.PRIVACY.label) { onPage(SettingsPage.PRIVACY) }
            SettingsItem(Icons.Outlined.Download, SettingsPage.DATA.label) { onPage(SettingsPage.DATA) }
        }
        SettingsSection("Thông tin") {
            SettingsItem(Icons.Outlined.Info, "Điều khoản") { terms = true }
            SettingsItem(Icons.Outlined.Info, SettingsPage.ABOUT.label) { onPage(SettingsPage.ABOUT) }
        }
    }
    if (terms) LegalDialog(LegalTopic.TERMS) { terms = false }
}

@Composable
private fun SettingsDetail(
    page: SettingsPage,
    state: MainUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onDiagnostics: () -> Unit,
    onAccount: () -> Unit,
    onHome: () -> Unit,
    onTransactions: () -> Unit,
    onMatch: () -> Unit,
    onShiftHistory: (String) -> Unit,
) {
    if (page == SettingsPage.AUDIO) {
        SpeechSettings(state, viewModel, onBack)
        return
    }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    var confirmExport by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaymentAlertTopBar(page.label, onBack)
        when (page) {
            SettingsPage.AUDIO -> Unit
            SettingsPage.HOURS -> {
                val session = state.latestSession
                val active = state.prefs.activeSessionId != null
                val transactions = if (session == null) emptyList() else state.transactions.forMerchantSession(session.sessionId)
                PaHero {
                    Text(when {
                        !active -> "Chưa mở ca"
                        state.prefs.announcementsPaused -> "Đang tạm dừng"
                        else -> "Ca đang hoạt động"
                    }, style = MaterialTheme.typography.titleMedium)
                    Text(CurrencyFormat.formatVnd(transactions.sumOf { it.amountVnd }, state.prefs.privacyModeEnabled),
                        style = MaterialTheme.typography.headlineLarge)
                    Text("${transactions.size} thông báo")
                    session?.let {
                        Text("Bắt đầu lúc ${CurrencyFormat.formatTimeVn(it.startedAtUtcMs)}")
                        Text(rememberShiftDuration(it), style = MaterialTheme.typography.titleSmall)
                        it.endedAtUtcMs?.let { end -> Text("Kết thúc lúc ${CurrencyFormat.formatTimeVn(end)}") }
                    }
                }
                if (!active) PrimaryButton("Bắt đầu ca", viewModel::startMerchantSession)
                else {
                    PrimaryButton(
                        if (state.prefs.announcementsPaused) "Tiếp tục đọc" else "Tạm dừng đọc",
                        { viewModel.togglePauseAnnouncements(!state.prefs.announcementsPaused) },
                    )
                    OutlinedButton(onClick = { confirmEnd = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Kết thúc ca")
                    }
                }
                SettingsSection("Đối soát") {
                    PaCard(padding = 0.dp) {
                        SettingsItem(Icons.Outlined.TrackChanges, "Kiểm tra số tiền", "Đối chiếu với thông báo tiền đến", onMatch)
                        session?.let { current ->
                            SettingsItem(Icons.AutoMirrored.Outlined.ReceiptLong, "Giao dịch của ca", "${transactions.size} thông báo") {
                                onShiftHistory(current.sessionId)
                            }
                        }
                    }
                }
                SettingsSection("Thông báo gần đây") {
                    PaCard(padding = 0.dp) {
                        if (transactions.isEmpty()) EmptyState("Ca này chưa có thông báo.")
                        transactions.take(4).forEach { TransactionListItem(it, state.bankName(it.bankId), state.prefs.privacyModeEnabled) }
                    }
                }
                TextButton(onClick = onHome) { Text("Đến Trang chủ") }
            }
            SettingsPage.THEME -> SettingSwitch(Icons.Outlined.DarkMode, "Giao diện tối", state.prefs.darkThemeEnabled, viewModel::setDarkTheme)
            SettingsPage.LANGUAGE -> Text("Tiếng Việt")
            SettingsPage.PRIVACY -> {
                Text(LegalTopic.PRIVACY.summary)
                SettingSwitch(Icons.Outlined.Security, "Ẩn số tiền", state.prefs.privacyModeEnabled, viewModel::setPrivacyMode)
                if (state.onboardingAccount) {
                    SettingSwitch(Icons.Outlined.Notifications, "Đồng ý đọc thông báo ngân hàng", state.notificationConsentGranted, viewModel::setNotificationConsent)
                } else {
                    SettingsItem(Icons.Outlined.AccountCircle, "Đăng nhập để lưu lựa chọn", onClick = onAccount)
                }
                SettingsItem(Icons.Outlined.Notifications, "Quyền truy cập thông báo",
                    if (state.notificationAccessGranted) "Đã cấp" else "Chưa cấp", viewModel::openNotificationAccessSettings)
            }
            SettingsPage.DATA -> {
                SettingsItem(Icons.AutoMirrored.Outlined.ReceiptLong, "Quản lý lịch sử", onClick = onTransactions)
                SettingsItem(Icons.Outlined.Download, "Xuất lịch sử CSV") { confirmExport = true }
                SettingsItem(Icons.Outlined.Delete, "Xóa dữ liệu giao dịch") { confirmClear = true }
            }
            SettingsPage.HELP -> {
                Text("Bạn cần hỗ trợ?", style = MaterialTheme.typography.headlineSmall)
                SettingsSection("Câu hỏi thường gặp") {
                    PaCard(padding = 0.dp) {
                        SettingsItem(Icons.Outlined.MonitorHeart, "Vì sao chưa đọc thông báo?", "Kiểm tra quyền và nguồn ngân hàng", onDiagnostics)
                        SettingsItem(Icons.AutoMirrored.Outlined.VolumeUp, "Không nghe được giọng Việt", "Mở cài đặt giọng đọc", viewModel::openTtsSettings)
                        SettingsItem(Icons.Outlined.AccountCircle, "Dùng thử và quyền sử dụng", onClick = onAccount)
                    }
                }
                val busy by viewModel.supportInProgress.collectAsState()
                var topic by rememberSaveable { mutableStateOf<SupportTopic?>(null) }
                SettingsSection("Gửi yêu cầu") {
                    PaCard {
                        PaNotice("Không gửi OTP, số tài khoản hoặc nội dung thông báo ngân hàng.", warning = true)
                        if (state.onboardingAccount) {
                            SupportTopic.entries.forEach { entry ->
                                androidx.compose.material3.FilterChip(
                                    selected = topic == entry, enabled = !busy, onClick = { topic = entry },
                                    label = { Text(entry.label) }, modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                            PrimaryButton(if (busy) "Đang gửi…" else "Gửi yêu cầu",
                                { topic?.let(viewModel::submitSupport) }, enabled = !busy && topic != null)
                        } else OutlinedButton(onClick = onAccount) { Text("Đăng nhập để gửi yêu cầu") }
                    }
                }
            }
            SettingsPage.ABOUT -> {
                PaymentAlertLogo()
                Text("PaymentAlert ${BuildConfig.VERSION_NAME}")
            }
        }
    }
    if (confirmExport) ConfirmHistoryExport({ confirmExport = false }, viewModel::shareCsvExport)
    if (confirmEnd) AlertDialog(
        onDismissRequest = { confirmEnd = false },
        title = { Text("Kết thúc ca bán hàng?") },
        text = { Text("Lịch sử thông báo của ca vẫn được lưu trên thiết bị.") },
        confirmButton = { TextButton(onClick = { confirmEnd = false; viewModel.endMerchantSession() }) { Text("Kết thúc ca") } },
        dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Hủy") } },
    )
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Xóa toàn bộ lịch sử giao dịch?") },
        text = { Text("Lịch sử PaymentAlert trên thiết bị này sẽ bị xóa.") },
        confirmButton = { TextButton(onClick = { confirmClear = false; viewModel.clearAllHistory() }) { Text("Xóa lịch sử") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Hủy") } },
    )
}

@Composable
internal fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title, Modifier.padding(bottom = 6.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
internal fun SettingsItem(icon: ImageVector, title: String, supporting: String? = null, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = supporting?.let { { Text(it) } },
        leadingContent = { SettingsIcon(icon) },
        trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
        modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
internal fun SettingsIcon(icon: ImageVector) {
    Icon(
        icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)).padding(8.dp),
    )
}

@Composable
internal fun SettingSwitch(icon: ImageVector, label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { SettingsIcon(icon) },
        trailingContent = { Switch(checked, onCheckedChange = null) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange),
    )
}
