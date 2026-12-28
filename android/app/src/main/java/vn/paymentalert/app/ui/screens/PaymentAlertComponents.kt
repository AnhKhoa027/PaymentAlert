package vn.paymentalert.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.paymentalert.app.R
import vn.paymentalert.app.ui.theme.LocalPaDark
import vn.paymentalert.app.ui.theme.PaLime

internal enum class PaTone { GREEN, BLUE, GOLD, ROSE }

@Composable
internal fun PaymentAlertTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 54.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            PaIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Quay lại", onBack)
        }
        Text(
            title, Modifier.weight(1f).semantics { heading() },
            style = if (onBack == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
        )
        actions()
    }
}

@Composable
internal fun PaIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(22.dp)) }
    }
}

@Composable
internal fun PrimaryButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
    ) { Text(label, textAlign = TextAlign.Center) }
}

@Composable
internal fun PaCard(
    modifier: Modifier = Modifier,
    padding: Dp = 17.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
internal fun PaHero(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = LocalPaDark.current
    val colors = if (dark) listOf(Color(0xFF286A58), Color(0xFF143B33))
        else listOf(Color(0xFF208B6F), Color(0xFF126052), Color(0xFF0A3B35))
    Box(modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.radialGradient(colors, Offset(size.width, size.height * .10f), size.width))
            val center = Offset(size.width - 10.dp.toPx(), 46.dp.toPx())
            for (radius in listOf(104.dp, 160.dp, 183.dp, 206.dp)) {
                drawCircle(PaLime.copy(alpha = if (radius <= 160.dp) .20f else .06f),
                    radius.toPx(), center, style = Stroke(1.dp.toPx()))
            }
        }
        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color.White) {
            Column(Modifier.fillMaxWidth().padding(19.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
        }
    }
}

@Composable
internal fun PaBadge(label: String, warning: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (warning) colors.tertiaryContainer else colors.primaryContainer,
        contentColor = if (warning) colors.onTertiaryContainer else colors.onPrimaryContainer,
        shape = CircleShape,
    ) {
        Text(label, Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun PaNotice(label: String, warning: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (warning) colors.tertiaryContainer else colors.primaryContainer,
        contentColor = if (warning) colors.onTertiaryContainer else colors.onSurface,
        shape = RoundedCornerShape(15.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(if (warning) Icons.Outlined.Warning else Icons.Outlined.Info, null, Modifier.size(19.dp))
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun PaIconTile(
    icon: ImageVector,
    tone: PaTone = PaTone.GREEN,
    size: Dp = 44.dp,
) {
    val dark = LocalPaDark.current
    val colors = MaterialTheme.colorScheme
    val (background, ink) = when (tone) {
        PaTone.GREEN -> colors.primaryContainer to colors.onPrimaryContainer
        PaTone.BLUE -> if (dark) Color(0xFF29485B) to Color(0xFFB9DEFF) else Color(0xFFE6EEF8) to Color(0xFF456D98)
        PaTone.GOLD -> if (dark) Color(0xFF54492A) to Color(0xFFFCE39E) else Color(0xFFFFF1DA) to Color(0xFF9A6728)
        PaTone.ROSE -> if (dark) Color(0xFF59343E) to Color(0xFFF5B9CC) else Color(0xFFFCEAEA) to Color(0xFFB24C51)
    }
    Box(Modifier.size(size).background(background, RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(if (size >= 60.dp) 31.dp else 22.dp), tint = ink)
    }
}

@Composable
internal fun QuickActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    tone: PaTone = PaTone.GREEN,
    highlighted: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalPaDark.current
    val background = when {
        !highlighted -> colors.surface
        dark -> Color(0xFF294E3D)
        else -> Color(0xFFE8F7E8)
    }
    Surface(
        onClick = onClick, modifier = modifier, shape = RoundedCornerShape(19.dp), color = background,
        border = BorderStroke(1.dp, colors.outlineVariant), contentColor = colors.onSurface,
    ) {
        Column(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 84.dp).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PaIconTile(icon, tone, 37.dp)
            Text(label, style = MaterialTheme.typography.titleSmall)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
        }
    }
}

internal fun bankLogoResource(bankId: String): Int? = when (bankId) {
    "vietcombank" -> R.drawable.pa_bank_vcb
    "mbbank" -> R.drawable.pa_bank_mb
    "techcombank" -> R.drawable.pa_bank_tcb
    "acb" -> R.drawable.pa_bank_acb
    "bidv" -> R.drawable.pa_bank_bidv
    else -> null
}

@Composable
internal fun PaBankLogo(bankId: String, size: Dp = 43.dp) {
    val logo = bankLogoResource(bankId)
    if (logo == null) {
        PaIconTile(Icons.Outlined.AccountBalance, size = size)
    } else {
        Image(
            painterResource(logo), null,
            Modifier.size(size).clip(CircleShape).background(Color.White), contentScale = ContentScale.Fit,
        )
    }
}

@Composable
internal fun EmptyState(message: String) {
    Text(
        message, Modifier.fillMaxWidth().padding(vertical = 12.dp),
        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
internal fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        PaNotice(message, warning = true)
        OutlinedButton(onClick = onRetry, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Thử lại") }
    }
}

@Composable
internal fun ConfirmHistoryExport(onDismiss: () -> Unit, onExport: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chia sẻ toàn bộ lịch sử?") },
        text = { Text("Tệp CSV chứa số tiền và mã tham chiếu đã lưu. Ứng dụng bạn chọn sẽ nhận dữ liệu này.") },
        confirmButton = { TextButton(onClick = { onDismiss(); onExport() }) { Text("Tiếp tục chia sẻ") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } },
    )
}
