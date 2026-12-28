package vn.paymentalert.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.paymentalert.app.data.local.AppPreferences
import vn.paymentalert.app.ui.MainViewModel

@Composable
internal fun QrScreen(prefs: AppPreferences, viewModel: MainViewModel, onBack: () -> Unit) {
    val image by viewModel.qrImage.collectAsStateWithLifecycle()
    val chooseImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.selectQrImage(uri)
    }
    var label by rememberSaveable(prefs.qrLabel) { mutableStateOf(prefs.qrLabel) }
    var accountHint by rememberSaveable(prefs.qrAccountHint) { mutableStateOf(prefs.qrAccountHint) }

    var fullScreen by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val bitmap = image.bitmap
    val openPicker = { chooseImage.launch(arrayOf("image/*")) }

    LaunchedEffect(viewModel) { viewModel.loadQrImage() }
    BackHandler(fullScreen && bitmap != null) { fullScreen = false }
    if (fullScreen && bitmap != null) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
            PaymentAlertTopBar("Hiển thị mã QR", { fullScreen = false })
            PaWordmark(Modifier.align(Alignment.CenterHorizontally))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Image(bitmap.asImageBitmap(), "Quét mã QR nhận tiền",
                    Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(16.dp)).padding(16.dp),
                    contentScale = ContentScale.Fit)
            }
            OutlinedButton(onClick = { fullScreen = false }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Đóng") }
        }
        return
    }
    if (confirmDelete && (bitmap != null || image.error != null)) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Xóa ảnh QR?") },
            text = { Text("Bạn có thể chọn ảnh khác để nhận tiền.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; viewModel.removeQrImage() }) { Text("Xóa ảnh") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Hủy") } },
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaymentAlertTopBar("Mã QR", onBack)
        if (bitmap != null) {
            Text("Mã QR của bạn", style = MaterialTheme.typography.headlineSmall)
            PaBadge("Đã lưu")
            if (prefs.qrLabel.isNotBlank()) Text(prefs.qrLabel)
            if (prefs.qrAccountHint.isNotBlank()) Text(prefs.qrAccountHint)
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Ảnh mã QR nhận tiền đã lưu",
                modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 320.dp).fillMaxWidth()
                    .heightIn(max = 320.dp).background(Color.White, RoundedCornerShape(16.dp)).padding(16.dp),
                contentScale = ContentScale.Fit,
            )
            PrimaryButton("Xem toàn màn hình", { fullScreen = true }, enabled = !image.busy)
            OutlinedButton(onClick = openPicker, enabled = !image.busy, modifier = Modifier.fillMaxWidth()) {
                Text("Đổi ảnh QR")
            }
        } else if (!image.busy) {
            Text("Mã QR nhận tiền", style = MaterialTheme.typography.headlineSmall)
            Text("Thêm ảnh QR do ngân hàng của bạn cung cấp.")
            val cornerColor = MaterialTheme.colorScheme.primary
            val shape = RoundedCornerShape(25.dp)
            Box(
                Modifier.fillMaxWidth().heightIn(min = 286.dp).clip(shape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    .clickable(role = Role.Button, onClick = openPicker),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val inset = 19.dp.toPx()
                    val length = 28.dp.toPx()
                    for (left in listOf(true, false)) for (top in listOf(true, false)) {
                        val x = if (left) inset else size.width - inset
                        val y = if (top) inset else size.height - inset
                        val start = Offset(x, y)
                        drawLine(cornerColor, start, Offset(x + if (left) length else -length, y), 3.dp.toPx(), StrokeCap.Round)
                        drawLine(cornerColor, start, Offset(x, y + if (top) length else -length), 3.dp.toPx(), StrokeCap.Round)
                    }
                }
                Column(
                    Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(91.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.QrCode, null, Modifier.size(52.dp), tint = cornerColor)
                        Icon(Icons.Outlined.Add, null, Modifier.align(Alignment.BottomEnd).size(31.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape).padding(4.dp),
                            tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    Text("Thêm mã QR", style = MaterialTheme.typography.titleLarge)
                    Text("Chạm để chọn ảnh từ điện thoại", style = MaterialTheme.typography.bodySmall,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            PaNotice("Ảnh QR được lưu trên thiết bị.")
            PrimaryButton("Chọn ảnh QR", openPicker)
        }
        if (image.busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        image.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (bitmap != null || image.error != null) {
            OutlinedButton(
                onClick = { confirmDelete = true },
                enabled = !image.busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Xóa ảnh QR") }
        }
        OutlinedTextField(
            value = label,
            onValueChange = { label = it.take(80) },
            label = { Text("Tên hiển thị (không bắt buộc)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = accountHint,
            onValueChange = { accountHint = it.take(40) },
            label = { Text("Gợi ý tài khoản (không bắt buộc)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = { viewModel.updateQrConfig(label, accountHint) },
            enabled = label != prefs.qrLabel || accountHint != prefs.qrAccountHint,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Lưu thông tin QR") }
    }
}
