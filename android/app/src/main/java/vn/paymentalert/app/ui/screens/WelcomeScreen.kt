package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.paymentalert.app.data.remote.signInActionLabel
import vn.paymentalert.app.ui.theme.LocalPaColors

/**
 * P24 screen `welcome`:
 * - Top Payment Alert brand header (40dp transparent logo + 9dp + "Payment Alert")
 * - Centered 210dp (200dp compact) transparent logo inside 244dp (232dp compact) transparent space
 *   NO white card, NO border, NO shadow, NO phone mockup
 * - Headline "Tiền về,\nnghe là biết."
 * - Two clean inline benefits (volume + shield)
 * - Sticky bottom footer with Google Sign-In primary button + legal links + subtle preview link
 */
@Composable
internal fun WelcomeScreen(
    modifier: Modifier = Modifier,
    signInBusy: Boolean,
    onSignIn: () -> Unit,
    onPreview: () -> Unit,
) {
    var legal by rememberSaveable { mutableStateOf<LegalTopic?>(null) }
    val compact = isCompactWidth()
    val hPad = screenHorizontalPadding()
    val colors = MaterialTheme.colorScheme
    val paColors = LocalPaColors.current
    val logoSize = if (compact) 200.dp else 210.dp
    val artHeight = if (compact) 232.dp else 244.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier
                .weight(1f)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PaWordmark(logoSize = 40.dp, compact = compact)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(artHeight),
                contentAlignment = Alignment.Center,
            ) {
                PaymentAlertLogo(size = logoSize)
            }
            Text(
                text = "Tiền về,\nnghe là biết.",
                modifier = Modifier.semantics { heading() },
                fontSize = if (compact) 35.sp else 39.sp,
                lineHeight = if (compact) 38.sp else 42.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.4).sp,
                color = colors.onBackground,
            )
            Text(
                text = "Nghe thông báo chuyển khoản bằng tiếng Việt, không cần mở điện thoại liên tục.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                lineHeight = 22.sp,
            )
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                WelcomeBenefit(Icons.AutoMirrored.Outlined.VolumeUp, "Thông báo bằng giọng đọc")
                WelcomeBenefit(Icons.Outlined.Shield, "Lịch sử lưu trên điện thoại")
            }
            Spacer(Modifier.height(8.dp))
        }

        Column(
            Modifier
                .fillMaxWidth()
                .background(colors.background),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
            Column(
                Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PrimaryButton(
                    label = if (signInBusy) "Đang đăng nhập…" else signInActionLabel(LocalContext.current),
                    onClick = onSignIn,
                    enabled = !signInBusy,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Điều khoản",
                        modifier = Modifier
                            .clickable(role = Role.Button) { legal = LegalTopic.TERMS }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        fontSize = 11.sp,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Text("·", fontSize = 11.sp, color = colors.onSurfaceVariant)
                    Text(
                        "Chính sách quyền riêng tư",
                        modifier = Modifier
                            .clickable(role = Role.Button) { legal = LegalTopic.PRIVACY }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        fontSize = 11.sp,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                TextButton(
                    onClick = onPreview,
                    enabled = !signInBusy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        "Xem trước ứng dụng",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = paColors.accentGreen,
                    )
                }
            }
        }
    }

    legal?.let { LegalDialog(it) { legal = null } }
}

@Composable
private fun WelcomeBenefit(icon: ImageVector, label: String) {
    val paColors = LocalPaColors.current
    val colors = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint = paColors.accentGreen)
        Text(
            text = label,
            fontSize = 14.sp,
            color = colors.onBackground,
            fontWeight = FontWeight.Normal,
        )
    }
}

internal enum class LegalTopic(val title: String, val summary: String) {
    TERMS(
        "Điều khoản sử dụng",
        "Payment Alert hỗ trợ theo dõi thông báo chuyển khoản. Hãy đối chiếu giao dịch trong ứng dụng ngân hàng.",
    ),
    PRIVACY(
        "Chính sách quyền riêng tư",
        "Thông báo ngân hàng và lịch sử giao dịch được xử lý trên thiết bị. Bạn chủ động cấp quyền và có thể thu hồi trong Cài đặt.",
    ),
}

@Composable
internal fun LegalDialog(topic: LegalTopic, close: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(topic.title) },
        text = { Text(topic.summary) },
        confirmButton = { TextButton(onClick = close) { Text("Đóng") } },
    )
}
