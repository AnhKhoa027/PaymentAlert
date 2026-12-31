package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.theme.LocalPaColors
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
private val sectionDateFormat = DateTimeFormatter.ofPattern("d 'tháng' M, yyyy")
private val shortDate = DateTimeFormatter.ofPattern("dd/MM")
private val dayOnly = DateTimeFormatter.ofPattern("dd")
private val vietnamZone = StatisticsCalculator.VIETNAM_ZONE
private fun RecordedTransaction.day(): LocalDate = Instant.ofEpochMilli(eventAtUtcMs).atZone(vietnamZone).toLocalDate()

@Composable
private fun PeriodOptions(
    options: List<TransactionPeriod>,
    selected: TransactionPeriod,
    onSelect: (TransactionPeriod) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        options.forEach { period ->
            PaPill(period.label, selected == period, { onSelect(period) })
        }
    }
}

/**
 * P24 screen `history`:
 * - Top row: "Lịch sử" + download icon button
 * - Today/Shift summary card with count badge
 * - Search box + filter icon button
 * - 7dp radius filter pills
 * - Date-grouped flat card lists with real bank logos and divider lines
 */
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
    val hPad = screenHorizontalPadding()
    val colors = MaterialTheme.colorScheme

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

    Column(Modifier.fillMaxSize().background(colors.background)) {
        if (onBack != null) {
            PaymentAlertTopBar(
                title = "Giao dịch của ca",
                onBack = onBack,
            ) {
                PaIconButton(Icons.Outlined.Download, "Xuất lịch sử CSV", { confirmExport = true })
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = hPad, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (onBack == null) {
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Lịch sử",
                            modifier = Modifier.semantics { heading() },
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.7).sp,
                            color = colors.onBackground,
                        )
                        PaIconButton(Icons.Outlined.Download, "Xuất lịch sử CSV", { confirmExport = true })
                    }
                }
            }
            item {
                val amount = if (sessionId == null) state.stats.today.totalAmountVnd else records.sumOf { it.amountVnd }
                val count = if (sessionId == null) state.stats.today.transactionCount else records.size
                PaCard(padding = 14.dp) {
                    Text(
                        if (sessionId == null) "Hôm nay" else "Tổng của ca",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            CurrencyFormat.formatVnd(amount, masked),
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.7).sp,
                            color = colors.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        PaBadge("$count giao dịch")
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showSearch) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it.take(120) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Tìm số tiền, ngân hàng", fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                        )
                    } else {
                        Surface(
                            onClick = { showSearch = true },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Outlined.Search, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                                Text("Tìm số tiền, ngân hàng", fontSize = 13.sp, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                    PaIconButton(Icons.Outlined.FilterList, "Lọc theo ngân hàng", { showBanks = !showBanks })
                }
            }
            item {
                PeriodOptions(
                    listOf(TransactionPeriod.ALL, TransactionPeriod.TODAY, TransactionPeriod.WEEK, TransactionPeriod.MONTH),
                    period,
                ) { period = it }
            }
            if (showBanks || bankId != null) {
                item {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        PaPill("Mọi ngân hàng", bankId == null, { bankId = null })
                        if (showBanks) {
                            banks.forEach { id ->
                                PaPill(state.bankName(id), bankId == id, { bankId = id })
                            }
                        } else {
                            bankId?.let { id ->
                                PaPill(state.bankName(id), true, { showBanks = true })
                            }
                        }
                    }
                }
            }
            if (groups.isEmpty()) {
                item {
                    PaCard {
                        EmptyState(
                            icon = Icons.Outlined.History,
                            title = "Chưa có giao dịch phù hợp",
                            message = "Các thông báo tiền đến hợp lệ sẽ hiển thị theo ngày tại đây.",
                        )
                    }
                }
            }
            groups.forEach { (day, transactions) ->
                item(key = "hdr_$day") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            day.format(sectionDateFormat),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onBackground,
                        )
                        if (day == today) {
                            Text("Hôm nay", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LocalPaColors.current.accentGreen)
                        }
                    }
                }
                item(key = "card_$day") {
                    PaCard(padding = 0.dp) {
                        transactions.forEachIndexed { idx, tx ->
                            if (idx > 0) HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                            TransactionListItem(
                                tx = tx,
                                bankName = state.bankName(tx.bankId),
                                masked = masked,
                                modifier = Modifier
                                    .clickable(role = Role.Button) { selectedId = tx.id }
                                    .padding(horizontal = 9.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmExport) ConfirmHistoryExport({ confirmExport = false }) { viewModel.shareCsvExport(sessionId) }
    records.firstOrNull { it.id == selectedId }?.let { tx ->
        AlertDialog(
            onDismissRequest = { selectedId = null; confirmDelete = false },
            title = { Text(if (confirmDelete) "Xóa giao dịch?" else state.bankName(tx.bankId)) },
            text = {
                if (confirmDelete) {
                    Text("Giao dịch sẽ bị xóa khỏi thiết bị.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(CurrencyFormat.formatVnd(tx.amountVnd, masked), style = MaterialTheme.typography.titleLarge)
                        Text("${tx.day().format(dateFormat)} · ${CurrencyFormat.formatTimeVn(tx.eventAtUtcMs)}")
                        if (!masked) tx.transactionReference?.let { Text("Mã giao dịch $it") }
                    }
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

/**
 * P24 screen `stats`:
 * - Top header "Thống kê"
 * - Filter pills (Hôm nay / Hôm qua / 7 ngày / 30 ngày)
 * - Solid #163E35 total hero card
 * - 2-column summary KPI cards (Số giao dịch / Trung bình/ngày)
 * - Flat monochrome bar chart with horizontal gridlines
 * - Bank breakdown list with real bank logos
 */
@Composable
internal fun StatisticsScreen(state: MainUiState) {
    var period by rememberSaveable { mutableStateOf(TransactionPeriod.WEEK) }
    val today = LocalDate.now(vietnamZone)
    val masked = state.prefs.privacyModeEnabled
    val hPad = screenHorizontalPadding()
    val colors = MaterialTheme.colorScheme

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
    val dayCount = period.days(today).size.coerceAtLeast(1)

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Thống kê",
            modifier = Modifier.semantics { heading() },
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.7).sp,
            color = colors.onBackground,
        )
        PeriodOptions(
            listOf(TransactionPeriod.TODAY, TransactionPeriod.YESTERDAY, TransactionPeriod.WEEK, TransactionPeriod.MONTH),
            period,
        ) { period = it }
        BalanceSummaryCard(
            amount = CurrencyFormat.formatVnd(total.totalAmountVnd, masked),
            count = total.transactionCount,
            label = "Tổng thông báo tiền đến · ${period.label}",
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PaCard(Modifier.weight(1f), padding = 13.dp) {
                Text("Số giao dịch", fontSize = 12.sp, color = colors.onSurfaceVariant)
                Text(
                    total.transactionCount.toString(),
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.7).sp,
                    color = colors.onBackground,
                )
            }
            PaCard(Modifier.weight(1f), padding = 13.dp) {
                Text("Trung bình/ngày", fontSize = 12.sp, color = colors.onSurfaceVariant)
                Text(
                    CurrencyFormat.formatVnd(total.totalAmountVnd / dayCount, masked),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = colors.onBackground,
                    maxLines = 1,
                )
            }
        }
        PaSectionHeader("Theo ngày")
        PaCard {
            when {
                masked -> EmptyState("Số tiền đang được ẩn.")
                transactions.isEmpty() -> EmptyState("Chưa có dữ liệu.")
                else -> {
                    val amounts = remember(transactions) {
                        transactions.groupBy { it.day() }.mapValues { (_, items) -> items.sumOf { it.amountVnd } }
                    }
                    val points = period.days(today).map { it to (amounts[it] ?: 0L) }
                    IncomeTrend(points)
                    Text(
                        "Số liệu từ lịch sử thông báo, không phải số dư ngân hàng.",
                        fontSize = 11.sp,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
        PaSectionHeader("Theo ngân hàng")
        if (stats.byBank.isEmpty()) {
            PaCard { EmptyState("Chưa có dữ liệu.") }
        } else {
            PaCard(padding = 0.dp) {
                stats.byBank.forEachIndexed { idx, bank ->
                    if (idx > 0) HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                    PaListRow(
                        title = state.bankName(bank.bankId),
                        subtitle = "${bank.transactionCount} thông báo",
                        leading = { PaBankLogo(bank.bankId, 38.dp) },
                        trailing = {
                            Text(
                                CurrencyFormat.formatVnd(bank.totalAmountVnd, masked),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                            )
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun IncomeTrend(points: List<Pair<LocalDate, Long>>) {
    val paColors = LocalPaColors.current
    val colors = MaterialTheme.colorScheme
    val max = points.maxOf { it.second }.coerceAtLeast(1)
    val gridColor = paColors.chartGrid
    val semanticLabel = points.joinToString { (day, amount) ->
        "${day.format(shortDate)}: ${CurrencyFormat.formatVnd(amount)}"
    }
    val showAllLabels = points.size <= 7
    Column(Modifier.fillMaxWidth().semantics { contentDescription = semanticLabel }) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(142.dp)
                .drawBehind {
                    val stroke = 1.dp.toPx()
                    val step = 35.dp.toPx()
                    var y = size.height
                    while (y >= 0f) {
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), stroke)
                        y -= step
                    }
                }
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(if (points.size > 10) 2.dp else 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            points.forEachIndexed { idx, (day, amount) ->
                val isMain = idx == points.lastIndex
                val fraction = amount.toBigDecimal().divide(max.toBigDecimal(), 4, RoundingMode.HALF_UP).toFloat()
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(if (points.size > 10) 0.9f else 0.72f)
                            .height((fraction * 108f).dp.coerceAtLeast(5.dp))
                            .background(
                                color = if (isMain) paColors.barActive else paColors.barInactive,
                                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                            ),
                    )
                    if (showAllLabels) {
                        Spacer(Modifier.height(5.dp))
                        Text(day.format(dayOnly), fontSize = 10.sp, color = colors.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        }
        if (!showAllLabels) {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(points.first().first.format(shortDate), fontSize = 11.sp, color = colors.onSurfaceVariant)
                Text(points.last().first.format(shortDate), fontSize = 11.sp, color = colors.onSurfaceVariant)
            }
        }
    }
}
