package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.ui.theme.PaymentAlertTheme

@Preview(name = "PA sáng · 390dp", widthDp = 390, heightDp = 600)
@Composable
private fun EmeraldLightPreview() = EmeraldComponentsPreview(dark = false)

@Preview(name = "PA tối · 320dp · chữ lớn", widthDp = 320, heightDp = 700, fontScale = 1.3f)
@Composable
private fun EmeraldDarkCompactPreview() = EmeraldComponentsPreview(dark = true)

@Composable
private fun EmeraldComponentsPreview(dark: Boolean) {
    PaymentAlertTheme(darkTheme = dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PaWordmark()
                PaHero {
                    PaBadge("Chưa sẵn sàng", warning = true)
                    Text("Tổng thông báo tiền đến hôm nay", style = MaterialTheme.typography.bodySmall)
                    Text("0 đ", style = MaterialTheme.typography.headlineLarge)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    QuickActionButton("Mã QR", Icons.Outlined.QrCode, {}, modifier = Modifier.weight(1f), subtitle = "Nhận tiền",
                        highlighted = true)
                    PaCard(Modifier.weight(1f)) {
                        PaBankLogo("vietcombank")
                        Text("Nguồn thử nghiệm")
                    }
                }
                PaNotice("Kiểm tra quyền truy cập thông báo.", warning = true)
                PrimaryButton("Kiểm tra hệ thống", {})
            }
        }
    }
}
