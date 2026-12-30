package vn.paymentalert.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.paymentalert.app.data.local.AppPreferences
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.theme.LocalPaColors
import vn.paymentalert.app.ui.theme.PaGold
import vn.paymentalert.app.ui.theme.PaGoldInk

/**
 * P24 screens `qr`, `qr-filled`, and `qr-full`.
 * Real QR image ALWAYS renders on pure white background without distortion.
 */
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
    val colors = MaterialTheme.colorScheme
    val paColors = LocalPaColors.current
    val hPad = screenHorizontalPadding()

    LaunchedEffect(viewModel) { viewModel.loadQrImage() }
    BackHandler(fullScreen && bitmap != null) { fullScreen = false }

    if (fullScreen && bitmap != null) {
        Column(Modifier.fillMaxSize().background(colors.background)) {
            PaymentAlertTopBar("Hiển thị mã QR", { fullScreen = false })
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = hPad, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            ) {
                PaWordmark(logoSize = 40.dp)
                Text("Quét mã QR", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant),
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Quét mã QR nhận tiền",
                        modifier = Modifier.widthIn(max = 300.dp).padding(20.dp).aspectRatio(1f),
                        contentScale = ContentScale.Fit,
                    )
                }
                if (prefs.qrLabel.isNotBlank()) {
                    Text(prefs.qrLabel, style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
                }
                if (prefs.qrAccountHint.isNotBlank()) {
                    Text(prefs.qrAccountHint, fontSize = 13.sp, color = colors.onSurfaceVariant)
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Box(Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 12.dp)) {
                PaSecondaryButton("Đóng", { fullScreen = false })
            }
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

    Column(Modifier.fillMaxSize().background(colors.background)) {
        PaymentAlertTopBar("Mã QR", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (bitmap != null) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Mã QR của bạn", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
                        Text("Sẵn sàng hiển thị", fontSize = 13.sp, color = colors.onSurfaceVariant)
                    }
                    PaBadge("Đã lưu")
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant),
                ) {
                    Column(
                        Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Ảnh mã QR nhận tiền đã lưu",
                            modifier = Modifier
                                .widthIn(max = 260.dp)
                                .aspectRatio(1f),
                            contentScale = ContentScale.Fit,
                        )
                        if (prefs.qrLabel.isNotBlank()) Text(prefs.qrLabel, fontWeight = FontWeight.Bold, color = Color(0xFF25312D))
                        if (prefs.qrAccountHint.isNotBlank()) Text(prefs.qrAccountHint, fontSize = 12.sp, color = Color(0xFF65746C))
                    }
                }
                PrimaryButton("Xem toàn màn hình", { fullScreen = true }, enabled = !image.busy, icon = Icons.Outlined.Fullscreen)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PaSecondaryButton("Thay ảnh", openPicker, enabled = !image.busy, icon = Icons.Outlined.Image, modifier = Modifier.weight(1f))
                    PaDangerButton("Xóa ảnh", { confirmDelete = true }, enabled = !image.busy, icon = Icons.Outlined.Delete, modifier = Modifier.weight(1f))
                }
                PaNotice("Kiểm tra mã QR thuộc đúng tài khoản của bạn trước khi sử dụng.")
            } else if (!image.busy) {
                Text("Mã QR nhận tiền", style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
                Text(
                    "Chọn ảnh QR của tài khoản ngân hàng bạn muốn hiển thị.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                val dashColor = paColors.qrDropBorder
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(262.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surface)
                        .clickable(role = Role.Button, onClick = openPicker),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        drawRoundRect(
                            color = dashColor,
                            cornerRadius = CornerRadius(18.dp.toPx()),
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()), 0f),
                            ),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier
                                    .size(78.dp)
                                    .background(colors.primaryContainer, RoundedCornerShape(17.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.QrCode, null, Modifier.size(44.dp), tint = paColors.accentGreen)
                            }
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(29.dp)
                                    .background(colors.surface, CircleShape)
                                    .padding(3.dp)
                                    .background(PaGold, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = PaGoldInk, lineHeight = 16.sp)
                            }
                        }
                        Text("Thêm ảnh QR", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        Text(
                            "Chọn từ thư viện ảnh",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                PaFlatList {
                    PaListRow(
                        title = "Lưu trên điện thoại",
                        subtitle = "Ảnh không tải lên máy chủ",
                        leading = { PaIconTile(Icons.Outlined.Shield, transparent = true) },
                    )
                    HorizontalDivider(color = colors.outlineVariant)
                    PaListRow(
                        title = "Hiển thị toàn màn hình",
                        subtitle = "Dễ nhìn khi khách quét",
                        leading = { PaIconTile(Icons.Outlined.Fullscreen, transparent = true) },
                    )
                }
            }
            if (image.busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            image.error?.let { PaNotice(it, warning = true) }
            if (bitmap == null && image.error != null) {
                PaDangerButton("Xóa ảnh QR", { confirmDelete = true }, enabled = !image.busy, icon = Icons.Outlined.Delete)
            }
            PaSectionHeader("Ghi chú hiển thị (không bắt buộc)")
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(80) },
                label = { Text("Tên hiển thị") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = accountHint,
                onValueChange = { accountHint = it.take(40) },
                label = { Text("Gợi ý tài khoản") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            PaSecondaryButton(
                label = "Lưu thông tin QR",
                onClick = { viewModel.updateQrConfig(label, accountHint) },
                enabled = label != prefs.qrLabel || accountHint != prefs.qrAccountHint,
            )
            Spacer(Modifier.height(8.dp))
        }
        if (bitmap == null && !image.busy) {
            HorizontalDivider(color = colors.outlineVariant)
            Box(Modifier.fillMaxWidth().padding(horizontal = hPad, vertical = 12.dp)) {
                PrimaryButton("Chọn ảnh QR", openPicker, icon = Icons.Outlined.Image)
            }
        }
    }
}
