package vn.paymentalert.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.asImageBitmap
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

    LaunchedEffect(viewModel) { viewModel.loadQrImage() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Mã QR nhận tiền", style = MaterialTheme.typography.headlineSmall)
        val bitmap = image.bitmap
        if (bitmap != null) {
            if (prefs.qrLabel.isNotBlank()) Text(prefs.qrLabel)
            if (prefs.qrAccountHint.isNotBlank()) Text(prefs.qrAccountHint)
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Ảnh mã QR nhận tiền đã lưu",
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
            )
        } else if (!image.busy && image.error == null) {
            Text("Chưa lưu ảnh QR. Chọn ảnh mã QR nhận tiền của bạn để hiển thị trên thiết bị này.")
        }
        if (image.busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        image.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = { chooseImage.launch(arrayOf("image/*")) },
            enabled = !image.busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (bitmap == null) "Chọn ảnh QR" else "Đổi ảnh QR") }
        if (bitmap != null || image.error != null) {
            OutlinedButton(
                onClick = viewModel::removeQrImage,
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
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Quay lại") }
    }
}
