package vn.paymentalert.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.paymentalert.app.BuildConfig
import vn.paymentalert.app.data.remote.SupportTopic
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.theme.LocalPaColors
import vn.paymentalert.app.ui.theme.PaHeroMuted
import vn.paymentalert.app.ui.theme.PaHeroText

internal enum class SettingsPage(val label: String) {
    AUDIO("Âm thanh và giọng đọc"),
    HOURS("Ca bán hàng"),
    THEME("Giao diện"),
    LANGUAGE("Ngôn ngữ"),
    PRIVACY("Quyền riêng tư"),
    DATA("Dữ liệu"),
    HELP("Trợ giúp"),
    ABOUT("Thông tin phiên bản"),
}

/**
 * P24 screen `settings` + preserved sub-pages (`audio`, `shift`, `support`, `theme`, `language`, `privacy`, `data`, `about`).
 */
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
        SettingsDetail(
            current, state, viewModel, { onPage(null) }, onNavigateDiagnostics,
            onNavigateAccount, onNavigateHome, onNavigateTransactions, onNavigateMatch,
            onNavigateShiftHistory, onNavigateSubscription,
        )
        return
    }
    var terms by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val paColors = LocalPaColors.current
    val hPad = screenHorizontalPadding()

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Cài đặt",
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
        )

        // Flat profile header row (48dp real Google or initials avatar)
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onNavigateAccount)
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PaAvatar(
                    photoUrl = state.accountPhotoUrl,
                    displayName = state.accountName,
                    size = 48.dp,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        state.accountName?.takeIf(String::isNotBlank)
                            ?: if (state.onboardingAccount) "Tài khoản Google" else "Chưa đăng nhập",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground,
                    )
                    Text(
                        state.accountEmail ?: state.planStatusLabel,
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
            }
            HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
        }

        // Warm gold plan link banner
        Surface(
            onClick = onNavigateSubscription,
            shape = RoundedCornerShape(13.dp),
            color = paColors.quickQrBg,
            border = BorderStroke(1.dp, paColors.quickQrBorder),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(37.dp)
                        .background(paColors.planSymbolBg, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(20.dp), tint = paColors.planSymbolInk)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Gói sử dụng", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = paColors.quickQrInk)
                    Text(
                        state.entitlementDaysRemaining?.let { "Dùng thử · Còn $it ngày" } ?: state.planStatusLabel,
                        fontSize = 12.sp,
                        color = paColors.quickQrSub,
                    )
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = paColors.quickQrInk)
            }
        }

        PaSectionHeader("Thiết lập bán hàng")
        PaFlatList {
            SettingsFlatRow(Icons.AutoMirrored.Outlined.VolumeUp, "Âm thanh và giọng đọc", "Mẫu câu, tốc độ đọc") {
                onPage(SettingsPage.AUDIO)
            }
            HorizontalDivider(color = colors.outlineVariant)
            SettingsFlatRow(Icons.Outlined.AccountBalance, "Ngân hàng", "Nguồn thông báo", onNavigateBanks)
            HorizontalDivider(color = colors.outlineVariant)
            SettingsFlatRow(Icons.Outlined.QrCode, "Mã QR nhận tiền", "Ảnh QR của bạn", onNavigateQr)
            HorizontalDivider(color = colors.outlineVariant)
            SettingsFlatRow(Icons.Outlined.Schedule, "Ca bán hàng", "Quản lý ca và đối soát") {
                onPage(SettingsPage.HOURS)
            }
        }

        PaSectionHeader("Hỗ trợ")
        PaFlatList {
            SettingsFlatRow(Icons.Outlined.Wifi, "Chẩn đoán hệ thống", "Kiểm tra kết nối và quyền", onNavigateDiagnostics)
            HorizontalDivider(color = colors.outlineVariant)
            SettingsFlatRow(Icons.AutoMirrored.Outlined.HelpOutline, "Trợ giúp", "Câu hỏi thường gặp") {
                onPage(SettingsPage.HELP)
            }
        }

        PaSectionHeader("Ứng dụng")
        PaFlatList {
            SettingsFlatRow(Icons.Outlined.DarkMode, SettingsPage.THEME.label,
                if (state.prefs.darkThemeEnabled) "Đang bật giao diện tối" else "Giao diện sáng") {
                onPage(SettingsPage.THEME)
            }
            HorizontalDivider(color = colors.outlineVariant)
            SettingsFlatRow(Icons.Outlined.Language, SettingsPage.LANGUAGE.label, "Tiếng Việt") {
                onPage(SettingsPage.LANGUAGE)
            }
            HorizontalDivider(color = colors.outlineVariant)
            SettingsFlatRow(Icons.Outlined.Security, SettingsPage.PRIVACY.label, "Dữ liệu và quyền sử dụng") {
                onPage(SettingsPage.PRIVACY)
            }
            HorizontalDivider(color = colors.outlineVariant)
            SettingsFlatRow(Icons.Outlined.Download, SettingsPage.DATA.label, "Xuất hoặc xóa lịch sử") {
                onPage(SettingsPage.DATA)
            }
        }

        PaSectionHeader("Thông tin")
        PaFlatList {
            SettingsFlatRow(Icons.Outlined.Info, "Điều khoản", null) { terms = true }
            HorizontalDivider(color = colors.outlineVariant)
            SettingsFlatRow(Icons.Outlined.Info, SettingsPage.ABOUT.label, "Phiên bản ${BuildConfig.VERSION_NAME}") {
                onPage(SettingsPage.ABOUT)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
    if (terms) LegalDialog(LegalTopic.TERMS) { terms = false }
}

@Composable
private fun SettingsFlatRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    PaListRow(
        title = title,
        subtitle = subtitle,
        leading = { PaIconTile(icon, transparent = true) },
        onClick = onClick,
    )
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
    onSubscription: () -> Unit,
) {
    if (page == SettingsPage.AUDIO) {
        SpeechSettings(state, viewModel, onBack)
        return
    }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    var confirmExport by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val hPad = screenHorizontalPadding()

    Column(Modifier.fillMaxSize().background(colors.background)) {
        PaymentAlertTopBar(page.label, onBack)
        when (page) {
            SettingsPage.AUDIO -> Unit
            SettingsPage.HOURS -> {
                val session = state.latestSession
                val active = session != null && session.endedAtUtcMs == null
                val transactions = if (session == null) emptyList() else state.transactions.forMerchantSession(session.sessionId)
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = hPad, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PaHero {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(if (active) "Ca đang mở" else "Ca bán hàng", fontWeight = FontWeight.Bold, color = PaHeroText)
                            PaBadge(
                                label = when {
                                    !active -> "Chưa mở"
                                    state.prefs.announcementsPaused -> "Tạm dừng"
                                    else -> "Đang hoạt động"
                                },
                                tone = PaBadgeTone.HERO,
                                dot = active && !state.prefs.announcementsPaused,
                            )
                        }
                        Text(
                            CurrencyFormat.formatVnd(transactions.sumOf { it.amountVnd }, state.prefs.privacyModeEnabled),
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-1.1).sp,
                            color = PaHeroText,
                        )
                        Text("${transactions.size} thông báo", fontSize = 12.sp, color = PaHeroMuted)
                        PaDashedDivider()
                        session?.let {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Bắt đầu ${CurrencyFormat.formatTimeVn(it.startedAtUtcMs)}", fontSize = 12.sp, color = PaHeroMuted)
                                Text(rememberShiftDuration(it), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PaHeroText)
                            }
                            it.endedAtUtcMs?.let { end ->
                                Text("Kết thúc ${CurrencyFormat.formatTimeVn(end)}", fontSize = 12.sp, color = PaHeroMuted)
                            }
                        } ?: Text("Bắt đầu ca để theo dõi doanh thu theo phiên.", fontSize = 12.sp, color = PaHeroMuted)
                    }
                    if (!active) {
                        PrimaryButton("Bắt đầu ca", viewModel::startMerchantSession, icon = Icons.Outlined.PlayArrow)
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PaSecondaryButton(
                                label = if (state.prefs.announcementsPaused) "Tiếp tục" else "Tạm dừng",
                                icon = if (state.prefs.announcementsPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                onClick = { viewModel.togglePauseAnnouncements(!state.prefs.announcementsPaused) },
                                modifier = Modifier.weight(1f),
                            )
                            PaSecondaryButton(
                                label = "Kết thúc ca",
                                icon = Icons.Outlined.Check,
                                onClick = { confirmEnd = true },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    PaSectionHeader("Đối soát")
                    PaCard(padding = 0.dp) {
                        PaListRow(
                            title = "Kiểm tra số tiền",
                            subtitle = "Đối chiếu thông báo với đơn hàng",
                            leading = { PaIconTile(Icons.Outlined.TrackChanges) },
                            onClick = onMatch,
                        )
                        session?.let { current ->
                            HorizontalDivider(color = colors.outlineVariant)
                            PaListRow(
                                title = "Giao dịch của ca",
                                subtitle = "${transactions.size} thông báo",
                                leading = { PaIconTile(Icons.AutoMirrored.Outlined.ReceiptLong) },
                                onClick = { onShiftHistory(current.sessionId) },
                            )
                        }
                    }
                    PaSectionHeader("Thông báo gần đây")
                    if (transactions.isEmpty()) {
                        PaCard { EmptyState("Ca này chưa có thông báo.") }
                    } else {
                        PaCard(padding = 0.dp) {
                            transactions.take(4).forEachIndexed { idx, tx ->
                                if (idx > 0) HorizontalDivider(color = colors.outlineVariant)
                                TransactionListItem(
                                    tx, state.bankName(tx.bankId), state.prefs.privacyModeEnabled,
                                    modifier = Modifier.padding(horizontal = 9.dp),
                                )
                            }
                        }
                    }
                    TextButton(onClick = onHome, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Đến Trang chủ", color = LocalPaColors.current.accentGreen)
                    }
                }
            }
            SettingsPage.HELP -> {
                val busy by viewModel.supportInProgress.collectAsState()
                var topic by rememberSaveable { mutableStateOf<SupportTopic?>(SupportTopic.entries.firstOrNull()) }
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = hPad, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Bạn cần hỗ trợ?", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
                    Text(
                        "Tìm câu trả lời hoặc gửi yêu cầu theo chủ đề cho đội ngũ hỗ trợ.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    PaSectionHeader("Câu hỏi thường gặp")
                    PaCard(padding = 0.dp) {
                        PaListRow(
                            title = "Vì sao chưa đọc thông báo?",
                            subtitle = "Kiểm tra quyền và nguồn ngân hàng",
                            leading = { PaIconTile(Icons.AutoMirrored.Outlined.HelpOutline) },
                            onClick = onDiagnostics,
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        PaListRow(
                            title = "Không nghe được giọng Việt",
                            subtitle = "Kiểm tra cấu hình âm thanh",
                            leading = { PaIconTile(Icons.AutoMirrored.Outlined.VolumeUp) },
                            onClick = viewModel::openTtsSettings,
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        PaListRow(
                            title = "Dùng thử và quyền sử dụng",
                            subtitle = "Trạng thái gói hiện tại",
                            leading = { PaIconTile(Icons.Outlined.AutoAwesome, PaTone.GOLD) },
                            onClick = onSubscription,
                        )
                    }
                    PaSectionHeader("Gửi yêu cầu")
                    PaCard {
                        Text("Chủ đề hỗ trợ", fontSize = 12.sp, color = colors.onSurfaceVariant)
                        if (state.onboardingAccount) {
                            SupportTopic.entries.forEach { entry ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clickable(enabled = !busy, role = Role.RadioButton) { topic = entry }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    RadioButton(selected = topic == entry, onClick = null, enabled = !busy)
                                    Text(entry.label, fontSize = 14.sp, color = colors.onSurface)
                                }
                            }
                            Text(
                                "Ứng dụng chỉ gửi chủ đề và phiên bản, không thu thập nội dung giao dịch.",
                                fontSize = 12.sp,
                                color = colors.onSurfaceVariant,
                            )
                        } else {
                            PaSecondaryButton("Đăng nhập để gửi yêu cầu", onAccount)
                        }
                        PaNotice(
                            "Không gửi OTP, số tài khoản, nội dung thông báo ngân hàng hoặc dữ liệu cá nhân nhạy cảm.",
                            warning = true,
                        )
                    }
                }
                if (state.onboardingAccount) {
                    HorizontalDivider(color = colors.outlineVariant)
                    Box(Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 12.dp)) {
                        PrimaryButton(
                            label = if (busy) "Đang gửi…" else "Gửi yêu cầu",
                            icon = Icons.Outlined.MailOutline,
                            onClick = { topic?.let(viewModel::submitSupport) },
                            enabled = !busy && topic != null,
                        )
                    }
                }
            }
            else -> {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = hPad, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (page) {
                        SettingsPage.THEME -> {
                            PaCard(padding = 0.dp) {
                                SettingSwitch(Icons.Outlined.DarkMode, "Giao diện tối", state.prefs.darkThemeEnabled, viewModel::setDarkTheme)
                            }
                        }
                        SettingsPage.LANGUAGE -> {
                            PaCard {
                                Text("Tiếng Việt", style = MaterialTheme.typography.titleMedium)
                                Text("Ngôn ngữ giao diện và giọng đọc hiện dùng Tiếng Việt.", fontSize = 13.sp, color = colors.onSurfaceVariant)
                            }
                        }
                        SettingsPage.PRIVACY -> {
                            PaNotice(LegalTopic.PRIVACY.summary)
                            PaCard(padding = 0.dp) {
                                SettingSwitch(Icons.Outlined.Security, "Ẩn số tiền", state.prefs.privacyModeEnabled, viewModel::setPrivacyMode)
                                HorizontalDivider(color = colors.outlineVariant)
                                if (state.onboardingAccount) {
                                    SettingSwitch(Icons.Outlined.Notifications, "Đồng ý đọc thông báo ngân hàng", state.notificationConsentGranted, viewModel::setNotificationConsent)
                                } else {
                                    SettingsItem(Icons.Outlined.AccountCircle, "Đăng nhập để lưu lựa chọn", onClick = onAccount)
                                }
                                HorizontalDivider(color = colors.outlineVariant)
                                SettingsItem(
                                    Icons.Outlined.Notifications,
                                    "Quyền truy cập thông báo",
                                    if (state.notificationAccessGranted) "Đã cấp" else "Chưa cấp",
                                    viewModel::openNotificationAccessSettings,
                                )
                            }
                        }
                        SettingsPage.DATA -> {
                            PaCard(padding = 0.dp) {
                                SettingsItem(Icons.AutoMirrored.Outlined.ReceiptLong, "Quản lý lịch sử", onClick = onTransactions)
                                HorizontalDivider(color = colors.outlineVariant)
                                SettingsItem(Icons.Outlined.Download, "Xuất lịch sử CSV") { confirmExport = true }
                                HorizontalDivider(color = colors.outlineVariant)
                                SettingsItem(Icons.Outlined.Delete, "Xóa dữ liệu giao dịch") { confirmClear = true }
                            }
                        }
                        SettingsPage.ABOUT -> {
                            PaCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    PaymentAlertLogo(size = 48.dp)
                                    Column {
                                        Text("Payment Alert", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                        Text("Phiên bản ${BuildConfig.VERSION_NAME}", fontSize = 13.sp, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        SettingsPage.AUDIO, SettingsPage.HOURS, SettingsPage.HELP -> Unit
                    }
                }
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
        text = { Text("Lịch sử của tài khoản đang đăng nhập sẽ bị xóa khỏi thiết bị.") },
        confirmButton = { TextButton(onClick = { confirmClear = false; viewModel.clearAllHistory() }) { Text("Xóa lịch sử") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Hủy") } },
    )
}

@Composable
internal fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PaSectionHeader(title)
        content()
    }
}

@Composable
internal fun SettingsItem(
    icon: ImageVector,
    title: String,
    supporting: String? = null,
    onClick: () -> Unit,
) {
    PaListRow(
        title = title,
        subtitle = supporting,
        leading = { PaIconTile(icon) },
        onClick = onClick,
    )
}

@Composable
internal fun SettingsIcon(icon: ImageVector) {
    PaIconTile(icon, size = 38.dp)
}

@Composable
internal fun SettingSwitch(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaIconTile(icon)
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
        Switch(checked = checked, onCheckedChange = null)
    }
}
