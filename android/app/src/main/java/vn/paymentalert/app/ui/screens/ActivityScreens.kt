package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.engine.analytics.StatisticsCalculator
import vn.paymentalert.engine.model.RecordedTransaction
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal enum class TransactionPeriod(val label: String, private val daysAgo: Long?) {
    TODAY("Hôm nay", 0),
    YESTERDAY("Hôm qua", 1),
    WEEK("7 ngày", 6),
    MONTH("30 ngày", 29),
    ALL("Tất cả", null);

    fun includes(date: LocalDate, today: LocalDate): Boolean = when (this) {
        ALL -> true
        YESTERDAY -> date == today.minusDays(1)
        else -> date in today.minusDays(checkNotNull(daysAgo))..today
    }

    fun days(today: LocalDate): List<LocalDate> = when (this) {
        ALL -> emptyList()
        YESTERDAY -> listOf(today.minusDays(1))
        else -> (checkNotNull(daysAgo) downTo 0).map(today::minusDays)
    }
}

private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val shortDate = DateTimeFormatter.ofPattern("dd/MM")
private val vietnamZone = StatisticsCalculator.VIETNAM_ZONE
private fun RecordedTransaction.day(): LocalDate = Instant.ofEpochMilli(eventAtUtcMs).atZone(vietnamZone).toLocalDate()

@Composable
private fun PeriodOptions(options: List<TransactionPeriod>, selected: TransactionPeriod, onSelect: (TransactionPeriod) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { period ->
            FilterChip(selected == period, { onSelect(period) }, { Text(period.label) }, Modifier.heightIn(min = 48.dp))
        }
    }
}

@Composable
internal fun TransactionsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    sessionId: String? = null,
    onBack: (() -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showBanks by rememberSaveable { mutableStateOf(false) }
    var bankId by rememberSaveable { mutableStateOf<String?>(null) }
    var period by rememberSaveable { mutableStateOf(TransactionPeriod.ALL) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmExport by rememberSaveable { mutableStateOf(false) }
    val masked = state.prefs.privacyModeEnabled
    val today = LocalDate.now(vietnamZone)
    val records = remember(state.transactions, sessionId) {
        if (sessionId == null) state.transactions else state.transactions.forMerchantSession(sessionId)
    }
    val banks = remember(records, state.banks) {
        records.map { it.bankId }.distinct().sortedBy(state::bankName)
    }
    val groups = remember(records, state.banks, today, period, bankId, query, masked) {
        val term = query.trim()
        records.filter { tx ->
            (bankId == null || tx.bankId == bankId) && period.includes(tx.day(), today) &&
                (term.isBlank() || state.bankName(tx.bankId).contains(term, ignoreCase = true) ||
                    tx.bankId.contains(term, ignoreCase = true) ||
                    !masked && (tx.amountVnd.toString().contains(term) ||
                    tx.transactionReference.orEmpty().contains(term, ignoreCase = true)))
        }.groupBy { it.day() }.toSortedMap(compareByDescending { it })
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            PaymentAlertTopBar(if (sessionId == null) "Lịch sử" else "Giao dịch của ca", onBack) {
                PaIconButton(Icons.Outlined.Download, "Xuất lịch sử CSV") { confirmExport = true }
                IconButton(onClick = {
                    showSearch = !showSearch
                    if (!showSearch) query = ""
                }) { Icon(Icons.Outlined.Search, contentDescription = if (showSearch) "Đóng tìm kiếm" else "Tìm giao dịch") }
                IconButton(onClick = { showBanks = !showBanks }) {
                    Icon(Icons.Outlined.FilterList, contentDescription = if (showBanks) "Thu gọn bộ lọc ngân hàng" else "Lọc theo ngân hàng")
                }
            }
        }
        item {
            PaCard {
                val amount = if (sessionId == null) state.stats.today.totalAmountVnd else records.sumOf { it.amountVnd }
                val count = if (sessionId == null) state.stats.today.transactionCount else records.size
                Text(if (sessionId == null) "Hôm nay" else "Tổng của ca", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(CurrencyFormat.formatVnd(amount, masked), Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge)
                    PaBadge("$count giao dịch")
                }
            }
        }
        if (showSearch) item {
            OutlinedTextField(
                query, { query = it.take(120) }, Modifier.fillMaxWidth(),
                label = { Text("Tìm giao dịch") }, singleLine = true,
            )
        }
        item { PeriodOptions(listOf(TransactionPeriod.ALL, TransactionPeriod.TODAY, TransactionPeriod.WEEK, TransactionPeriod.MONTH), period) { period = it } }
        if (showBanks || bankId != null) item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(bankId == null, { bankId = null }, { Text("Mọi ngân hàng") }, Modifier.heightIn(min = 48.dp))
                if (showBanks) banks.forEach { id ->
                    FilterChip(bankId == id, { bankId = id }, { Text(state.bankName(id)) }, Modifier.heightIn(min = 48.dp))
                } else {
                    bankId?.let { id -> TextButton(onClick = { showBanks = true }) { Text(state.bankName(id)) } }
                }
            }
        }
        if (groups.isEmpty()) item { EmptyState("Không có giao dịch phù hợp.") }
        groups.forEach { (day, transactions) ->
            item(key = day.toString()) {
                Text(day.format(dateFormat), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            }
            items(transactions, key = { it.id }) { tx ->
                TransactionListItem(tx, state.bankName(tx.bankId), masked, Modifier.clickable(role = Role.Button) { selectedId = tx.id })
            }
        }
    }
    if (confirmExport) ConfirmHistoryExport({ confirmExport = false }, viewModel::shareCsvExport)
    records.firstOrNull { it.id == selectedId }?.let { tx ->
        AlertDialog(
            onDismissRequest = { selectedId = null; confirmDelete = false },
            title = { Text(if (confirmDelete) "Xóa giao dịch?" else state.bankName(tx.bankId)) },
            text = {
                if (confirmDelete) Text("Giao dịch sẽ bị xóa khỏi thiết bị.")
                else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(CurrencyFormat.formatVnd(tx.amountVnd, masked), style = MaterialTheme.typography.titleLarge)
                    Text("${tx.day().format(dateFormat)} · ${CurrencyFormat.formatTimeVn(tx.eventAtUtcMs)}")
                    if (!masked) tx.transactionReference?.let { Text("Mã giao dịch $it") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (confirmDelete) viewModel.deleteTransaction(tx.id)
                    selectedId = null
                    confirmDelete = false
                }) { Text(if (confirmDelete) "Xóa" else "Đóng") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = !confirmDelete }) {
                    Text(if (confirmDelete) "Hủy" else "Xóa giao dịch")
                }
            },
        )
    }
}

@Composable
internal fun StatisticsScreen(state: MainUiState) {
    var period by rememberSaveable { mutableStateOf(TransactionPeriod.WEEK) }
    val today = LocalDate.now(vietnamZone)
    val masked = state.prefs.privacyModeEnabled
    val transactions = remember(state.transactions, period, today) {
        state.transactions.filter { period.includes(it.day(), today) }
    }
    val stats = remember(transactions, today) {
        StatisticsCalculator.calculate(transactions, today.atStartOfDay(vietnamZone).toInstant().toEpochMilli())
    }
    val total = when (period) {
        TransactionPeriod.TODAY -> stats.today
        TransactionPeriod.YESTERDAY -> stats.yesterday
        TransactionPeriod.MONTH -> stats.last30Days
        else -> stats.last7Days
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PaymentAlertTopBar("Thống kê")
        PeriodOptions(listOf(TransactionPeriod.TODAY, TransactionPeriod.YESTERDAY, TransactionPeriod.WEEK, TransactionPeriod.MONTH), period) { period = it }
        BalanceSummaryCard(CurrencyFormat.formatVnd(total.totalAmountVnd, masked), total.transactionCount,
            "Tổng thông báo tiền đến · ${period.label}")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PaCard(Modifier.weight(1f), padding = 13.dp) {
                Text("Số giao dịch", style = MaterialTheme.typography.bodySmall)
                Text(total.transactionCount.toString(), style = MaterialTheme.typography.titleLarge)
            }
            PaCard(Modifier.weight(1f), padding = 13.dp) {
                Text("Trung bình/ngày", style = MaterialTheme.typography.bodySmall)
                Text(CurrencyFormat.formatVnd(total.totalAmountVnd / period.days(today).size.coerceAtLeast(1), masked),
                    style = MaterialTheme.typography.titleLarge)
            }
        }
        Text("Theo ngày", style = MaterialTheme.typography.titleMedium)
        when {
            masked -> EmptyState("Số tiền đang được ẩn.")
            transactions.isEmpty() -> EmptyState("Chưa có dữ liệu.")
            else -> {
                val amounts = remember(transactions) { transactions.groupBy { it.day() }.mapValues { (_, items) -> items.sumOf { it.amountVnd } } }
                val points = period.days(today).map { it to (amounts[it] ?: 0L) }
                PaCard { IncomeTrend(points) }
            }
        }
        Text("Theo ngân hàng", style = MaterialTheme.typography.titleMedium)
        if (stats.byBank.isEmpty()) EmptyState("Chưa có dữ liệu.")
        stats.byBank.forEach { bank ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                PaBankLogo(bank.bankId, 37.dp)
                Text(state.bankName(bank.bankId), Modifier.weight(1f))
                Text(CurrencyFormat.formatVnd(bank.totalAmountVnd, masked), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun IncomeTrend(points: List<Pair<LocalDate, Long>>) {
    val max = points.maxOf { it.second }.coerceAtLeast(1)
    val semanticLabel = points.joinToString { (day, amount) -> "${day.format(shortDate)}: ${CurrencyFormat.formatVnd(amount)}" }
    Column(Modifier.fillMaxWidth().semantics { contentDescription = semanticLabel }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            points.forEach { (_, amount) ->
                val barFraction = amount.toBigDecimal().divide(max.toBigDecimal(), 4, RoundingMode.HALF_UP).toFloat()
                Box(Modifier.weight(1f).height((barFraction * 88).dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().first.format(shortDate), style = MaterialTheme.typography.bodySmall)
            if (points.size > 1) Text(points.last().first.format(shortDate), style = MaterialTheme.typography.bodySmall)
        }
    }
}
