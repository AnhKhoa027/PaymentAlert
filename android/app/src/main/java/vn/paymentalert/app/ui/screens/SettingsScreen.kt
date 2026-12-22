package vn.paymentalert.app.ui.screens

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
import androidx.compose.material.icons.outlined.HeadsetMic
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.BuildConfig
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel

private enum class SettingsPage(val label: String) {
    AUDIO("Âm thanh và giọng đọc"), HOURS("Giờ hoạt động"), THEME("Giao diện"), LANGUAGE("Ngôn ngữ"),
    PRIVACY("Quyền riêng tư"), DATA("Dữ liệu"), HELP("Hướng dẫn"), ABOUT("Thông tin phiên bản"),
}

@Composable
internal fun SettingsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    onNavigateBanks: () -> Unit,
    onNavigateDiagnostics: () -> Unit,
    onNavigateSubscription: () -> Unit,
    onNavigateQr: () -> Unit,
    onNavigateAccount: () -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateTransactions: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    val current = page
    BackHandler(enabled = current != null) { page = null }
    if (current != null) {
        SettingsDetail(current, state, viewModel, { page = null }, onNavigateDiagnostics, onNavigateAccount, onNavigateHome, onNavigateTransactions)
        return
    }
    var terms by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PaymentAlertTopBar("Cài đặt")
        SettingsItem(
            Icons.Outlined.AccountCircle, "Tài khoản",
            state.accountName ?: state.accountEmail ?: if (state.onboardingAccount) "Tài khoản Google" else "Chưa đăng nhập",
            onNavigateAccount,
        )
        TrialStatusCard(state, onNavigateSubscription)
        SettingsSection("Tiện ích") {
            SettingsItem(Icons.Outlined.AccountBalance, "Ngân hàng", onClick = onNavigateBanks)
            SettingsItem(Icons.Outlined.QrCode, "Mã QR nhận tiền", onClick = onNavigateQr)
            SettingsItem(Icons.AutoMirrored.Outlined.VolumeUp, SettingsPage.AUDIO.label) { page = SettingsPage.AUDIO }
            SettingsItem(Icons.Outlined.Schedule, SettingsPage.HOURS.label) { page = SettingsPage.HOURS }
        }
        SettingsSection("Ứng dụng") {
            SettingsItem(Icons.Outlined.DarkMode, SettingsPage.THEME.label) { page = SettingsPage.THEME }
            SettingsItem(Icons.Outlined.Language, SettingsPage.LANGUAGE.label) { page = SettingsPage.LANGUAGE }
            SettingsItem(Icons.Outlined.MonitorHeart, "Chẩn đoán", onClick = onNavigateDiagnostics)
            SettingsItem(Icons.Outlined.Security, SettingsPage.PRIVACY.label) { page = SettingsPage.PRIVACY }
            SettingsItem(Icons.Outlined.Download, SettingsPage.DATA.label) { page = SettingsPage.DATA }
        }
        SettingsSection("Hỗ trợ") {
            SettingsItem(Icons.AutoMirrored.Outlined.HelpOutline, SettingsPage.HELP.label) { page = SettingsPage.HELP }
            SettingsItem(Icons.Outlined.HeadsetMic, "Liên hệ hỗ trợ", onClick = onNavigateAccount)
            SettingsItem(Icons.Outlined.Info, "Điều khoản") { terms = true }
            SettingsItem(Icons.Outlined.Info, SettingsPage.ABOUT.label) { page = SettingsPage.ABOUT }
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
) {
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaymentAlertTopBar(page.label, onBack)
        when (page) {
            SettingsPage.AUDIO -> SpeechSettings(state, viewModel)
            SettingsPage.HOURS -> {
                val session = state.latestSession
                if (session == null) EmptyState("Chưa có ca bán trên thiết bị này.")
                else {
                    Text("Bắt đầu lúc ${CurrencyFormat.formatTimeVn(session.startedAtUtcMs)}")
                    session.endedAtUtcMs?.let { Text("Kết thúc lúc ${CurrencyFormat.formatTimeVn(it)}") }
                }
                if (state.prefs.activeSessionId == null) {
                    PrimaryButton("Bắt đầu ca", viewModel::startMerchantSession)
                } else {
                    PrimaryButton(
                        if (state.prefs.announcementsPaused) "Tiếp tục đọc" else "Tạm dừng đọc",
                        { viewModel.togglePauseAnnouncements(!state.prefs.announcementsPaused) },
                    )
                    OutlinedButton(onClick = viewModel::endMerchantSession) { Text("Kết thúc ca") }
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
                SettingsItem(Icons.Outlined.Download, "Xuất lịch sử CSV", onClick = viewModel::shareCsvExport)
                SettingsItem(Icons.Outlined.Delete, "Xóa dữ liệu giao dịch") { confirmClear = true }
            }
            SettingsPage.HELP -> {
                Text("Đăng nhập, chọn ngân hàng đã hỗ trợ và cấp quyền thông báo để nhận diện giao dịch. Bạn có thể đọc thử để kiểm tra loa.")
                SettingsItem(Icons.Outlined.MonitorHeart, "Mở chẩn đoán", onClick = onDiagnostics)
            }
            SettingsPage.ABOUT -> {
                PaymentAlertLogo()
                Text("PaymentAlert ${BuildConfig.VERSION_NAME}")
            }
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Xóa toàn bộ lịch sử giao dịch?") },
        text = { Text("Lịch sử PaymentAlert trên thiết bị này sẽ bị xóa.") },
        confirmButton = { TextButton(onClick = { confirmClear = false; viewModel.clearAllHistory() }) { Text("Xóa lịch sử") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Hủy") } },
    )
}

@Composable
private fun SpeechSettings(state: MainUiState, viewModel: MainViewModel) {
    var rate by remember(state.prefs.speechRate) { mutableFloatStateOf(state.prefs.speechRate) }
    var template by remember(state.prefs.announcementTemplate) { mutableStateOf(state.prefs.announcementTemplate) }
    SettingsItem(Icons.AutoMirrored.Outlined.VolumeUp, "Giọng đọc Android", onClick = viewModel::openTtsSettings)
    SettingsItem(Icons.Outlined.Bluetooth, "Loa Bluetooth", onClick = viewModel::openBluetoothSettings)
    Text("Tốc độ đọc", style = MaterialTheme.typography.titleMedium)
    Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.6f..1.8f,
        modifier = Modifier.semantics { contentDescription = "Tốc độ đọc" })
    OutlinedTextField(
        value = template, onValueChange = { template = it }, modifier = Modifier.fillMaxWidth(),
        label = { Text("Mẫu câu đọc") }, supportingText = { Text("Dùng {amount} và {bank} trong câu.") },
    )
    PrimaryButton("Lưu giọng đọc", { viewModel.updateSpeechSettings(rate, state.prefs.speechPitch, template) })
    TextButton(onClick = { viewModel.triggerSafeTestAnnouncement() }) { Text("Đọc thử") }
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
