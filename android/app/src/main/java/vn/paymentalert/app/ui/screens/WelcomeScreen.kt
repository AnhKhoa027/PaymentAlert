package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.R

@Composable
internal fun PaymentAlertLogo() {
    Image(
        painter = painterResource(R.drawable.ic_brand_foreground),
        contentDescription = null,
        modifier = Modifier.size(88.dp)
            .background(colorResource(R.color.brand_emerald), RoundedCornerShape(20.dp)),
    )
}

@Composable
internal fun WelcomeScreen(modifier: Modifier, signInBusy: Boolean, onSignIn: () -> Unit, onPreview: () -> Unit) {
    var legal by rememberSaveable { mutableStateOf<LegalTopic?>(null) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PaymentAlertLogo()
        Text("PaymentAlert", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Text("Nghe tiền đến – An tâm bán hàng.", style = MaterialTheme.typography.titleLarge)
        Text("Nghe thông báo chuyển khoản bằng tiếng Việt để theo dõi tiền đến khi bán hàng.")
        Text("Dùng thử 7 ngày khi tài khoản đủ điều kiện và bạn chủ động kích hoạt.")
        Button(onClick = onSignIn, enabled = !signInBusy, modifier = Modifier.fillMaxWidth()) {
            Text(if (signInBusy) "Đang đăng nhập…" else "Tiếp tục với Google")
        }
        TextButton(onClick = onPreview, enabled = !signInBusy) { Text("Xem trước ứng dụng") }
        LegalTopic.entries.forEach { topic ->
            TextButton(onClick = { legal = topic }) { Text(topic.title) }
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
