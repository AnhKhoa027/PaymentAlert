package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import vn.paymentalert.app.data.local.MerchantSessionEntity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.bankAppInstalled
import vn.paymentalert.app.ui.enabledVerifiedBankIds
import vn.paymentalert.app.ui.theme.PaForest
import vn.paymentalert.app.ui.theme.PaLime
import vn.paymentalert.engine.analytics.StatisticsCalculator
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.model.RecordedTransaction
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val MainUiState.listeningReady: Boolean
    get() = notificationConsentGranted && notificationAccessGranted && listenerConnected &&
        entitlementActive && ttsStatus.vietnameseAvailable &&
        bankAppInstalled(enabledVerifiedBankIds, deviceDiagnostics.installedVerifiedBankIds) == true

internal val MainUiState.listeningActive: Boolean
    get() = listeningReady && !prefs.announcementsPaused

@Composable
internal fun HomeScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    onSetup: () -> Unit,
    onOrderMatch: () -> Unit,
    onSubscription: () -> Unit,
    onQr: () -> Unit,
    onHistory: () -> Unit,
    onAccount: () -> Unit,
) {
    val ready = state.listeningReady
    val active = state.listeningActive
    val masked = state.prefs.privacyModeEnabled
    val today = state.stats.today
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 11.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PaWordmark(Modifier.weight(1f))
                PaIconButton(Icons.Outlined.AccountCircle, "Tài khoản", onAccount)
            }
        }
        if (ready) item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(LocalDate.now(StatisticsCalculator.VIETNAM_ZONE).format(homeDate),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Hôm nay bán tốt nhé!", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                }
                PaIconButton(Icons.Outlined.Notifications, "Chẩn đoán", onSetup)
            }
        }
        item {
            PaHero {
                if (ready) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        PaBadge(if (active) "Đang lắng nghe" else "Đang tạm dừng", warning = !active)
                        PaIconButton(
                            if (masked) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            if (masked) "Hiện số tiền" else "Ẩn số tiền",
                        ) { viewModel.setPrivacyMode(!masked) }
                    }
                }
                Text("Tổng thông báo tiền đến hôm nay", style = MaterialTheme.typography.bodySmall)
                Text(CurrencyFormat.formatVnd(today.totalAmountVnd, masked), style = MaterialTheme.typography.headlineLarge)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${today.transactionCount} thông báo", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    if (active) PaWave(Modifier.size(76.dp, 24.dp))
                }
                HorizontalDivider(color = Color.White.copy(alpha = .16f))
                if (!ready) PaBadge("Chưa sẵn sàng", warning = true)
                else state.latestSession?.takeIf { it.sessionId == state.prefs.activeSessionId }?.let {
                    Text("Ca đang hoạt động", style = MaterialTheme.typography.bodySmall)
                    Text(rememberShiftDuration(it), style = MaterialTheme.typography.titleSmall)
                }
                Button(
                    onClick = {
                        when {
                            !ready -> onSetup()
                            active -> viewModel.togglePauseAnnouncements(true)
                            state.prefs.activeSessionId == null -> viewModel.startMerchantSession()
                            else -> viewModel.togglePauseAnnouncements(false)
                        }
                    },
                    modifier = if (ready) Modifier.align(Alignment.End) else Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(containerColor = PaLime, contentColor = PaForest),
                ) {
                    Text(when {
                        !ready -> "Kiểm tra hệ thống"
                        active -> "Tạm dừng"
                        else -> "Bắt đầu"
                    })
                }
            }
        }
        if (!ready) item { PaNotice("Kiểm tra quyền sử dụng, nguồn thông báo và giọng đọc trước khi mở ca.", warning = true) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                QuickActionButton("Mã QR", Icons.Outlined.QrCode, onQr, Modifier.weight(1f), "Nhận tiền", highlighted = true)
                QuickActionButton("Đối soát", Icons.Outlined.TrackChanges, onOrderMatch, Modifier.weight(1f), "Kiểm tra", PaTone.BLUE)
                QuickActionButton("Nghe thử", Icons.AutoMirrored.Outlined.VolumeUp,
                    { viewModel.triggerSafeTestAnnouncement() }, Modifier.weight(1f), "Giọng đọc", PaTone.GOLD)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Gần đây", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onHistory) { Text("Xem tất cả") }
            }
            PaCard(padding = 0.dp) {
                if (state.transactions.isEmpty()) EmptyState("Chưa có giao dịch.")
                state.transactions.take(4).forEachIndexed { index, transaction ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    TransactionListItem(transaction, state.bankName(transaction.bankId), masked)
                }
            }
        }
        item { TrialStatusCard(state, onSubscription) }
    }
}

private val homeDate = DateTimeFormatter.ofPattern("EEEE, d 'tháng' M", Locale.forLanguageTag("vi-VN"))
private val waveBars = listOf(14, 22, 36, 55, 31, 47, 68, 45, 26, 56, 34, 21, 14, 28, 17)

@Composable
internal fun PaWave(modifier: Modifier) {
    Canvas(modifier) {
        val step = size.width / waveBars.size
        waveBars.forEachIndexed { index, bar ->
            val height = size.height * bar / 68
            drawRoundRect(PaLime, Offset(index * step, (size.height - height) / 2),
                Size(step * .52f, height), CornerRadius(step * .26f))
        }
    }
}

@Composable
internal fun BalanceSummaryCard(amount: String, count: Int, label: String) {
    PaHero {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(amount, style = MaterialTheme.typography.headlineLarge)
        Text("$count giao dịch", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun TrialStatusCard(state: MainUiState, onClick: () -> Unit) {
    val trial = state.entitlementActive && state.entitlementState == EntitlementState.TRIAL_ACTIVE
    val label = if (trial) {
        state.entitlementDaysRemaining?.let { "Còn $it ngày dùng thử" } ?: "Đang dùng thử"
    } else state.planStatusLabel
    Surface(
        onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        ListItem(
            headlineContent = { Text("PaymentAlert Plus", style = MaterialTheme.typography.titleSmall) },
            supportingContent = { Text(label) },
            leadingContent = { PaIconTile(Icons.Outlined.AutoAwesome, PaTone.GOLD, 37.dp) },
            trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

internal val MainUiState.planStatusLabel: String
    get() = when {
        !onboardingAccount -> "Chưa đăng nhập"
        entitlementState == EntitlementState.SUBSCRIPTION_ACTIVE && entitlementActive -> "Đang sử dụng gói Plus"
        entitlementState != EntitlementState.ENTITLEMENT_UNKNOWN -> entitlementStatusLabel
        else -> backendReading?.reason ?: "Đang đồng bộ thông tin tài khoản."
    }

internal fun MainUiState.bankName(bankId: String): String =
    banks.firstOrNull { it.bankId == bankId }?.displayName ?: bankId.uppercase()

private val transactionClock = DateTimeFormatter.ofPattern("HH:mm").withZone(StatisticsCalculator.VIETNAM_ZONE)

@Composable
internal fun TransactionListItem(tx: RecordedTransaction, bankName: String, masked: Boolean, modifier: Modifier = Modifier) {
    ListItem(
        headlineContent = { Text(bankName, style = MaterialTheme.typography.titleSmall) },
        supportingContent = { Text("${transactionClock.format(Instant.ofEpochMilli(tx.eventAtUtcMs))} · Tiền đến") },
        leadingContent = { PaBankLogo(tx.bankId, 37.dp) },
        trailingContent = {
            val amount = CurrencyFormat.formatVnd(tx.amountVnd, masked)
            Text(if (masked) amount else "+$amount", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier,
    )
}

internal val MainUiState.currentPlanExpiry: String?
    get() = if (entitlementActive) prefs.entitlement.validUntilUtcMs?.let {
        planDate.format(Instant.ofEpochMilli(it))
    } else null

private val planDate = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(StatisticsCalculator.VIETNAM_ZONE)

@Composable
internal fun rememberShiftDuration(session: MerchantSessionEntity): String {
    val end by produceState(session.endedAtUtcMs ?: System.currentTimeMillis(), session) {
        if (session.endedAtUtcMs == null) {
            while (true) {
                value = System.currentTimeMillis()
                delay(30_000)
            }
        }
    }
    return formatShiftDuration(session.startedAtUtcMs, end)
}

internal fun formatShiftDuration(startedAtUtcMs: Long, endedAtUtcMs: Long): String {
    val minutes = ((endedAtUtcMs - startedAtUtcMs).coerceAtLeast(0L)) / 60_000
    return if (minutes < 60) "$minutes phút" else "${minutes / 60} giờ ${minutes % 60} phút"
}

internal fun List<RecordedTransaction>.forMerchantSession(sessionId: String): List<RecordedTransaction> =
    filter { it.sessionId == sessionId }
