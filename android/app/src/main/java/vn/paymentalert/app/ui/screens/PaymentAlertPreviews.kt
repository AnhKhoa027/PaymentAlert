package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.ui.theme.PaymentAlertTheme

@Preview(name = "Counter Motion sáng · 390dp", widthDp = 390, heightDp = 640)
@Composable
private fun CounterMotionLightPreview() = CounterMotionComponentsPreview(dark = false)

@Preview(name = "Counter Motion tối · 320dp · chữ lớn", widthDp = 320, heightDp = 720, fontScale = 1.3f)
@Composable
private fun CounterMotionDarkCompactPreview() = CounterMotionComponentsPreview(dark = true)

@Composable
private fun CounterMotionComponentsPreview(dark: Boolean) {
    PaymentAlertTheme(darkTheme = dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PaBrandHeader(accountName = "Payment Alert", accountPhotoUrl = null, onAccount = {})
                PaHero {
                    PaBadge("Chưa sẵn sàng", warning = true)
                    Text("Tiền đến hôm nay", style = MaterialTheme.typography.bodySmall)
                    Text("0 đ", style = MaterialTheme.typography.headlineLarge)
                }
                PaCard {
                    PaListRow(
                        title = "Vietcombank",
                        subtitle = "Chưa xác minh nguồn",
                        leading = { PaBankLogo("vietcombank") },
                        trailing = { PaBadge("Thử nghiệm", tone = PaBadgeTone.AMBER) },
                    )
                }
                PaNotice("Kiểm tra quyền truy cập thông báo.", warning = true)
                PrimaryButton("Kiểm tra hệ thống", {})
            }
        }
    }
}
