package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.bankAppInstalled
import vn.paymentalert.app.ui.enabledVerifiedBankIds
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.model.RecordedTransaction
import vn.paymentalert.engine.analytics.StatisticsCalculator
import java.time.Instant
import java.time.format.DateTimeFormatter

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
    val bankInstalled = bankAppInstalled(state.enabledVerifiedBankIds, state.deviceDiagnostics.installedVerifiedBankIds)
    val ready = state.notificationConsentGranted && state.notificationAccessGranted && state.listenerConnected &&
        state.entitlementActive && state.ttsStatus.vietnameseAvailable && bankInstalled == true
    val active = ready && !state.prefs.announcementsPaused
    val masked = state.prefs.privacyModeEnabled
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            PaymentAlertTopBar("PaymentAlert") {
                IconButton(onClick = onAccount) { Icon(Icons.Outlined.AccountCircle, contentDescription = "Tài khoản") }
            }
        }
        item {
            BalanceSummaryCard(CurrencyFormat.formatVnd(state.stats.today.totalAmountVnd, masked), state.stats.today.transactionCount)
        }
        item {
            ServiceStatusRow(
                active = active,
                action = when {
                    !ready -> "Hoàn tất thiết lập"
                    active -> "Tạm dừng"
                    else -> "Bắt đầu"
                },
                onAction = {
                    when {
                        !ready -> onSetup()
                        active -> viewModel.togglePauseAnnouncements(true)
                        state.prefs.activeSessionId == null -> viewModel.startMerchantSession()
                        else -> viewModel.togglePauseAnnouncements(false)
                    }
                },
            )
        }
        item { TrialStatusCard(state, onSubscription) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickActionButton("Mã QR", Icons.Outlined.QrCode, onQr, Modifier.weight(1f))
                QuickActionButton("Đọc thử", Icons.AutoMirrored.Outlined.VolumeUp, { viewModel.triggerSafeTestAnnouncement() }, Modifier.weight(1f))
                QuickActionButton("Đối soát", Icons.AutoMirrored.Outlined.ReceiptLong, onOrderMatch, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Giao dịch gần đây", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onHistory, modifier = Modifier.heightIn(min = 48.dp)) { Text("Xem tất cả") }
            }
        }
        if (state.transactions.isEmpty()) item { EmptyState("Chưa có giao dịch.") }
        items(state.transactions.take(4), key = { it.id }) { transaction ->
            TransactionListItem(transaction, state.bankName(transaction.bankId), masked)
        }
    }
}

@Composable
internal fun TrialStatusCard(state: MainUiState, onClick: () -> Unit) {
    val trial = state.entitlementActive && state.entitlementState == EntitlementState.TRIAL_ACTIVE
    val label = if (trial) {
        state.entitlementDaysRemaining?.let { "Còn $it ngày dùng thử" } ?: "Đang dùng thử"
    } else {
        state.planStatusLabel
    }
    Surface(
        onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("PaymentAlert Plus", style = MaterialTheme.typography.titleMedium)
                Text(label, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
        }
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
        headlineContent = { Text(bankName, style = MaterialTheme.typography.titleMedium) },
        supportingContent = { Text(transactionClock.format(Instant.ofEpochMilli(tx.eventAtUtcMs))) },
        leadingContent = { Icon(Icons.Outlined.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = {
            Text(CurrencyFormat.formatVnd(tx.amountVnd, masked), style = MaterialTheme.typography.titleMedium)
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier,
    )
}
