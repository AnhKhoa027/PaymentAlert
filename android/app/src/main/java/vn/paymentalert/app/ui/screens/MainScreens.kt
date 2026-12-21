package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.data.remote.SupportTopic
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.DiagnosticStatus
import vn.paymentalert.app.ui.bankAppInstalled
import vn.paymentalert.app.ui.enabledVerifiedBankIds
import vn.paymentalert.app.ui.listenerStatus
import vn.paymentalert.app.service.TtsReadiness
import vn.paymentalert.app.ui.theme.WarningAmber
import vn.paymentalert.engine.model.OrderMatchResult
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.model.ParserStatus
import vn.paymentalert.engine.model.RecordedTransaction
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun OnboardingScreen(
    onAcceptConsent: () -> Unit,
    onDeclineConsent: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PaymentAlertLogo()
        Text(
            text = "PaymentAlert",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Nghe tiền đến – An tâm bán hàng.",
            style = MaterialTheme.typography.titleMedium,
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Cách hoạt động & Quyền riêng tư", fontWeight = FontWeight.SemiBold)
                Text("• Chỉ đọc thông báo từ các ngân hàng bạn chủ động bật sau khi xác minh.")
                Text("• Toàn bộ phân tích và lịch sử giao dịch lưu cục bộ trên điện thoại của bạn.")
                Text("• Không yêu cầu tên đăng nhập, mật khẩu, PIN hay OTP ngân hàng.")
                Text("• Không gửi nội dung thông báo ngân hàng thô lên máy chủ hay dịch vụ AI.")
                Text("• Lưu ý: Ứng dụng không phải ngân hàng và không xác nhận quyết toán chính thức.")
            }
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Dùng thử 7 ngày", fontWeight = FontWeight.SemiBold)
                Text("Chỉ bắt đầu khi bạn chủ động kích hoạt sau khi đăng nhập. Mọi giao dịch trả phí cần xác nhận trên Google Play.")
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onAcceptConsent,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text("Tôi đồng ý & Tiếp tục", textAlign = TextAlign.Center)
        }
        OutlinedButton(
            onClick = onDeclineConsent,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text("Chưa cấp quyền, vào xem trước", textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun HomeScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    onNavigateDiagnostics: () -> Unit,
    onNavigateBanks: () -> Unit,
    onNavigateOrderMatch: () -> Unit,
    onNavigateSubscription: () -> Unit,
) {
    val masked = state.prefs.privacyModeEnabled
    val sessionActive = state.prefs.activeSessionId != null
    val bankInstalled = bankAppInstalled(state.enabledVerifiedBankIds, state.deviceDiagnostics.installedVerifiedBankIds)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "PaymentAlert",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Nghe tiền đến – An tâm bán hàng.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Tổng tiền ghi nhận từ thông báo",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        CurrencyFormat.formatVnd(state.stats.today.totalAmountVnd, masked),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "Hôm nay: ${state.stats.today.transactionCount} giao dịch đã nhận diện",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Phụ thuộc vào thông báo ngân hàng nhận được trên máy (không phải số dư ngân hàng chính thức).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Trạng thái hệ thống", fontWeight = FontWeight.SemiBold)
                    StatusRow("Quyền nghe thông báo", state.notificationAccessGranted, if (state.notificationAccessGranted) "Đã cấp" else "Chưa cấp")
                    StatusRow("Đồng ý quyền riêng tư", state.notificationConsentGranted, if (state.notificationConsentGranted) "Đã đồng ý" else "Chưa đồng ý")
                    StatusRow("Dịch vụ lắng nghe", state.listenerConnected, if (state.listenerConnected) "Đang kết nối" else "Chưa kết nối")
                    StatusRow("Giọng đọc tiếng Việt", state.ttsStatus.vietnameseAvailable, if (state.ttsStatus.vietnameseAvailable) "Sẵn sàng" else (state.ttsStatus.lastError ?: "Chưa sẵn sàng"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onNavigateDiagnostics, modifier = Modifier.weight(1f)) {
                            Text("Chẩn đoán")
                        }
                        OutlinedButton(onClick = onNavigateBanks, modifier = Modifier.weight(1f)) {
                            Text("Ngân hàng (${state.prefs.enabledBankIds.size})")
                        }
                    }
                }
            }
        }

        item {
            ProCard(state, onNavigateSubscription)
        }

        item {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Chế độ bán hàng", fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            !sessionActive -> "Chưa bắt đầu phiên bán hàng."
                            state.prefs.announcementsPaused -> "Đang tạm dừng đọc loa (vẫn ghi khi đủ quyền)."
                            !state.entitlementActive || !state.notificationAccessGranted || !state.listenerConnected ||
                                !state.notificationConsentGranted || !state.ttsStatus.vietnameseAvailable || bankInstalled != true ->
                                "Ca đang mở. Xem chẩn đoán để hoàn tất thiết lập đọc tự động."
                            else -> "Đang sẵn sàng đọc thông báo tiền đến."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!sessionActive) {
                            Button(onClick = { viewModel.startMerchantSession() }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.padding(2.dp))
                                Text("Bắt đầu bán")
                            }
                        } else {
                            Button(
                                onClick = { viewModel.togglePauseAnnouncements(!state.prefs.announcementsPaused) },
                            ) {
                                Icon(
                                    if (state.prefs.announcementsPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = null,
                                )
                                Text(if (state.prefs.announcementsPaused) " Tiếp tục đọc" else " Tạm dừng")
                            }
                            OutlinedButton(onClick = { viewModel.endMerchantSession() }) {
                                Icon(Icons.Default.Stop, contentDescription = null)
                                Text(" Kết thúc")
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { viewModel.triggerSafeTestAnnouncement(150_000L) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                    Text(" Đọc thử")
                }
                OutlinedButton(
                    onClick = onNavigateOrderMatch,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Đối soát đơn")
                }
            }
        }

        item {
            Text(
                "Giao dịch gần đây",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (state.transactions.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Chưa có giao dịch nào được ghi nhận trên thiết bị. Nhấn \"Đọc thử\" để kiểm tra loa (mẫu thử không lưu vào lịch sử).",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        } else {
            items(state.transactions.take(5), key = { it.id }) { tx ->
                TransactionRow(tx = tx, masked = masked, onDelete = null)
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
                imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (ok) MaterialTheme.colorScheme.primary else WarningAmber,
            )
            Text(value, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TransactionRow(
    tx: RecordedTransaction,
    masked: Boolean,
    onDelete: (() -> Unit)?,
) {
    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(
                    CurrencyFormat.formatVnd(tx.amountVnd, masked),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text("${tx.bankId.uppercase()} • ${CurrencyFormat.formatTimeVn(tx.eventAtUtcMs)}", style = MaterialTheme.typography.bodySmall)
                if (!tx.transactionReference.isNullOrBlank()) {
                    Text("Mã GD: ${tx.transactionReference}", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Xóa giao dịch")
                }
            }
        }
    }
}

@Composable
fun TransactionsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
) {
    var query by remember { mutableStateOf("") }
    var selectedBank by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    val filtered = remember(state.transactions, query, selectedBank) {
        state.transactions.filter { tx ->
            val bankOk = selectedBank == null || tx.bankId == selectedBank
            val q = query.trim().lowercase()
            val queryOk = q.isEmpty() ||
                tx.bankId.lowercase().contains(q) ||
                tx.amountVnd.toString().contains(q) ||
                tx.transactionReference.orEmpty().lowercase().contains(q)
            bankOk && queryOk
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Giao dịch", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row {
                IconButton(onClick = { viewModel.shareCsvExport() }) {
                    Icon(Icons.Default.Share, contentDescription = "Xuất CSV")
                }
                IconButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Default.Delete, contentDescription = "Xóa toàn bộ lịch sử")
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Tìm theo số tiền, ngân hàng, mã GD") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(selected = selectedBank == null, onClick = { selectedBank = null }, label = { Text("Tất cả") })
            state.banks.forEach { bank ->
                FilterChip(
                    selected = selectedBank == bank.bankId,
                    onClick = { selectedBank = if (selectedBank == bank.bankId) null else bank.bankId },
                    label = { Text(bank.shortName) },
                )
            }
        }

        if (filtered.isEmpty()) {
            Text("Không có giao dịch phù hợp.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 16.dp))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.id }) { tx ->
                    TransactionRow(
                        tx = tx,
                        masked = state.prefs.privacyModeEnabled,
                        onDelete = { viewModel.deleteTransaction(tx.id) },
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Xóa toàn bộ lịch sử?") },
            text = { Text("Thao tác này chỉ xóa dữ liệu cục bộ trên thiết bị và không thể hoàn tác.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    viewModel.clearAllHistory()
                }) { Text("Xóa") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Hủy") }
            },
        )
    }
}

@Composable
fun StatisticsScreen(state: MainUiState) {
    val masked = state.prefs.privacyModeEnabled
    val s = state.stats
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Thống kê (giờ Việt Nam)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Chỉ tính từ các thông báo chuyển khoản đến được nhận diện cục bộ.", style = MaterialTheme.typography.bodySmall)

        StatCard("Hôm nay", s.today.totalAmountVnd, s.today.transactionCount, s.today.averageAmountVnd, masked)
        StatCard("Hôm qua", s.yesterday.totalAmountVnd, s.yesterday.transactionCount, s.yesterday.averageAmountVnd, masked)
        StatCard("7 ngày gần đây", s.last7Days.totalAmountVnd, s.last7Days.transactionCount, s.last7Days.averageAmountVnd, masked)
        StatCard("30 ngày gần đây", s.last30Days.totalAmountVnd, s.last30Days.transactionCount, s.last30Days.averageAmountVnd, masked)

        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Phân bổ theo ngân hàng", fontWeight = FontWeight.SemiBold)
                if (s.byBank.isEmpty()) {
                    Text("Chưa có dữ liệu.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    s.byBank.forEach { b ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${b.bankId.uppercase()} (${b.transactionCount})")
                            Text(CurrencyFormat.formatVnd(b.totalAmountVnd, masked), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(title: String, total: Long, count: Int, avg: Long, masked: Boolean) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(CurrencyFormat.formatVnd(total, masked), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("$count giao dịch • Trung bình ${CurrencyFormat.formatVnd(avg, masked)}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun BanksScreen(state: MainUiState, viewModel: MainViewModel, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ngân hàng hỗ trợ", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Tất cả bộ phân tích mặc định đang ở trạng thái THỬ NGHIỆM (EXPERIMENTAL) cho đến khi xác minh mẫu thông báo ẩn danh và chữ ký ứng dụng chính thức.", style = MaterialTheme.typography.bodySmall)
        state.banks.forEach { bank ->
            val enabled = state.prefs.enabledBankIds.contains(bank.bankId)
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(bank.displayName, fontWeight = FontWeight.SemiBold)
                        Text(
                            when (bank.status) {
                                ParserStatus.VERIFIED -> "Đã xác minh (${bank.parserVersion})"
                                ParserStatus.EXPERIMENTAL -> "Thử nghiệm (${bank.parserVersion}) — chưa bật nhận giao dịch thật"
                                ParserStatus.TEMPORARILY_UNSUPPORTED -> "Tạm ngừng hỗ trợ"
                                ParserStatus.DISABLED -> "Đã tắt"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { viewModel.toggleBank(bank.bankId, it) },
                        modifier = Modifier.semantics { contentDescription = bank.displayName },
                    )
                }
            }
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Quay lại") }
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
        Text("Đối soát số tiền đơn hàng", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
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
            is OrderMatchResult.Matched -> Text("Phát hiện 1 thông báo trùng khớp số tiền: ${CurrencyFormat.formatVnd(r.transaction.amountVnd, masked)} (${r.transaction.bankId.uppercase()}).")
            is OrderMatchResult.MultipleMatches -> Text("Phát hiện ${r.matches.size} thông báo cùng số tiền — vui lòng kiểm tra thủ công để tránh nhầm đơn.")
            is OrderMatchResult.DifferentAmount -> Text("Chưa khớp đúng. Giao dịch gần nhất lệch ${CurrencyFormat.formatVnd(r.differenceVnd, masked)}.")
            OrderMatchResult.NoMatch -> Text("Chưa phát hiện thông báo phù hợp trong 30 phút qua.")
            null -> Unit
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Quay lại") }
    }
}

@Composable
fun DiagnosticsScreen(state: MainUiState, viewModel: MainViewModel, onBack: () -> Unit, backLabel: String = "Quay lại") {
    val signedIn = state.onboardingAccount
    var helpVisible by rememberSaveable { mutableStateOf(false) }
    val access = state.notificationAccessGranted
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
    val needsAttention = checks.filter { it.status.needsAttention || it.setupRequired }
    val applicableCount = checks.count { it.status != DiagnosticStatus.NOT_APPLICABLE }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Chẩn đoán hệ thống", modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            IconButton(onClick = viewModel::checkBackend) {
                Icon(Icons.Default.Refresh, contentDescription = "Kiểm tra lại")
            }
        }
        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${checks.count { it.status == DiagnosticStatus.READY }}/$applicableCount mục sẵn sàng", style = MaterialTheme.typography.titleMedium)
                if (needsAttention.isNotEmpty()) {
                    Text("${needsAttention.size} mục cần xử lý")
                    TextButton(onClick = { helpVisible = true }) { Text("Hướng dẫn khắc phục") }
                }
                checks.forEach { DiagnosticRow(it.title, it.status, it.reason) }
            }
        }
        if (!access) Text("Quyền này dùng để nhận diện thông báo ngân hàng. PaymentAlert không thu thập OTP, tin nhắn riêng tư hoặc thông báo không liên quan. Nếu Android báo chặn theo nguồn cài đặt, hãy dùng bản phân phối đáng tin cậy hoặc kênh kiểm thử được quản trị viên cấp quyền.")
        Button(onClick = viewModel::openNotificationAccessSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Mở cài đặt quyền truy cập thông báo")
        }
        OutlinedButton(onClick = viewModel::openTtsSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Mở cài đặt giọng đọc Android")
        }
        Text("Thông báo thử nghiệm. Một trăm năm mươi nghìn đồng.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { viewModel.triggerSafeTestAnnouncement() }, enabled = state.ttsStatus.vietnameseAvailable, modifier = Modifier.fillMaxWidth()) {
            Text("Đọc thử 150.000 đồng")
        }
        facts.checkedAtMs?.let {
            val checked = Instant.ofEpochMilli(it).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).format(DateTimeFormatter.ofPattern("HH:mm dd/MM"))
            Text("Kiểm tra gần nhất lúc $checked", style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = {
            viewModel.shareDiagnosticSummary(
                buildList {
                    add("PaymentAlert ${vn.paymentalert.app.BuildConfig.VERSION_NAME}")
                    add("Android API ${android.os.Build.VERSION.SDK_INT}")
                    checks.forEach { add("${it.title} · ${it.status.label}") }
                }.joinToString("\n"),
            )
        }, modifier = Modifier.fillMaxWidth()) { Text("Chia sẻ chẩn đoán") }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(backLabel) }
    }
    if (helpVisible) {
        AlertDialog(
            onDismissRequest = { helpVisible = false },
            title = { Text("Hướng dẫn khắc phục") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    needsAttention.forEach { check ->
                        Text(check.title, style = MaterialTheme.typography.titleSmall)
                        Text(check.reason, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { helpVisible = false }) { Text("Đóng") } },
        )
    }
}

private fun configured(ready: Boolean) = if (ready) DiagnosticStatus.READY else DiagnosticStatus.NOT_CONFIGURED

private data class DiagnosticCheck(
    val title: String,
    val status: DiagnosticStatus,
    val reason: String,
    val setupRequired: Boolean = false,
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
        DiagnosticCheck("Quyền truy cập thông báo", configured(access),
            if (access) "Android đã cấp quyền." else "Mở Cài đặt quyền thông báo của Android.", !access),
        DiagnosticCheck("Kết nối dịch vụ thông báo", listenerStatus(access, state.listenerConnected), when {
            !access -> "Dịch vụ cần quyền truy cập thông báo."
            state.listenerConnected -> "Dịch vụ đã kết nối."
            else -> "Quyền đã cấp, đang chờ Android kết nối dịch vụ."
        }),
        DiagnosticCheck("Đồng ý đọc thông báo", configured(state.notificationConsentGranted),
            if (state.notificationConsentGranted) "Đã đồng ý." else "Xem và lựa chọn trong Cài đặt PaymentAlert.",
            signedIn && !state.notificationConsentGranted),
        DiagnosticCheck("Công cụ giọng đọc", when (tts) {
            TtsReadiness.INITIALIZING -> DiagnosticStatus.CHECKING
            TtsReadiness.ENGINE_NOT_AVAILABLE -> DiagnosticStatus.NOT_CONFIGURED
            TtsReadiness.INITIALIZATION_FAILED -> DiagnosticStatus.ERROR
            else -> DiagnosticStatus.READY
        }, if (state.ttsStatus.initialized) "Đã kết nối công cụ giọng đọc." else tts.messageVi,
            tts == TtsReadiness.ENGINE_NOT_AVAILABLE),
        DiagnosticCheck("Giọng tiếng Việt", when (tts) {
            TtsReadiness.INITIALIZING -> DiagnosticStatus.CHECKING
            TtsReadiness.LANGUAGE_UNSUPPORTED, TtsReadiness.VOICE_DATA_MISSING -> DiagnosticStatus.WARNING
            TtsReadiness.READY, TtsReadiness.OFFLINE_VOICE_UNAVAILABLE -> DiagnosticStatus.READY
            else -> DiagnosticStatus.NOT_APPLICABLE
        }, if (tts == TtsReadiness.OFFLINE_VOICE_UNAVAILABLE) "Công cụ hỗ trợ tiếng Việt." else tts.messageVi),
        DiagnosticCheck("Giọng tiếng Việt ngoại tuyến", when {
            tts == TtsReadiness.INITIALIZING -> DiagnosticStatus.CHECKING
            state.ttsStatus.vietnameseAvailable -> DiagnosticStatus.READY
            tts == TtsReadiness.OFFLINE_VOICE_UNAVAILABLE -> DiagnosticStatus.WARNING
            else -> DiagnosticStatus.NOT_APPLICABLE
        }, tts.messageVi),
        DiagnosticCheck("Âm lượng phương tiện", if (state.mediaVolumePercent > 0) DiagnosticStatus.READY else DiagnosticStatus.WARNING,
            if (state.mediaVolumePercent > 0) "${state.mediaVolumePercent}%" else "Đang tắt tiếng. Hãy tăng âm lượng phương tiện."),
        DiagnosticCheck("Âm thanh Bluetooth", when (facts.bluetoothAudioAvailable) {
            true -> DiagnosticStatus.READY
            false -> DiagnosticStatus.NOT_APPLICABLE
            null -> DiagnosticStatus.UNKNOWN
        }, when (facts.bluetoothAudioAvailable) {
            true -> "Có thiết bị đầu ra Bluetooth. Nghe thử để kiểm tra loa đang phát."
            false -> "Chưa có loa Bluetooth kết nối."
            null -> "Chưa kiểm tra thiết bị đầu ra."
        }),
        DiagnosticCheck("Tài khoản Google", configured(signedIn),
            if (signedIn) "Có phiên Google trên thiết bị." else "Đăng nhập để kiểm tra gói."),
        DiagnosticCheck("Internet", networkStatus, when (facts.online) {
            true -> "Android xác nhận có kết nối Internet."
            false -> "Kết nối chưa được xác nhận. Bạn vẫn có thể xem lịch sử trên máy."
            null -> "Chưa kiểm tra kết nối."
        }),
        DiagnosticCheck("Máy chủ thuê bao", backendStatus, state.backendReading?.reason ?: when {
            backendStatus == DiagnosticStatus.NOT_CONFIGURED -> "Bản cài chưa có địa chỉ máy chủ."
            !signedIn -> "Đăng nhập để kiểm tra quyền từ máy chủ."
            else -> "Chọn Kiểm tra lại để xác minh kết nối máy chủ."
        }),
        DiagnosticCheck("Quyền thuê bao", if (signedIn && !state.entitlementActive) DiagnosticStatus.WARNING else configured(state.entitlementActive),
            state.entitlementStatusLabel),
        DiagnosticCheck("Ngân hàng hỗ trợ", configured(banksEnabled),
            if (banksEnabled) "Đã bật cấu hình được xác minh." else "Chưa bật ngân hàng được xác minh.", !banksEnabled),
        DiagnosticCheck("Ứng dụng ngân hàng", when (bankInstalled) {
            true -> DiagnosticStatus.READY
            false -> DiagnosticStatus.WARNING
            null -> if (banksEnabled) DiagnosticStatus.UNKNOWN else DiagnosticStatus.NOT_APPLICABLE
        }, when (bankInstalled) {
            true -> "Đã tìm thấy ứng dụng ngân hàng đã bật và được xác minh."
            false -> "Kiểm tra ứng dụng tương ứng với ngân hàng đã bật."
            null -> if (banksEnabled) "Chưa kiểm tra ứng dụng ngân hàng." else "Cần bật ngân hàng được xác minh để kiểm tra."
        }),
        DiagnosticCheck("Hạn chế chạy nền", when (facts.backgroundRestricted) {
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
                DiagnosticStatus.READY -> Icons.Default.CheckCircle to MaterialTheme.colorScheme.primary
                DiagnosticStatus.WARNING -> Icons.Default.Warning to WarningAmber
                DiagnosticStatus.ERROR -> Icons.Default.Error to MaterialTheme.colorScheme.error
                else -> Icons.Default.Info to MaterialTheme.colorScheme.onSurfaceVariant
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
fun SubscriptionScreen(state: MainUiState, viewModel: MainViewModel, onBack: () -> Unit, accountOnly: Boolean = false) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? android.app.Activity
    val signedIn by viewModel.signedIn.collectAsState()
    val signInBusy by viewModel.signInBusy.collectAsState()
    val deletionInProgress by viewModel.deletionInProgress.collectAsState()
    val supportInProgress by viewModel.supportInProgress.collectAsState()
    var confirmDeletion by remember { mutableStateOf(false) }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var chooseSupportTopic by rememberSaveable { mutableStateOf(false) }
    var terms by rememberSaveable { mutableStateOf(false) }
    val manageSubscription = state.entitlementState in setOf(
        EntitlementState.SUBSCRIPTION_ACTIVE, EntitlementState.SUBSCRIPTION_GRACE_PERIOD,
        EntitlementState.SUBSCRIPTION_PENDING, EntitlementState.SUBSCRIPTION_ON_HOLD,
        EntitlementState.SUBSCRIPTION_CANCELED,
    )
    androidx.compose.runtime.LaunchedEffect(accountOnly) { if (!accountOnly) viewModel.refreshBillingProducts() }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PaymentAlertLogo()
        Text(if (accountOnly) "Tài khoản" else "PaymentAlert Pro", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (signedIn && accountOnly) {
            SettingsIcon(Icons.Default.AccountCircle)
            Text(state.accountName?.takeIf { it.isNotBlank() } ?: "Tài khoản Google")
            state.accountEmail?.let { Text(it) }
            Text(state.entitlementStatusLabel)
            OutlinedButton(onClick = { confirmSignOut = true }, enabled = !deletionInProgress && !supportInProgress) { Text("Đăng xuất") }
            if (activity != null) {
                OutlinedButton(onClick = { confirmDeletion = true }, enabled = !deletionInProgress) {
                    Text(if (deletionInProgress) "Đang gửi yêu cầu…" else "Yêu cầu xóa tài khoản")
                }
            }
            OutlinedButton(onClick = { chooseSupportTopic = true }, enabled = !supportInProgress && !deletionInProgress) {
                Text(if (supportInProgress) "Đang gửi hỗ trợ…" else "Gửi yêu cầu hỗ trợ")
            }
        } else if (!signedIn && activity != null) {
            Button(onClick = { viewModel.signIn(activity) }, enabled = !signInBusy) {
                Text(if (signInBusy) "Đang đăng nhập…" else "Tiếp tục với Google")
            }
        }
        if (!accountOnly) {
            Text("Đọc thông báo tiền đến bằng giọng Việt ngoại tuyến từ các ngân hàng đã được xác minh.")
            Text("Thanh toán an toàn qua Google Play.", fontWeight = FontWeight.SemiBold)
            Text("Tại Việt Nam, Google Play hỗ trợ các ví như MoMo, ZaloPay và ShopeePay. Màn thanh toán chỉ hiển thị phương thức đủ điều kiện theo tài khoản, khu vực và loại giao dịch.")
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Trạng thái hiện tại", fontWeight = FontWeight.SemiBold)
                    Text(state.entitlementStatusLabel)
                    Text("Gói tháng và gói năm tự gia hạn. Xem giá và điều kiện cụ thể khi xác nhận trên Google Play.", style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { viewModel.activateTrialOnServer() }, enabled = signedIn && !state.entitlementActive && state.notificationConsentGranted && !manageSubscription, modifier = Modifier.weight(1f)) {
                    Text("Kích hoạt trial 7 ngày")
                }
                OutlinedButton(onClick = { viewModel.syncEntitlementFromServer() }, enabled = signedIn, modifier = Modifier.weight(1f)) {
                    Text("Đồng bộ quyền")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { viewModel.refreshBillingProducts() }, modifier = Modifier.weight(1f)) {
                    Text("Tải giá gói Play")
                }
                OutlinedButton(onClick = { viewModel.restorePurchases() }, enabled = signedIn, modifier = Modifier.weight(1f)) {
                    Text("Khôi phục gói")
                }
            }
            state.billingMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            if (manageSubscription) {
                OutlinedButton(onClick = viewModel::openPlaySubscriptions, modifier = Modifier.fillMaxWidth()) {
                    Text("Quản lý gói trên Google Play")
                }
            }
            if (!manageSubscription) state.billingProducts.forEach { product ->
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(product.title, fontWeight = FontWeight.SemiBold)
                            Text("${product.formattedPrice} / ${if (product.billingPeriod == "P1Y") "năm" else "tháng"}")
                        }
                        if (activity != null) {
                            Button(onClick = { viewModel.purchaseSubscription(activity, product) }, enabled = signedIn) {
                                Text("Đăng ký")
                            }
                        }
                    }
                }
            }
            TextButton(onClick = { terms = true }) { Text("Điều khoản sử dụng") }
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Quay lại") }
    }
    if (terms) LegalDialog(LegalTopic.TERMS) { terms = false }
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

@Composable
fun SettingsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    onNavigateBanks: () -> Unit,
    onNavigateDiagnostics: () -> Unit,
    onNavigateSubscription: () -> Unit,
    onNavigateQr: () -> Unit,
    onNavigateAccount: () -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateOrderMatch: () -> Unit,
    onNavigateTransactions: () -> Unit,
) {
    val signedIn by viewModel.signedIn.collectAsState()
    var rate by remember(state.prefs.speechRate) { mutableFloatStateOf(state.prefs.speechRate) }
    var template by remember(state.prefs.announcementTemplate) { mutableStateOf(state.prefs.announcementTemplate) }
    var legal by rememberSaveable { mutableStateOf<LegalTopic?>(null) }
    var confirmClearHistory by rememberSaveable { mutableStateOf(false) }
    var showHours by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Cài đặt", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        Text("Tài khoản", style = MaterialTheme.typography.titleMedium)
        SettingsItem(Icons.Default.AccountCircle, if (signedIn) "Quản lý tài khoản" else "Đăng nhập với Google",
            state.accountName ?: state.accountEmail, onNavigateAccount)
        ProCard(state, onNavigateSubscription)

        Text("Bán hàng", style = MaterialTheme.typography.titleMedium)
        SettingsItem(Icons.Default.AccountBalance, "Quản lý ngân hàng", onClick = onNavigateBanks)
        SettingsItem(Icons.Default.QrCode, "Mã QR nhận tiền", onClick = onNavigateQr)
        SettingsItem(Icons.AutoMirrored.Filled.ReceiptLong, "Đối soát đơn hàng", onClick = onNavigateOrderMatch)
        SettingsItem(Icons.Default.Schedule, "Giờ hoạt động", "Thời gian ca bán gần nhất", onClick = { showHours = true })
        SettingsItem(Icons.Default.Storefront, "Chế độ bán hàng", if (state.prefs.activeSessionId != null) "Đang có ca mở" else "Chưa có ca mở", onNavigateHome)

        HorizontalDivider()
        Text("Âm thanh và thông báo", style = MaterialTheme.typography.titleMedium)
        SettingsItem(Icons.Default.Notifications, "Quyền truy cập thông báo",
            if (state.notificationAccessGranted) "Đã cấp" else "Chưa cấp", viewModel::openNotificationAccessSettings)
        SettingsItem(Icons.AutoMirrored.Filled.VolumeUp, "Giọng đọc tiếng Việt", state.ttsStatus.readiness.messageVi, viewModel::openTtsSettings)
        SettingsItem(Icons.Default.Bluetooth, "Loa Bluetooth", onClick = viewModel::openBluetoothSettings)
        SettingsItem(Icons.Default.PlayArrow, "Đọc thử", onClick = { viewModel.triggerSafeTestAnnouncement() })
        Text("Tốc độ đọc: ${"%.1f".format(rate)}x", style = MaterialTheme.typography.bodySmall)
        Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.6f..1.8f)
        OutlinedTextField(
            value = template,
            onValueChange = { template = it },
            label = { Text("Mẫu câu đọc ({amount}, {bank})") },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { viewModel.updateSpeechSettings(rate, state.prefs.speechPitch, template) }) {
            Text("Lưu giọng đọc")
        }

        HorizontalDivider()
        Text("Giao diện", style = MaterialTheme.typography.titleMedium)
        SettingSwitch(Icons.Default.DarkMode, "Giao diện tối", state.prefs.darkThemeEnabled, viewModel::setDarkTheme)
        ListItem(headlineContent = { Text("Ngôn ngữ") }, supportingContent = { Text("Tiếng Việt") },
            leadingContent = { SettingsIcon(Icons.Default.Language) })

        Text("Hệ thống và dữ liệu", style = MaterialTheme.typography.titleMedium)
        SettingSwitch(Icons.Default.Security, "Ẩn số tiền", state.prefs.privacyModeEnabled, viewModel::setPrivacyMode)
        if (signedIn) {
            SettingSwitch(Icons.Default.Security, "Đồng ý đọc thông báo ngân hàng", state.notificationConsentGranted, viewModel::setNotificationConsent)
        } else {
            SettingsItem(Icons.Default.Security, "Quyền riêng tư", "Đăng nhập để lưu lựa chọn đọc thông báo.", onNavigateAccount)
        }
        SettingsItem(Icons.Default.HealthAndSafety, "Chẩn đoán hệ thống", onClick = onNavigateDiagnostics)
        SettingsItem(Icons.Default.Download, "Xuất dữ liệu lịch sử (CSV)", onClick = viewModel::shareCsvExport)
        SettingsItem(Icons.Default.Info, "Quản lý lịch sử", onClick = onNavigateTransactions)
        SettingsItem(Icons.Default.Delete, "Xóa dữ liệu giao dịch", onClick = { confirmClearHistory = true })

        Text("Hỗ trợ", style = MaterialTheme.typography.titleMedium)
        SettingsItem(Icons.AutoMirrored.Filled.HelpOutline, "Hướng dẫn thiết lập", onClick = onNavigateDiagnostics)
        SettingsItem(Icons.Default.HeadsetMic, "Liên hệ hỗ trợ", onClick = onNavigateAccount)
        LegalTopic.entries.forEach { topic ->
            SettingsItem(Icons.Default.Info, topic.title, onClick = { legal = topic })
        }
        SettingsItem(Icons.Default.Info, "Thông tin ứng dụng", "PaymentAlert ${vn.paymentalert.app.BuildConfig.VERSION_NAME}") {
            showAbout = true
        }
    }
    legal?.let { LegalDialog(it) { legal = null } }
    if (showHours) {
        AlertDialog(
            onDismissRequest = { showHours = false },
            title = { Text("Giờ hoạt động") },
            text = {
                val session = state.latestSession
                if (session == null) {
                    Text("Chưa có ca bán trên thiết bị này.")
                } else {
                    val formatter = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZoneId.of("Asia/Ho_Chi_Minh"))
                    val start = formatter.format(Instant.ofEpochMilli(session.startedAtUtcMs))
                    val end = session.endedAtUtcMs?.let { formatter.format(Instant.ofEpochMilli(it)) }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Bắt đầu lúc $start")
                        Text(end?.let { "Kết thúc lúc $it" } ?: "Chưa kết thúc ca")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHours = false; onNavigateHome() }) { Text("Đến ca bán") } },
            dismissButton = { TextButton(onClick = { showHours = false }) { Text("Đóng") } },
        )
    }
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("Thông tin ứng dụng") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentAlertLogo()
                    Text("PaymentAlert ${vn.paymentalert.app.BuildConfig.VERSION_NAME}")
                    Text("Đọc thông báo tiền đến bằng tiếng Việt. Lịch sử giao dịch được lưu trên thiết bị.")
                }
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Đóng") } },
        )
    }
    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Xóa toàn bộ lịch sử giao dịch?") },
            text = { Text("Thao tác sẽ xóa lịch sử PaymentAlert trên thiết bị này.") },
            confirmButton = {
                TextButton(onClick = { confirmClearHistory = false; viewModel.clearAllHistory() }) {
                    Text("Xóa lịch sử", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmClearHistory = false }) { Text("Hủy") } },
        )
    }
}

@Composable
private fun SettingsItem(icon: ImageVector, title: String, supporting: String? = null, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = supporting?.let { { Text(it) } },
        leadingContent = { SettingsIcon(icon) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
private fun SettingsIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)).padding(8.dp))
}

@Composable
private fun SettingSwitch(icon: ImageVector, label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { SettingsIcon(icon) },
        trailingContent = { Switch(checked, onCheckedChange = null) },
        modifier = Modifier.fillMaxWidth().toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
    )
}

@Composable
private fun ProCard(state: MainUiState, onNavigateSubscription: () -> Unit) {
    val trial = state.entitlementActive && state.entitlementState == EntitlementState.TRIAL_ACTIVE
    val expiry = state.prefs.entitlement.validUntilUtcMs?.takeIf { state.entitlementActive }?.let {
        Instant.ofEpochMilli(it).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    }
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.WorkspacePremium, contentDescription = null)
                Text(if (trial) "Đang dùng thử miễn phí" else "PaymentAlert Pro", fontWeight = FontWeight.SemiBold)
            }
            Text(state.entitlementStatusLabel)
            if (trial) state.entitlementDaysRemaining?.let { Text("Còn $it ngày") }
            expiry?.let { Text("Có hiệu lực đến $it") }
            if (!state.entitlementActive) Text("Đọc tự động đang tạm ngừng. Lịch sử trên thiết bị vẫn có thể xem, xuất hoặc xóa.")
            TextButton(onClick = onNavigateSubscription) {
                Text(if (state.entitlementActive && !trial) "Quản lý gói" else "Xem gói sử dụng")
            }
        }
    }
}
