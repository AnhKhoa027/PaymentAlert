package vn.paymentalert.app.ui.screens

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.paymentalert.app.BuildConfig
import vn.paymentalert.app.data.remote.SupportTopic
import vn.paymentalert.app.data.remote.signInActionLabel
import vn.paymentalert.app.service.TtsReadiness
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.DiagnosticStatus
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.bankAppInstalled
import vn.paymentalert.app.ui.bankSupportReading
import vn.paymentalert.app.ui.enabledVerifiedBankIds
import vn.paymentalert.app.ui.listenerStatus
import vn.paymentalert.app.ui.theme.LocalPaColors
import vn.paymentalert.app.ui.theme.PaHeroMuted
import vn.paymentalert.app.ui.theme.PaHeroText
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.model.OrderMatchResult
import vn.paymentalert.engine.model.ParserStatus

/**
 * P24 screen `consent` (2/5).
 */
@Composable
fun OnboardingScreen(
    onAcceptConsent: () -> Unit,
    onDeclineConsent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val hPad = screenHorizontalPadding()
    Column(modifier.fillMaxSize().background(colors.background)) {
        PaymentAlertTopBar("Quyền riêng tư")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PaSetupProgress(current = 2, total = 5)
            Text(
                "Nghe đúng thông báo",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground,
            )
            Text(
                "Cho phép Payment Alert nhận thông báo từ ứng dụng ngân hàng mà bạn chọn.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            PaSetupScene(Icons.Outlined.Notifications, "Bạn kiểm soát quyền")
            PaCard(padding = 0.dp) {
                PaListRow(
                    title = "Chỉ đọc sau khi đồng ý",
                    subtitle = "Giới hạn nguồn thông báo được hỗ trợ",
                    leading = { PaIconTile(Icons.Outlined.Shield) },
                )
                HorizontalDivider(color = colors.outlineVariant)
                PaListRow(
                    title = "Không đọc OTP để thông báo",
                    subtitle = "Loại bỏ nội dung không phải tiền đến",
                    leading = { PaIconTile(Icons.Outlined.Lock) },
                )
                HorizontalDivider(color = colors.outlineVariant)
                PaListRow(
                    title = "Dữ liệu lưu trên điện thoại",
                    subtitle = "Không gửi nội dung ngân hàng thô lên server",
                    leading = { PaIconTile(Icons.Outlined.PhoneAndroid) },
                )
            }
            PaNotice("Bạn có thể thu hồi quyền bất cứ lúc nào. Khi mất quyền, ứng dụng dừng đọc.")
        }
        HorizontalDivider(color = colors.outlineVariant)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PrimaryButton("Đồng ý và tiếp tục", onAcceptConsent, icon = Icons.AutoMirrored.Outlined.ArrowForward)
            TextButton(onClick = onDeclineConsent) {
                Text("Để sau", color = LocalPaColors.current.accentGreen, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * P24 screen `bank-manage`.
 */
@Composable
fun BanksScreen(state: MainUiState, viewModel: MainViewModel, onBack: () -> Unit) {
    val verified = state.banks.count { it.status == ParserStatus.VERIFIED }
    val colors = MaterialTheme.colorScheme
    val paColors = LocalPaColors.current
    val hPad = screenHorizontalPadding()

    Column(Modifier.fillMaxSize().background(colors.background)) {
        PaymentAlertTopBar("Ngân hàng", onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Ngân hàng của bạn",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground,
            )
            Text(
                "Chọn nguồn thông báo Payment Alert được phép đọc.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "$verified/${state.banks.size}",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = paColors.accentGreen,
                    )
                    Text("Nguồn đã xác minh", fontSize = 12.sp, color = colors.onSurfaceVariant)
                }
                PaIconButton(Icons.Outlined.Refresh, "Kiểm tra lại", { viewModel.refreshDiagnostics() })
            }
            PaFlatList {
                if (state.banks.isEmpty()) {
                    EmptyState("Chưa có nguồn ngân hàng.")
                }
                state.banks.forEachIndexed { index, bank ->
                    if (index > 0) HorizontalDivider(color = colors.outlineVariant)
                    val isVerified = bank.status == ParserStatus.VERIFIED
                    val desc = when (bank.status) {
                        ParserStatus.VERIFIED -> when (bank.bankId in state.deviceDiagnostics.installedVerifiedBankIds.orEmpty()) {
                            true -> "Đã xác minh · Đã cài"
                            false -> if (state.deviceDiagnostics.installedVerifiedBankIds == null) "Đã xác minh · Chưa kiểm tra"
                            else "Đã xác minh · Chưa cài"
                        }
                        else -> "Chưa xác minh nguồn"
                    }
                    val statusWord = when (bank.status) {
                        ParserStatus.VERIFIED -> "Đã xác minh"
                        ParserStatus.EXPERIMENTAL -> "Thử nghiệm"
                        ParserStatus.DISABLED -> "Chưa khả dụng"
                        ParserStatus.TEMPORARILY_UNSUPPORTED -> "Tạm ngừng"
                    }
                    val checked = bank.bankId in state.prefs.enabledBankIds
                    PaListRow(
                        title = bank.displayName,
                        subtitle = desc,
                        leading = { PaBankLogo(bank.bankId, 39.dp) },
                        trailing = {
                            if (isVerified) {
                                Switch(
                                    checked = checked,
                                    onCheckedChange = { viewModel.toggleBank(bank.bankId, it) },
                                    modifier = Modifier.semantics { contentDescription = bank.displayName },
                                )
                            } else {
                                Text(
                                    statusWord,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (bank.status == ParserStatus.EXPERIMENTAL) paColors.bankStateInk
                                    else colors.onSurfaceVariant,
                                )
                            }
                        },
                    )
                }
            }
            PaNotice("Chỉ nguồn đã xác minh được đọc thông báo. Logo dùng nhận diện, không phải chứng nhận tích hợp.")
        }
    }
}

@Composable
internal fun PaBankList(state: MainUiState, onToggle: (String, Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    PaCard(padding = 0.dp) {
        if (state.banks.isEmpty()) EmptyState("Chưa có nguồn ngân hàng.")
        state.banks.forEachIndexed { index, bank ->
            if (index > 0) HorizontalDivider(color = colors.outlineVariant)
            val verified = bank.status == ParserStatus.VERIFIED
            val label = when (bank.status) {
                ParserStatus.VERIFIED -> when (bank.bankId in state.deviceDiagnostics.installedVerifiedBankIds.orEmpty()) {
                    true -> "Đã xác minh · Đã cài"
                    false -> if (state.deviceDiagnostics.installedVerifiedBankIds == null) "Đã xác minh · Chưa kiểm tra"
                    else "Đã xác minh · Chưa cài"
                }
                ParserStatus.EXPERIMENTAL -> "Thử nghiệm"
                ParserStatus.DISABLED -> "Chưa khả dụng"
                ParserStatus.TEMPORARILY_UNSUPPORTED -> "Tạm ngừng"
            }
            val checked = bank.bankId in state.prefs.enabledBankIds
            PaListRow(
                title = bank.displayName,
                subtitle = if (verified) label else "Chưa xác minh tích hợp",
                leading = { PaBankLogo(bank.bankId, 39.dp) },
                trailing = {
                    if (verified) {
                        Switch(checked, { onToggle(bank.bankId, it) },
                            modifier = Modifier.semantics { contentDescription = bank.displayName })
                    } else {
                        PaBadge(
                            label = label,
                            tone = if (bank.status == ParserStatus.EXPERIMENTAL) PaBadgeTone.AMBER else PaBadgeTone.GRAY,
                        )
                    }
                },
            )
        }
    }
}

/**
 * P24 screen `match`.
 */
@Composable
fun OrderMatchScreen(viewModel: MainViewModel, masked: Boolean, onBack: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    var invalidAmount by rememberSaveable { mutableStateOf(false) }
    var result by remember { mutableStateOf<OrderMatchResult?>(null) }
    val colors = MaterialTheme.colorScheme
    val hPad = screenHorizontalPadding()

    Column(Modifier.fillMaxSize().background(colors.background)) {
        PaymentAlertTopBar("Đối soát", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Kiểm tra số tiền",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onBackground,
            )
            Text(
                "Tìm thông báo tiền đến khớp với số tiền đơn hàng trong 30 phút gần đây.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            PaCard {
                Text("Số tiền cần đối soát", fontSize = 12.sp, color = colors.onSurfaceVariant)
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        invalidAmount = false
                        result = null
                    },
                    placeholder = { Text("150000") },
                    suffix = { Text("đ", fontWeight = FontWeight.Bold) },
                    isError = invalidAmount,
                    supportingText = { if (invalidAmount) Text("Nhập số nguyên dương, ví dụ 150000.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    label = "Tìm thông báo",
                    icon = Icons.Outlined.Search,
                    onClick = {
                        val amount = CurrencyFormat.parseOrderAmount(input)
                        invalidAmount = amount == null
                        result = amount?.let { viewModel.matchOrderAmount(it) }
                    },
                )
            }

            when (val r = result) {
                is OrderMatchResult.Matched -> {
                    PaSectionHeader("Kết quả")
                    PaCard {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PaIconTile(Icons.Outlined.CheckCircle, size = 54.dp, cornerRadius = 13.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Tìm thấy 1 thông báo", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Khớp ${CurrencyFormat.formatVnd(r.transaction.amountVnd, masked)}", fontSize = 12.sp, color = colors.onSurfaceVariant)
                                PaBadge("Khớp số tiền")
                            }
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Ngân hàng", fontSize = 12.sp, color = colors.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                PaBankLogo(r.transaction.bankId, 28.dp)
                                Text(r.transaction.bankId.uppercase(), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Thời gian", fontSize = 12.sp, color = colors.onSurfaceVariant)
                            Text(CurrencyFormat.formatTimeVn(r.transaction.eventAtUtcMs), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
                is OrderMatchResult.MultipleMatches -> {
                    PaNotice("Phát hiện ${r.matches.size} thông báo cùng số tiền — vui lòng kiểm tra thủ công để tránh nhầm đơn.", warning = true)
                }
                is OrderMatchResult.DifferentAmount -> {
                    PaNotice("Chưa khớp đúng. Giao dịch gần nhất lệch ${CurrencyFormat.formatVnd(r.differenceVnd, masked)}.", warning = true)
                }
                OrderMatchResult.NoMatch -> {
                    PaCard {
                        EmptyState(
                            title = "Chưa tìm thấy thông báo khớp",
                            message = "Chưa phát hiện thông báo phù hợp trong 30 phút qua.",
                        )
                    }
                }
                null -> Unit
            }

            PaNotice(
                "Đối soát dựa trên thông báo. Kiểm tra ứng dụng ngân hàng khi cần xác nhận giao dịch.",
                warning = true,
            )
        }
    }
}

private enum class DiagnosticGroup(val label: String) {
    NOTIFICATIONS("Quyền thông báo"),
    SERVICE("Dịch vụ nhận diện"),
    VOICE("Giọng đọc"),
    ACCOUNT("Tài khoản và gói sử dụng"),
    BANK("Ngân hàng"),
    CONNECTION("Kết nối"),
}

/**
 * P24 screen `diagnostics`.
 */
@Composable
fun DiagnosticsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    backLabel: String = "Quay lại",
) {
    val signedIn = state.onboardingAccount
    val facts = state.deviceDiagnostics
    val bankInstalled = bankAppInstalled(state.enabledVerifiedBankIds, facts.installedVerifiedBankIds)
    val networkStatus = when (facts.online) {
        true -> DiagnosticStatus.READY
        false -> DiagnosticStatus.WARNING
        null -> DiagnosticStatus.UNKNOWN
    }
    val backendStatus = state.backendReading?.status ?: when {
        BuildConfig.API_BASE_URL.isBlank() -> DiagnosticStatus.NOT_CONFIGURED
        !signedIn -> DiagnosticStatus.NOT_APPLICABLE
        else -> DiagnosticStatus.UNKNOWN
    }
    val checks = diagnosticChecks(state, signedIn, networkStatus, backendStatus, bankInstalled)
    val sections = listOf(
        DiagnosticGroup.NOTIFICATIONS to Icons.Outlined.Notifications,
        DiagnosticGroup.SERVICE to Icons.Outlined.Shield,
        DiagnosticGroup.VOICE to Icons.AutoMirrored.Outlined.VolumeUp,
        DiagnosticGroup.ACCOUNT to Icons.Outlined.AccountCircle,
        DiagnosticGroup.BANK to Icons.Outlined.AccountBalance,
        DiagnosticGroup.CONNECTION to Icons.Outlined.Wifi,
    ).map { (group, icon) -> Triple(group, icon, checks.filter { it.group == group }) }
    var selectedGroup by rememberSaveable { mutableStateOf<DiagnosticGroup?>(null) }
    val attentionCount = checks.count { it.status.needsAttention || it.status == DiagnosticStatus.NOT_CONFIGURED }
    val readyCount = checks.count { it.status == DiagnosticStatus.READY }
    val progress = if (checks.isEmpty()) 0f else readyCount.toFloat() / checks.size
    val colors = MaterialTheme.colorScheme
    val paColors = LocalPaColors.current
    val hPad = screenHorizontalPadding()

    Column(Modifier.fillMaxSize().background(colors.background)) {
        PaymentAlertTopBar("Chẩn đoán", onBack.takeIf { backLabel == "Quay lại" })
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PaCard {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PaIconTile(
                        icon = if (attentionCount > 0) Icons.Outlined.Warning else Icons.Outlined.CheckCircle,
                        tone = if (attentionCount > 0) PaTone.GOLD else PaTone.GREEN,
                        size = 54.dp,
                        cornerRadius = 13.dp,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (attentionCount > 0) "Cần hoàn tất $attentionCount mục" else "Hệ thống sẵn sàng",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                        )
                        Text(
                            "Kiểm tra trước khi bắt đầu ca.",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                PaProgressBar(fraction = progress, fillColor = paColors.accentGreen)
            }

            PaSectionHeader("Kết quả kiểm tra")
            PaCard(padding = 0.dp) {
                sections.forEachIndexed { idx, (group, icon, items) ->
                    if (idx > 0) HorizontalDivider(color = colors.outlineVariant)
                    val summary = items.firstOrNull { it.status == DiagnosticStatus.ERROR }
                        ?: items.firstOrNull { it.status.needsAttention || it.status == DiagnosticStatus.NOT_CONFIGURED }
                        ?: items.first()
                    val tone = when (summary.status) {
                        DiagnosticStatus.READY -> PaBadgeTone.GREEN
                        DiagnosticStatus.WARNING, DiagnosticStatus.ERROR, DiagnosticStatus.BLOCKED,
                        DiagnosticStatus.NOT_CONFIGURED, DiagnosticStatus.NOT_VERIFIED -> PaBadgeTone.AMBER
                        else -> PaBadgeTone.GRAY
                    }
                    PaListRow(
                        title = group.label,
                        subtitle = summary.reason,
                        leading = { PaIconTile(icon) },
                        trailing = { PaBadge(summary.status.label, tone = tone) },
                        onClick = { selectedGroup = group },
                    )
                }
            }
            PaNotice("Ứng dụng sẽ không đọc thông báo nếu thiếu điều kiện bắt buộc.")
            TextButton(
                onClick = {
                    viewModel.shareDiagnosticSummary(
                        buildList {
                            add("Payment Alert ${BuildConfig.VERSION_NAME}")
                            add("Android API ${Build.VERSION.SDK_INT}")
                            checks.forEach { add("${it.title} · ${it.status.label}") }
                        }.joinToString("\n"),
                    )
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text("Chia sẻ chẩn đoán", color = paColors.accentGreen) }
        }
        HorizontalDivider(color = colors.outlineVariant)
        Box(Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 12.dp)) {
            if (backLabel != "Quay lại") {
                PrimaryButton(backLabel, onBack)
            } else {
                PrimaryButton("Kiểm tra lại", viewModel::checkBackend, icon = Icons.Outlined.Refresh)
            }
        }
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
                            TextButton(
                                onClick = { viewModel.triggerSafeTestAnnouncement() },
                                enabled = state.ttsStatus.vietnameseAvailable,
                            ) { Text("Đọc thử") }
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
    val bankSupport = bankSupportReading(state.banks.any { it.status == ParserStatus.VERIFIED }, banksEnabled)
    return listOf(
        DiagnosticCheck(
            DiagnosticGroup.NOTIFICATIONS, "Quyền truy cập thông báo", configured(access),
            if (access) "Android đã cấp quyền." else "Mở Cài đặt quyền thông báo của Android.",
        ),
        DiagnosticCheck(
            DiagnosticGroup.SERVICE, "Kết nối dịch vụ thông báo", listenerStatus(access, state.listenerConnected),
            when {
                !access -> "Dịch vụ cần quyền truy cập thông báo."
                state.listenerConnected -> "Dịch vụ đã kết nối."
                else -> "Quyền đã cấp, đang chờ Android kết nối dịch vụ."
            },
        ),
        DiagnosticCheck(
            DiagnosticGroup.NOTIFICATIONS, "Đồng ý đọc thông báo", configured(state.notificationConsentGranted),
            if (state.notificationConsentGranted) "Đã đồng ý." else "Xem và lựa chọn trong Cài đặt Payment Alert.",
        ),
        DiagnosticCheck(
            DiagnosticGroup.VOICE, "Công cụ giọng đọc",
            when (tts) {
                TtsReadiness.INITIALIZING -> DiagnosticStatus.CHECKING
                TtsReadiness.ENGINE_NOT_AVAILABLE -> DiagnosticStatus.NOT_CONFIGURED
                TtsReadiness.INITIALIZATION_FAILED -> DiagnosticStatus.ERROR
                else -> DiagnosticStatus.READY
            },
            if (state.ttsStatus.initialized) "Đã kết nối công cụ giọng đọc." else tts.messageVi,
        ),
        DiagnosticCheck(
            DiagnosticGroup.VOICE, "Giọng tiếng Việt",
            when (tts) {
                TtsReadiness.INITIALIZING -> DiagnosticStatus.CHECKING
                TtsReadiness.LANGUAGE_UNSUPPORTED, TtsReadiness.VOICE_DATA_MISSING -> DiagnosticStatus.WARNING
                TtsReadiness.READY, TtsReadiness.OFFLINE_VOICE_UNAVAILABLE -> DiagnosticStatus.READY
                else -> DiagnosticStatus.NOT_APPLICABLE
            },
            if (tts == TtsReadiness.OFFLINE_VOICE_UNAVAILABLE) "Công cụ hỗ trợ tiếng Việt." else tts.messageVi,
        ),
        DiagnosticCheck(
            DiagnosticGroup.VOICE, "Giọng tiếng Việt ngoại tuyến",
            when {
                tts == TtsReadiness.INITIALIZING -> DiagnosticStatus.CHECKING
                state.ttsStatus.vietnameseAvailable -> DiagnosticStatus.READY
                tts == TtsReadiness.OFFLINE_VOICE_UNAVAILABLE -> DiagnosticStatus.WARNING
                else -> DiagnosticStatus.NOT_APPLICABLE
            },
            tts.messageVi,
        ),
        DiagnosticCheck(
            DiagnosticGroup.VOICE, "Âm lượng phương tiện",
            if (state.mediaVolumePercent > 0) DiagnosticStatus.READY else DiagnosticStatus.WARNING,
            if (state.mediaVolumePercent > 0) "${state.mediaVolumePercent}%" else "Đang tắt tiếng. Hãy tăng âm lượng phương tiện.",
        ),
        DiagnosticCheck(
            DiagnosticGroup.VOICE, "Âm thanh Bluetooth",
            when (facts.bluetoothAudioAvailable) {
                true -> DiagnosticStatus.READY
                false -> DiagnosticStatus.NOT_APPLICABLE
                null -> DiagnosticStatus.UNKNOWN
            },
            when (facts.bluetoothAudioAvailable) {
                true -> "Có thiết bị đầu ra Bluetooth. Nghe thử để kiểm tra loa đang phát."
                false -> "Chưa có loa Bluetooth kết nối."
                null -> "Chưa kiểm tra thiết bị đầu ra."
            },
        ),
        DiagnosticCheck(
            DiagnosticGroup.ACCOUNT, "Tài khoản Google", configured(signedIn),
            if (signedIn) "Có phiên Google trên thiết bị." else "Đăng nhập để kiểm tra gói.",
        ),
        DiagnosticCheck(
            DiagnosticGroup.CONNECTION, "Internet", networkStatus,
            when (facts.online) {
                true -> "Android xác nhận có kết nối Internet."
                false -> "Kết nối chưa được xác nhận. Bạn vẫn có thể xem lịch sử trên máy."
                null -> "Chưa kiểm tra kết nối."
            },
        ),
        DiagnosticCheck(
            DiagnosticGroup.CONNECTION, "Máy chủ thuê bao", backendStatus,
            state.backendReading?.reason ?: when {
                backendStatus == DiagnosticStatus.NOT_CONFIGURED -> "Bản cài chưa có địa chỉ máy chủ."
                !signedIn -> "Đăng nhập để kiểm tra quyền từ máy chủ."
                else -> "Chọn Kiểm tra lại để xác minh kết nối máy chủ."
            },
        ),
        DiagnosticCheck(
            DiagnosticGroup.ACCOUNT, "Quyền thuê bao",
            if (signedIn && !state.entitlementActive) DiagnosticStatus.BLOCKED else configured(state.entitlementActive),
            state.entitlementStatusLabel,
        ),
        DiagnosticCheck(
            DiagnosticGroup.BANK, "Ngân hàng hỗ trợ", bankSupport.status, bankSupport.reason,
        ),
        DiagnosticCheck(
            DiagnosticGroup.BANK, "Ứng dụng ngân hàng",
            when (bankInstalled) {
                true -> DiagnosticStatus.READY
                false -> DiagnosticStatus.WARNING
                null -> if (banksEnabled) DiagnosticStatus.UNKNOWN else DiagnosticStatus.NOT_APPLICABLE
            },
            when (bankInstalled) {
                true -> "Đã tìm thấy ứng dụng ngân hàng đã bật và được xác minh."
                false -> "Kiểm tra ứng dụng tương ứng với ngân hàng đã bật."
                null -> if (banksEnabled) "Chưa kiểm tra ứng dụng ngân hàng." else "Cần bật ngân hàng được xác minh để kiểm tra."
            },
        ),
        DiagnosticCheck(
            DiagnosticGroup.SERVICE, "Hạn chế chạy nền",
            when (facts.backgroundRestricted) {
                true -> DiagnosticStatus.WARNING
                false -> DiagnosticStatus.READY
                null -> DiagnosticStatus.UNKNOWN
            },
            when (facts.backgroundRestricted) {
                true -> "Kiểm tra mục sử dụng pin của Payment Alert trong Cài đặt Android."
                false -> "Android không báo hạn chế chạy nền."
                null -> "Chưa xác định hạn chế chạy nền."
            },
        ),
    )
}

@Composable
private fun DiagnosticRow(title: String, status: DiagnosticStatus, reason: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (status == DiagnosticStatus.CHECKING) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
        } else {
            val (icon, color) = when (status) {
                DiagnosticStatus.READY -> Icons.Outlined.CheckCircle to LocalPaColors.current.accentGreen
                DiagnosticStatus.WARNING -> Icons.Outlined.Warning to MaterialTheme.colorScheme.tertiary
                DiagnosticStatus.ERROR, DiagnosticStatus.BLOCKED -> Icons.Outlined.Error to MaterialTheme.colorScheme.error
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

/**
 * P24 screens `account` and `plus`.
 */
@Composable
fun SubscriptionScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    accountOnly: Boolean = false,
    onPlan: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val signedIn by viewModel.signedIn.collectAsState()
    val signInBusy by viewModel.signInBusy.collectAsState()
    val deletionInProgress by viewModel.deletionInProgress.collectAsState()
    val supportInProgress by viewModel.supportInProgress.collectAsState()
    var confirmDeletion by rememberSaveable { mutableStateOf(false) }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var chooseSupportTopic by rememberSaveable { mutableStateOf(false) }
    var terms by rememberSaveable { mutableStateOf(false) }
    var privacy by rememberSaveable { mutableStateOf(false) }
    var paymentInfo by rememberSaveable { mutableStateOf(false) }

    val syncing = state.backendReading?.status == DiagnosticStatus.CHECKING
    val compactPlan = isCompactWidth() || LocalDensity.current.fontScale >= 1.3f
    val manageSubscription = state.entitlementState in setOf(
        EntitlementState.SUBSCRIPTION_ACTIVE, EntitlementState.SUBSCRIPTION_GRACE_PERIOD,
        EntitlementState.SUBSCRIPTION_PENDING, EntitlementState.SUBSCRIPTION_ON_HOLD,
        EntitlementState.SUBSCRIPTION_CANCELED,
    )
    val colors = MaterialTheme.colorScheme
    val paColors = LocalPaColors.current
    val hPad = screenHorizontalPadding()

    LaunchedEffect(accountOnly) {
        if (!accountOnly) viewModel.refreshBillingProducts()
    }

    Column(Modifier.fillMaxSize().background(colors.background)) {
        PaymentAlertTopBar(if (accountOnly) "Tài khoản" else "Gói của bạn", onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (accountOnly) {
                if (signedIn) {
                    PaCard {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PaAvatar(state.accountPhotoUrl, state.accountName, size = 56.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    state.accountName?.takeIf(String::isNotBlank) ?: "Tài khoản Google",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                )
                                state.accountEmail?.let {
                                    Text(it, fontSize = 12.sp, color = colors.onSurfaceVariant)
                                }
                                PaBadge("Google · Đã đăng nhập")
                            }
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Trạng thái đồng bộ", fontSize = 12.sp, color = colors.onSurfaceVariant)
                            PaBadge(
                                label = when {
                                    syncing -> "Đang đồng bộ"
                                    state.backendReading?.status == DiagnosticStatus.READY -> "Đã đồng bộ"
                                    else -> state.backendReading?.status?.label ?: "Chưa đồng bộ"
                                },
                                tone = if (state.backendReading?.status == DiagnosticStatus.READY) PaBadgeTone.GREEN else PaBadgeTone.AMBER,
                                dot = true,
                            )
                        }
                    }

                    PaHero {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(state.planStatusLabel, fontWeight = FontWeight.Bold, color = PaHeroText)
                            PaBadge(if (state.entitlementActive) "Đã xác minh" else "Chưa xác minh", tone = PaBadgeTone.HERO)
                        }
                        if (state.entitlementActive && state.entitlementDaysRemaining != null) {
                            Text(
                                buildAnnotatedString {
                                    withStyle(SpanStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)) {
                                        append("${state.entitlementDaysRemaining} ")
                                    }
                                    withStyle(SpanStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, color = PaHeroMuted)) {
                                        append("ngày còn lại")
                                    }
                                },
                                color = PaHeroText,
                            )
                        }
                        if (state.entitlementActive && state.entitlementState == EntitlementState.TRIAL_ACTIVE) {
                            state.prefs.entitlement.trialStartedAtUtcMs?.let {
                                Text("Bắt đầu ${CurrencyFormat.formatTimeVn(it)}", fontSize = 12.sp, color = PaHeroMuted)
                            }
                        }
                        state.currentPlanExpiry?.let { Text("Hết hạn $it", fontSize = 12.sp, color = PaHeroMuted) }
                        PaHeroButton(
                            label = "Xem gói sử dụng",
                            icon = Icons.AutoMirrored.Outlined.ArrowForward,
                            onClick = onPlan,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    PaSectionHeader("Quản lý tài khoản")
                    PaCard(padding = 0.dp) {
                        if (!syncing) {
                            PaListRow(
                                title = "Đồng bộ lại",
                                subtitle = state.backendReading?.reason ?: "Làm mới thông tin tài khoản",
                                leading = { PaIconTile(Icons.Outlined.Refresh) },
                                onClick = viewModel::syncEntitlementFromServer,
                            )
                            HorizontalDivider(color = colors.outlineVariant)
                        }
                        PaListRow(
                            title = "Quyền riêng tư",
                            subtitle = "Dữ liệu và quyền sử dụng",
                            leading = { PaIconTile(Icons.Outlined.Shield) },
                            onClick = { privacy = true },
                        )
                        if (!supportInProgress && !deletionInProgress) {
                            HorizontalDivider(color = colors.outlineVariant)
                            PaListRow(
                                title = "Trợ giúp",
                                subtitle = "Liên hệ hỗ trợ",
                                leading = { PaIconTile(Icons.AutoMirrored.Outlined.HelpOutline) },
                                onClick = { chooseSupportTopic = true },
                            )
                        }
                    }

                    PaSectionHeader("Phiên đăng nhập")
                    PaCard(padding = 0.dp) {
                        if (!supportInProgress && !deletionInProgress) {
                            PaListRow(
                                title = "Đăng xuất",
                                subtitle = "Dừng phiên đang sử dụng",
                                leading = { PaIconTile(Icons.AutoMirrored.Outlined.ExitToApp) },
                                onClick = { confirmSignOut = true },
                            )
                        }
                        if (activity != null && !deletionInProgress) {
                            HorizontalDivider(color = colors.outlineVariant)
                            PaListRow(
                                title = "Xóa tài khoản",
                                subtitle = "Yêu cầu xóa dữ liệu tài khoản",
                                leading = { PaIconTile(Icons.Outlined.Delete, PaTone.ROSE) },
                                onClick = { confirmDeletion = true },
                            )
                        } else if (deletionInProgress) {
                            Box(Modifier.padding(16.dp)) {
                                Text("Đang gửi yêu cầu xóa…", fontSize = 13.sp, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    PaCard {
                        Text("Bạn chưa đăng nhập", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Đăng nhập bằng tài khoản Google để xác minh gói sử dụng và đồng bộ trạng thái tài khoản.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        if (activity != null) {
                            PrimaryButton(
                                label = if (signInBusy) "Đang đăng nhập…" else signInActionLabel(context),
                                onClick = { viewModel.signIn(activity) },
                                enabled = !signInBusy,
                            )
                        }
                    }
                }
            } else {
                Text(
                    "Gói sử dụng",
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onBackground,
                )
                Text(
                    "Quản lý quyền sử dụng Payment Alert.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                PaTrialTicket {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Gói hiện tại", fontSize = 12.sp, color = colors.onSurfaceVariant)
                        PaBadge(
                            label = if (state.entitlementActive) "Đã xác minh" else state.entitlementStatusLabel,
                            tone = if (state.entitlementActive) PaBadgeTone.GREEN else PaBadgeTone.AMBER,
                            maxLines = if (compactPlan) 3 else 1,
                        )
                    }
                    Text(state.planStatusLabel, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    if (state.entitlementActive && state.entitlementDaysRemaining != null) {
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontSize = 48.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.5).sp, color = paColors.accentGreen)) {
                                    append("${state.entitlementDaysRemaining}")
                                }
                                withStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)) {
                                    append(" ngày còn lại")
                                }
                            },
                        )
                        PaProgressBar(
                            fraction = (state.entitlementDaysRemaining / 30f).coerceIn(0.15f, 1f),
                            fillColor = paColors.accentGreen,
                        )
                    }
                    if (state.entitlementState != EntitlementState.ENTITLEMENT_UNKNOWN) {
                        val entitlement = state.prefs.entitlement
                        val started = entitlement.trialStartedAtUtcMs ?: entitlement.subscriptionStartedAtUtcMs
                        started?.let { Text("Bắt đầu ${CurrencyFormat.formatTimeVn(it)}", fontSize = 12.sp, color = colors.onSurfaceVariant) }
                    }
                    state.currentPlanExpiry?.let {
                        Text("Có hiệu lực đến $it", fontSize = 12.sp, color = colors.onSurfaceVariant)
                    }
                }

                PaSectionHeader("Chọn gói")
                if (manageSubscription) {
                    PrimaryButton("Quản lý gói trên Google Play", viewModel::openPlaySubscriptions)
                } else {
                    val billingMessage = state.billingMessage
                    val loadingPrices = billingMessage == "Đang tải giá từ Google Play…" || billingMessage == "Đang kết nối Google Play…"
                    if (loadingPrices) {
                        PaCard {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text("Đang tải giá từ Google Play…", fontSize = 13.sp)
                            }
                        }
                    } else {
                        PaFlatList {
                            listOf("P1M" to "Gói tháng", "P1Y" to "Gói năm").forEachIndexed { idx, (period, label) ->
                                if (idx > 0) HorizontalDivider(color = colors.outlineVariant)
                                val product = state.billingProducts.firstOrNull { it.billingPeriod == period }
                                Column(Modifier.padding(vertical = 4.dp)) {
                                    PaListRow(
                                        title = label,
                                        subtitle = product?.formattedPrice ?: if (compactPlan) {
                                            "Chưa khả dụng · Chưa có giá từ Google Play"
                                        } else "Chưa có giá từ Google Play",
                                        leading = {
                                            PaIconTile(
                                                if (period == "P1M") Icons.Outlined.Wallet else Icons.Outlined.CalendarToday,
                                                transparent = true,
                                            )
                                        },
                                        trailing = {
                                            if (product == null && !compactPlan) PaBadge("Chưa khả dụng", tone = PaBadgeTone.GRAY)
                                        },
                                    )
                                    if (signedIn && activity != null && product != null) {
                                        Box(Modifier.padding(horizontal = 13.dp, vertical = 6.dp)) {
                                            PrimaryButton("Đăng ký $label", { viewModel.purchaseSubscription(activity, product) })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PaSectionHeader("Tính năng")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        "Thông báo bằng giọng Việt",
                        "Lịch sử và thống kê cục bộ",
                        "Mã QR và đối soát",
                    ).forEach { benefit ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, null, Modifier.size(19.dp), tint = paColors.accentGreen)
                            Text(benefit, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                        }
                    }
                }
                PaNotice("Quyền sử dụng và giá chỉ hiển thị khi được xác minh.")
                if (state.deviceDiagnostics.online == false) {
                    PaNotice("Bạn đang ngoại tuyến. Kết nối Internet để cập nhật hoặc khôi phục gói.")
                }
                state.billingMessage?.takeUnless {
                    it == "Đang tải giá từ Google Play…" || it == "Đang kết nối Google Play…"
                }?.let { PaNotice(it) }
                if (!signedIn && activity != null) {
                    PrimaryButton(
                        label = if (signInBusy) "Đang đăng nhập…" else signInActionLabel(context),
                        onClick = { viewModel.signIn(activity) },
                        enabled = !signInBusy,
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(onClick = viewModel::restorePurchases, enabled = signedIn) {
                        Text("Khôi phục giao dịch", color = paColors.accentGreen)
                    }
                    TextButton(onClick = { paymentInfo = true }) {
                        Text("Thông tin thanh toán", color = paColors.accentGreen)
                    }
                }
            }
        }
        if (!accountOnly) {
            HorizontalDivider(color = colors.outlineVariant)
            Box(Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 12.dp)) {
                PaSecondaryButton(
                    label = if (syncing) "Đang cập nhật…" else "Cập nhật trạng thái",
                    icon = Icons.Outlined.Refresh,
                    onClick = {
                        viewModel.syncEntitlementFromServer()
                        viewModel.refreshBillingProducts()
                    },
                    enabled = !syncing,
                )
            }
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
            confirmButton = { TextButton(onClick = { confirmSignOut = false; viewModel.signOut() }) { Text("Đăng xuất") } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Hủy") } },
        )
    }
    if (confirmDeletion && signedIn && activity != null) {
        AlertDialog(
            onDismissRequest = { confirmDeletion = false },
            title = { Text("Gửi yêu cầu xóa tài khoản?") },
            text = { Text("Xác thực lại bằng Google để gửi yêu cầu. Bạn có thể xóa lịch sử trên thiết bị trong mục Giao dịch.") },
            confirmButton = {
                TextButton(onClick = { confirmDeletion = false; viewModel.requestAccountDeletion(activity) }) {
                    Text("Xác thực và gửi")
                }
            },
            dismissButton = { TextButton(onClick = { confirmDeletion = false }) { Text("Hủy") } },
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
                            onClick = { chooseSupportTopic = false; viewModel.submitSupport(topic) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(topic.label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { chooseSupportTopic = false }) { Text("Hủy") } },
        )
    }
}
