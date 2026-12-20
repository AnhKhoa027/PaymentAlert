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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.data.remote.SupportTopic
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.theme.WarningAmber
import vn.paymentalert.engine.model.OrderMatchResult
import vn.paymentalert.engine.model.ParserStatus
import vn.paymentalert.engine.model.RecordedTransaction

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
        Spacer(Modifier.height(12.dp))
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
                Text("Chỉ bắt đầu khi bạn chủ động kích hoạt trong mục Gói thuê bao sau khi đăng nhập tài khoản. Không tự động thu phí khi chưa xác nhận trên Google Play.")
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Trang chủ",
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

        if (!state.entitlementActive) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Đọc thông báo tự động đang tạm ngắt",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            state.entitlementStatusLabel,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            "Lịch sử giao dịch trên máy vẫn được giữ nguyên để xem, xuất CSV hoặc xóa.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        TextButton(onClick = onNavigateSubscription) {
                            Text("Xem gói thuê bao / dùng thử")
                        }
                    }
                }
            }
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
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Chế độ bán hàng", fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            !sessionActive -> "Chưa bắt đầu phiên bán hàng."
                            state.prefs.announcementsPaused -> "Đang tạm dừng đọc loa (vẫn ghi khi đủ quyền)."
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
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Trạng thái hệ thống", fontWeight = FontWeight.SemiBold)
                    StatusRow("Quyền nghe thông báo", state.notificationAccessGranted, if (state.notificationAccessGranted) "Đã cấp" else "Chưa cấp")
                    StatusRow("Đồng ý quyền riêng tư", state.prefs.notificationConsentGranted, if (state.prefs.notificationConsentGranted) "Đã đồng ý" else "Chưa đồng ý")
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
fun DiagnosticsScreen(state: MainUiState, viewModel: MainViewModel, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Chẩn đoán hệ thống", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            IconButton(onClick = { viewModel.refreshDiagnostics() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Làm mới chẩn đoán")
            }
        }
        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusRow("Quyền truy cập thông báo", state.notificationAccessGranted, if (state.notificationAccessGranted) "Đã bật" else "Chưa bật")
                StatusRow("Kết nối NotificationListener", state.listenerConnected, if (state.listenerConnected) "Hoạt động" else "Chưa kết nối")
                StatusRow("Khởi tạo TTS", state.ttsStatus.initialized, if (state.ttsStatus.initialized) "OK" else "Lỗi / đang chờ")
                StatusRow("Giọng tiếng Việt (vi-VN)", state.ttsStatus.vietnameseAvailable, if (state.ttsStatus.vietnameseAvailable) "Sẵn sàng" else "Thiếu dữ liệu giọng")
                StatusRow("Âm lượng phương tiện", state.mediaVolumePercent > 15, "${state.mediaVolumePercent}%")
                StatusRow("Quyền thuê bao", state.entitlementActive, state.entitlementStatusLabel)
            }
        }
        Button(onClick = { viewModel.openNotificationAccessSettings() }, modifier = Modifier.fillMaxWidth()) {
            Text("Mở cài đặt quyền truy cập thông báo")
        }
        Button(onClick = { viewModel.triggerSafeTestAnnouncement(50_000L) }, modifier = Modifier.fillMaxWidth()) {
            Text("Đọc thử âm thanh an toàn")
        }
        Text("Lưu ý: Một số dòng máy có cơ chế tiết kiệm pin nền; hãy kiểm tra hướng dẫn tối ưu pin trên thiết bị cụ thể của bạn.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Quay lại") }
    }
}

@Composable
fun SubscriptionScreen(state: MainUiState, viewModel: MainViewModel, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? android.app.Activity
    val signedIn by viewModel.signedIn.collectAsState(initial = false)
    val deletionInProgress by viewModel.deletionInProgress.collectAsState()
    val supportInProgress by viewModel.supportInProgress.collectAsState()
    var confirmDeletion by remember { mutableStateOf(false) }
    var chooseSupportTopic by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Dùng thử & Thuê bao", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (signedIn) {
            OutlinedButton(onClick = viewModel::signOut, enabled = !deletionInProgress && !supportInProgress) { Text("Đăng xuất") }
            if (activity != null) {
                OutlinedButton(onClick = { confirmDeletion = true }, enabled = !deletionInProgress) {
                    Text(if (deletionInProgress) "Đang gửi yêu cầu…" else "Yêu cầu xóa tài khoản")
                }
            }
            OutlinedButton(onClick = { chooseSupportTopic = true }, enabled = !supportInProgress && !deletionInProgress) {
                Text(if (supportInProgress) "Đang gửi hỗ trợ…" else "Gửi yêu cầu hỗ trợ")
            }
        } else if (activity != null) {
            Button(onClick = { viewModel.signIn(activity) }) { Text("Đăng nhập với Google") }
        }
        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Trạng thái hiện tại", fontWeight = FontWeight.SemiBold)
                Text(state.entitlementStatusLabel)
                Text("Quyền sử dụng được xác minh bởi máy chủ và Google Play Billing (không lưu cứng giá trong ứng dụng).", style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { viewModel.activateTrialOnServer() }, enabled = signedIn, modifier = Modifier.weight(1f)) {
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
        state.billingProducts.forEach { product ->
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(product.title, fontWeight = FontWeight.SemiBold)
                        Text("${product.formattedPrice} / ${product.billingPeriod}")
                    }
                    if (activity != null) {
                        Button(onClick = { viewModel.purchaseSubscription(activity, product.productId) }, enabled = signedIn) {
                            Text("Đăng ký")
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Quay lại") }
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
) {
    var rate by remember(state.prefs.speechRate) { mutableFloatStateOf(state.prefs.speechRate) }
    var template by remember(state.prefs.announcementTemplate) { mutableStateOf(state.prefs.announcementTemplate) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Cài đặt", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        SettingSwitch("Chế độ riêng tư (ẩn số tiền)", state.prefs.privacyModeEnabled, viewModel::setPrivacyMode)
        SettingSwitch("Giao diện tối", state.prefs.darkThemeEnabled, viewModel::setDarkTheme)
        SettingSwitch("Đồng ý đọc thông báo ngân hàng", state.prefs.notificationConsentGranted, viewModel::setNotificationConsent)

        HorizontalDivider()
        Text("Giọng đọc tiếng Việt", fontWeight = FontWeight.SemiBold)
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
        OutlinedButton(onClick = onNavigateBanks, modifier = Modifier.fillMaxWidth()) { Text("Quản lý ngân hàng") }
        OutlinedButton(onClick = onNavigateSubscription, modifier = Modifier.fillMaxWidth()) { Text("Quản lý thuê bao & dùng thử") }
        OutlinedButton(onClick = onNavigateQr, modifier = Modifier.fillMaxWidth()) { Text("Mã QR nhận tiền") }
        OutlinedButton(onClick = onNavigateDiagnostics, modifier = Modifier.fillMaxWidth()) { Text("Trung tâm chẩn đoán") }
        OutlinedButton(onClick = { viewModel.shareCsvExport() }, modifier = Modifier.fillMaxWidth()) { Text("Xuất dữ liệu lịch sử (CSV)") }

        Text(
            "PaymentAlert v0.1.0 • Local-first • Không yêu cầu thông tin đăng nhập ngân hàng.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked, onCheckedChange = null)
    }
}
