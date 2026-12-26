package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.R
import vn.paymentalert.app.data.remote.signInActionLabel

@Composable
internal fun PaymentAlertLogo() {
    Image(
        painter = painterResource(R.drawable.ic_brand_foreground),
        contentDescription = null,
        modifier = Modifier.size(88.dp).background(colorResource(R.color.brand_emerald), RoundedCornerShape(22.dp)),
    )
}

@Composable
internal fun WelcomeScreen(modifier: Modifier, signInBusy: Boolean, onSignIn: () -> Unit, onPreview: () -> Unit) {
    var legal by rememberSaveable { mutableStateOf<LegalTopic?>(null) }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val availableHeight = maxHeight
        Column(
            Modifier.widthIn(max = 400.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min = availableHeight).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            PaymentAlertLogo()
            Text("PaymentAlert", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
            Text("Nghe tiền đến, an tâm bán hàng.", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text("Nghe thông báo chuyển khoản bằng tiếng Việt khi đang bán hàng.", textAlign = TextAlign.Center)
            PrimaryButton(if (signInBusy) "Đang đăng nhập…" else signInActionLabel(LocalContext.current), onSignIn, !signInBusy)
            Text("Dùng thử miễn phí 7 ngày khi đủ điều kiện.", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { legal = LegalTopic.TERMS }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Điều khoản", textAlign = TextAlign.Center)
                }
                TextButton(onClick = { legal = LegalTopic.PRIVACY }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Quyền riêng tư", textAlign = TextAlign.Center)
                }
            }
            TextButton(onClick = onPreview, enabled = !signInBusy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Xem trước ứng dụng", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    legal?.let { LegalDialog(it) { legal = null } }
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
