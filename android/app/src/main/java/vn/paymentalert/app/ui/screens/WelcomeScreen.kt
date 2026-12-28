package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.R
import vn.paymentalert.app.data.remote.signInActionLabel
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import vn.paymentalert.app.ui.theme.LocalPaDark
import vn.paymentalert.app.ui.theme.PaForest
import vn.paymentalert.app.ui.theme.PaLime

@Composable
internal fun PaymentAlertLogo(size: androidx.compose.ui.unit.Dp = 90.dp) {
    Image(
        painter = painterResource(R.drawable.pa_brand_mark),
        contentDescription = null,
        modifier = Modifier.size(size).background(PaForest, RoundedCornerShape(if (size > 50.dp) 24.dp else 13.dp))
            .padding(if (size > 50.dp) 11.dp else 6.dp),
    )
}

@Composable
internal fun PaWordmark(modifier: Modifier = Modifier) {
    val accent = if (LocalPaDark.current) PaLime else MaterialTheme.colorScheme.primary
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
        PaymentAlertLogo(42.dp)
        Text(
            buildAnnotatedString {
                append("Payment")
                withStyle(SpanStyle(color = accent)) {
                    append("Alert")
                }
            },
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@Composable
internal fun WelcomeScreen(modifier: Modifier, signInBusy: Boolean, onSignIn: () -> Unit, onPreview: () -> Unit) {
    var legal by rememberSaveable { mutableStateOf<LegalTopic?>(null) }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 460.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PaWordmark()
            Box(
                Modifier.fillMaxWidth().heightIn(min = 280.dp).clip(RoundedCornerShape(30.dp)),
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val center = Offset(size.width * .52f, size.height * .37f)
                    drawRect(Brush.radialGradient(
                        listOf(Color(0xFF268E74), Color(0xFF12604E), Color(0xFF0C3B34)), center, size.width * .73f,
                    ))
                    drawCircle(PaLime.copy(alpha = .38f), 100.dp.toPx(), style = Stroke(1.dp.toPx()))
                    drawCircle(PaLime.copy(alpha = .20f), 133.5.dp.toPx(), style = Stroke(1.dp.toPx()))
                }
                Text("Giọng Việt", Modifier.align(Alignment.TopEnd).padding(18.dp),
                    style = MaterialTheme.typography.labelMedium, color = PaLime)
                Box(Modifier.align(Alignment.TopCenter).padding(top = 70.dp).rotate(-8f)) { PaymentAlertLogo() }
                PaWave(Modifier.align(Alignment.TopCenter).padding(top = 83.dp).size(230.dp, 71.dp).alpha(.45f))
                Surface(
                    Modifier.align(Alignment.BottomStart).padding(start = 28.dp, bottom = 29.dp, end = 16.dp),
                    color = Color(0xFFFAFFF9), contentColor = Color(0xFF0B7658), shape = RoundedCornerShape(18.dp),
                ) {
                    Row(
                        Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.CheckCircle, null, Modifier.size(24.dp))
                        Column {
                            Text("Tiền đến · Minh họa", style = MaterialTheme.typography.bodySmall)
                            Text("Thông báo tiền đến", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
                val headline = MaterialTheme.typography.headlineLarge
                Text("Tiền về.", style = headline)
                Text("Nghe là biết.", style = headline, color = MaterialTheme.colorScheme.primary)
            }
            Text("Rảnh tay bán hàng, nghe thông báo tiền đến rõ ràng bằng tiếng Việt.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            WelcomeBenefit(Icons.AutoMirrored.Outlined.VolumeUp, "Nghe ngay thông báo", "Không cần nhìn điện thoại liên tục.")
            WelcomeBenefit(Icons.Outlined.Security, "Dữ liệu trên thiết bị", "Bạn kiểm soát nguồn và quyền truy cập.")
            PrimaryButton(if (signInBusy) "Đang đăng nhập…" else signInActionLabel(LocalContext.current), onSignIn, !signInBusy)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = { legal = LegalTopic.TERMS }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Điều khoản", textAlign = TextAlign.Center)
                }
                TextButton(onClick = { legal = LegalTopic.PRIVACY }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Quyền riêng tư", textAlign = TextAlign.Center)
                }
            }
            TextButton(onClick = onPreview, enabled = !signInBusy, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
                Text("Xem trước ứng dụng")
            }
        }
    }
    legal?.let { LegalDialog(it) { legal = null } }
}

@Composable
private fun WelcomeBenefit(icon: ImageVector, title: String, description: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
        PaIconTile(icon)
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal enum class LegalTopic(val title: String, val summary: String) {
    TERMS("Điều khoản sử dụng",
        "PaymentAlert hỗ trợ theo dõi thông báo chuyển khoản. Hãy đối chiếu giao dịch trong ứng dụng ngân hàng."),
    PRIVACY("Chính sách quyền riêng tư",
        "Thông báo ngân hàng và lịch sử giao dịch được xử lý trên thiết bị. Bạn chủ động cấp quyền và có thể thu hồi trong Cài đặt."),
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
