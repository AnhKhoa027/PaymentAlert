package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import vn.paymentalert.app.data.local.MerchantSessionEntity
import vn.paymentalert.app.ui.CurrencyFormat
import vn.paymentalert.app.ui.MainUiState
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.bankAppInstalled
import vn.paymentalert.app.ui.enabledVerifiedBankIds
import vn.paymentalert.app.ui.theme.LocalPaColors
import vn.paymentalert.app.ui.theme.PaGold
import vn.paymentalert.app.ui.theme.PaGoldInk
import vn.paymentalert.app.ui.theme.PaHeroMuted
import vn.paymentalert.app.ui.theme.PaHeroStatus
import vn.paymentalert.app.ui.theme.PaHeroText
import vn.paymentalert.app.ui.theme.PaSignalDot
import vn.paymentalert.engine.analytics.StatisticsCalculator
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.model.RecordedTransaction
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MainUiState.notificationSourceReady: Boolean
    get() = notificationConsentGranted && notificationAccessGranted && listenerConnected &&
        entitlementActive &&
        bankAppInstalled(enabledVerifiedBankIds, deviceDiagnostics.installedVerifiedBankIds) == true

internal val MainUiState.listeningReady: Boolean
    get() = notificationSourceReady && ttsStatus.vietnameseAvailable

internal val MainUiState.listeningActive: Boolean
    get() = listeningReady && !prefs.announcementsPaused

internal val MainUiState.transferMotionActive: Boolean
    get() = notificationSourceReady && !prefs.announcementsPaused

/**
 * P24 screens `home` and `home-offline`:
 * - Immutable header: 40dp transparent logo, 9dp gap, "Payment Alert", 40dp avatar (48dp hit target)
 * - "Hôm nay" + Vietnamese date row
 * - When ready: solid #163E35 receipt hero with dashed divider and gold action button
 * - When not ready: clean white total card + warm amber offline notice card with diagnostic CTA
 * - Quick sheet: warm gold QR row + 2-column Đối soát | Nghe thử
 * - Flat ledger with real bank logos and divider lines
 * - One-shot Counter Motion Final entry + real PipelineResult.Accepted chime/halo/row highlight
 */
@Composable
internal fun HomeScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    isHomeSelected: () -> Boolean,
    visitKey: Int = 1,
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
    val compact = isCompactWidth()
    val hPad = screenHorizontalPadding()
    val colors = MaterialTheme.colorScheme
    val paColors = LocalPaColors.current
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reducedMotion = rememberReducedMotion()
    val selectedRoute by rememberUpdatedState(isHomeSelected)

    // Entry animation runs strictly ONCE per real Home navigation (visitKey), never on recomposition.
    val entryMotion = rememberHomeEntryMotion(visitKey, reducedMotion, isHomeSelected(), lifecycle)

    val accountUid = state.accountUid
    val generation = state.accountGeneration
    val motionActive = state.transferMotionActive
    val chimeMotion = remember(accountUid, generation, motionActive, lifecycle) { IncomingChimeMotionState() }
    LaunchedEffect(chimeMotion, viewModel, context) {
        if (!motionActive || accountUid == null || generation == null) return@LaunchedEffect
        collectHomeTransferMotion(
            lifecycle = lifecycle,
            homeSelected = snapshotFlow { selectedRoute() },
            isHomeSelected = { selectedRoute() },
            events = viewModel.acceptedEvents,
            accountUid = accountUid,
            sessionGeneration = generation,
            sessionCurrent = { viewModel.currentSessionGeneration(accountUid) == generation },
        ) { transactionId ->
            chimeMotion.play(transactionId, context.isSystemReducedMotion())
        }
    }

    val combinedLogoModifier = Modifier.graphicsLayer {
        transformOrigin = CounterMotionSpec.LogoPivot
        val arrivalScale = entryMotion.logoScale.value
        val arrivalRot = entryMotion.logoRotation.value
        val arrivalAlpha = entryMotion.logoAlpha.value
        scaleX = arrivalScale * chimeMotion.scale.value
        scaleY = arrivalScale * chimeMotion.scale.value
        rotationZ = arrivalRot + chimeMotion.rotation.value
        alpha = arrivalAlpha
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(start = hPad, end = hPad, top = 10.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            PaBrandHeader(
                accountName = state.accountName,
                accountPhotoUrl = state.accountPhotoUrl,
                onAccount = onAccount,
                logoModifier = combinedLogoModifier,
                haloAlpha = chimeMotion.haloAlpha.value,
                haloScale = chimeMotion.haloScale.value,
            )
        }

        item(key = "today_row") {
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "Hôm nay",
                    modifier = Modifier.weight(1f).semantics { heading() },
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.7).sp,
                    color = colors.onBackground,
                )
                Text(
                    text = LocalDate.now(StatisticsCalculator.VIETNAM_ZONE).format(homeDateShort),
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }

        item(key = "hero") {
            Column(
                modifier = Modifier.paSlideArrival(entryMotion.heroProgress.value),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (ready) {
                    PaReceiptHero(
                        active = active,
                        masked = masked,
                        totalAmountVnd = today.totalAmountVnd,
                        count = today.transactionCount,
                        session = state.latestSession?.takeIf { it.endedAtUtcMs == null },
                        compact = compact,
                        onTogglePrivacy = { viewModel.setPrivacyMode(!masked) },
                        onAction = {
                            when {
                                active -> viewModel.togglePauseAnnouncements(true)
                                state.latestSession == null || state.latestSession.endedAtUtcMs != null -> viewModel.startMerchantSession()
                                else -> viewModel.togglePauseAnnouncements(false)
                            }
                        },
                    )
                } else {
                    PaOfflineTotalCard(
                        totalAmountVnd = today.totalAmountVnd,
                        count = today.transactionCount,
                        masked = masked,
                        compact = compact,
                    )
                    PaOfflineNoticeCard(onDiagnostics = onSetup)
                }
            }
        }

        item(key = "quick_sheet") {
            PaQuickSheet(
                modifier = Modifier.paSlideArrival(entryMotion.quickProgress.value),
                onQr = onQr,
                onOrderMatch = onOrderMatch,
                onTestSpeech = { viewModel.triggerSafeTestAnnouncement() },
            )
        }

        item(key = "recent") {
            Column(Modifier.paSlideArrival(entryMotion.ledgerProgress.value)) {
                PaSectionHeader(
                    title = "Gần đây",
                    actionLabel = if (state.transactions.isNotEmpty()) "Tất cả" else null,
                    onAction = if (state.transactions.isNotEmpty()) onHistory else null,
                )
                Spacer(Modifier.height(6.dp))
                if (state.transactions.isEmpty()) {
                    PaCard {
                        EmptyState(
                            icon = Icons.Outlined.History,
                            title = "Chưa có thông báo",
                            message = "Thông báo tiền đến hợp lệ sẽ xuất hiện tại đây.",
                        )
                    }
                } else {
                    PaFlatList {
                        state.transactions.take(4).forEachIndexed { index, transaction ->
                            if (index > 0) {
                                HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                            }
                            val isHighlighted = transaction.id == chimeMotion.transactionId
                            val highlightBg = if (isHighlighted && chimeMotion.rowNoticeAlpha.value > 0.01f) {
                                paColors.rowNoticeBg.copy(alpha = chimeMotion.rowNoticeAlpha.value)
                            } else {
                                Color.Transparent
                            }
                            TransactionListItem(
                                tx = transaction,
                                bankName = state.bankName(transaction.bankId),
                                masked = masked,
                                backgroundColor = highlightBg,
                            )
                        }
                    }
                }
            }
        }

        item(key = "trial_link") {
            TrialLinkStrip(state = state, onClick = onSubscription)
        }
    }
}

@Composable
private fun PaReceiptHero(
    active: Boolean,
    masked: Boolean,
    totalAmountVnd: Long,
    count: Int,
    session: MerchantSessionEntity?,
    compact: Boolean,
    onTogglePrivacy: () -> Unit,
    onAction: () -> Unit,
) {
    val paColors = LocalPaColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        color = paColors.heroBg,
        border = paColors.heroBorder?.let { BorderStroke(1.dp, it) },
        contentColor = PaHeroText,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(if (active) PaSignalDot else PaGold, CircleShape),
                )
                Text(
                    text = if (active) "Đang lắng nghe" else "Đang tạm dừng",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PaHeroStatus,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onTogglePrivacy)
                        .semantics {
                            contentDescription = if (masked) "Hiện số tiền" else "Ẩn số tiền"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (masked) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        tint = PaHeroStatus,
                    )
                }
            }

            Column(Modifier.padding(top = 10.dp, bottom = 14.dp)) {
                Text("Tiền đến hôm nay", fontSize = 13.sp, color = PaHeroMuted)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formatHeroAmount(totalAmountVnd, masked),
                    fontSize = if (compact) 35.sp else 40.sp,
                    lineHeight = if (compact) 40.sp else 46.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.4).sp,
                    color = PaHeroText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text("$count thông báo hợp lệ", fontSize = 12.sp, color = PaHeroMuted)
            }

            PaDashedDivider(color = Color(0xFF9EB6A8))
            Spacer(Modifier.height(14.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (session != null) "Ca đang chạy" else "Ca bán hàng",
                        fontSize = 11.sp,
                        color = PaHeroMuted,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (session != null) rememberShiftDuration(session) else "Chưa mở ca",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = PaHeroText,
                    )
                }
                PaHeroButton(
                    label = if (active) "Tạm dừng" else "Bắt đầu",
                    icon = if (active) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    onClick = onAction,
                )
            }
        }
    }
}

private fun formatHeroAmount(amountVnd: Long, masked: Boolean) = buildAnnotatedString {
    val raw = CurrencyFormat.formatVnd(amountVnd, masked)
    if (masked || !raw.endsWith(" đ")) {
        append(raw)
    } else {
        append(raw.removeSuffix(" đ"))
        withStyle(SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)) {
            append("đ")
        }
    }
}

@Composable
private fun PaOfflineTotalCard(
    totalAmountVnd: Long,
    count: Int,
    masked: Boolean,
    compact: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    PaCard(padding = 17.dp) {
        Text("Tiền đến hôm nay", fontSize = 12.sp, color = colors.onSurfaceVariant)
        Text(
            text = CurrencyFormat.formatVnd(totalAmountVnd, masked),
            fontSize = if (compact) 34.sp else 39.sp,
            lineHeight = if (compact) 38.sp else 44.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.0).sp,
            color = colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (count == 0) "Chưa có thông báo hợp lệ" else "$count thông báo đã lưu trên thiết bị",
            fontSize = 12.sp,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun PaOfflineNoticeCard(onDiagnostics: () -> Unit) {
    val paColors = LocalPaColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = paColors.offlineNoticeBg,
        contentColor = paColors.offlineNoticeInk,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(13.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            PaIconTile(Icons.Outlined.Warning, PaTone.GOLD, size = 38.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "Chưa thể lắng nghe",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = paColors.offlineNoticeInk,
                )
                Text(
                    "Chưa xác minh quyền hoặc nguồn thông báo.",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = paColors.offlineNoticeInk,
                )
                Row(
                    Modifier
                        .padding(top = 4.dp)
                        .defaultMinSize(minHeight = 36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button, onClick = onDiagnostics),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        "Kiểm tra hệ thống",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = paColors.offlineNoticeInk,
                    )
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        null,
                        Modifier.size(15.dp),
                        tint = paColors.offlineNoticeInk,
                    )
                }
            }
        }
    }
}

@Composable
private fun PaQuickSheet(
    onQr: () -> Unit,
    onOrderMatch: () -> Unit,
    onTestSpeech: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val paColors = LocalPaColors.current
    val qrInteraction = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(paColors.quickQrBg)
                    .paPressScale(qrInteraction)
                    .clickable(
                        interactionSource = qrInteraction,
                        indication = androidx.compose.material3.ripple(bounded = true),
                        role = Role.Button,
                        onClick = onQr,
                    )
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .background(PaGold, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.QrCode, null, Modifier.size(22.dp), tint = PaGoldInk)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Mã QR nhận tiền",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = paColors.quickQrInk,
                    )
                    Text(
                        "Hiển thị cho khách",
                        fontSize = 12.sp,
                        color = paColors.quickQrSub,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    null,
                    Modifier.size(18.dp),
                    tint = paColors.quickQrInk,
                )
            }
            HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QuickTwoButton("Đối soát", Icons.Outlined.TrackChanges, onOrderMatch, Modifier.weight(1f))
                VerticalDivider(thickness = 1.dp, color = colors.outlineVariant)
                QuickTwoButton("Nghe thử", Icons.AutoMirrored.Outlined.VolumeUp, onTestSpeech, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun QuickTwoButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val paColors = LocalPaColors.current
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxSize()
            .paPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(bounded = true),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint = paColors.accentGreen)
        Spacer(Modifier.width(7.dp))
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun BalanceSummaryCard(amount: String, count: Int, label: String) {
    PaHero {
        Text(label, fontSize = 12.sp, color = PaHeroMuted)
        Text(
            amount,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.1).sp,
            color = PaHeroText,
        )
        Text("$count thông báo", fontSize = 12.sp, color = PaHeroMuted)
    }
}

@Composable
internal fun TrialLinkStrip(state: MainUiState, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val paColors = LocalPaColors.current
    val trial = state.entitlementActive && state.entitlementState == EntitlementState.TRIAL_ACTIVE
    val label = if (trial) {
        state.entitlementDaysRemaining?.let { "Dùng thử còn $it ngày" } ?: "Đang dùng thử"
    } else state.planStatusLabel
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = 11.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Xem gói", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = paColors.accentGreen)
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(14.dp), tint = paColors.accentGreen)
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

private val homeDateShort = DateTimeFormatter.ofPattern("EEEE, dd/MM", Locale.forLanguageTag("vi-VN"))
private val transactionClock = DateTimeFormatter.ofPattern("HH:mm").withZone(StatisticsCalculator.VIETNAM_ZONE)

@Composable
internal fun TransactionListItem(
    tx: RecordedTransaction,
    bankName: String,
    masked: Boolean,
    modifier: Modifier = Modifier,
    backgroundColor: Color = Color.Transparent,
) {
    val paColors = LocalPaColors.current
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .background(backgroundColor)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaBankLogo(tx.bankId, 36.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(bankName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Text(
                "${transactionClock.format(Instant.ofEpochMilli(tx.eventAtUtcMs))} · Tiền đến",
                fontSize = 12.sp,
                color = colors.onSurfaceVariant,
            )
        }
        val amount = CurrencyFormat.formatVnd(tx.amountVnd, masked)
        Text(
            text = if (masked) amount else "+$amount",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = paColors.accentGreen,
            maxLines = 1,
        )
    }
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
