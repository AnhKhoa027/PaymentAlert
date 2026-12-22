package vn.paymentalert.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val MerchantGreen = Color(0xFF087F5B)
val SecondaryGreen = Color(0xFF16A34A)
val SoftGreenSurface = Color(0xFFE6F4EF)
val WarningAmber = Color(0xFFD97706)
private val ErrorRed = Color(0xFFDC2626)

private val LightColors = lightColorScheme(
    primary = MerchantGreen,
    onPrimary = Color.White,
    primaryContainer = SoftGreenSurface,
    onPrimaryContainer = Color(0xFF043D2B),
    secondary = SecondaryGreen,
    onSecondary = Color(0xFF052E16),
    secondaryContainer = SoftGreenSurface,
    onSecondaryContainer = Color(0xFF043D2B),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF111827),
    surface = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF0F3F2),
    surfaceContainerHigh = Color(0xFFE9EEEC),
    surfaceContainerHighest = Color(0xFFE4EAE7),
    onSurface = Color(0xFF111827),
    onSurfaceVariant = Color(0xFF6B7280),
    surfaceVariant = Color(0xFFE5E7EB),
    outline = Color(0xFF6B7280),
    outlineVariant = Color(0xFFE5E7EB),
    error = ErrorRed,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF032E20),
    primaryContainer = Color(0xFF0A4D37),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = SecondaryGreen,
    onSecondary = Color(0xFF052E16),
    secondaryContainer = Color(0xFF223A30),
    onSecondaryContainer = Color(0xFFD1FAE5),
    background = Color(0xFF101714),
    onBackground = Color(0xFFEDF5F0),
    surface = Color(0xFF19221E),
    surfaceContainerLowest = Color(0xFF101714),
    surfaceContainerLow = Color(0xFF19221E),
    surfaceContainer = Color(0xFF202A24),
    surfaceContainerHigh = Color(0xFF27342C),
    surfaceContainerHighest = Color(0xFF34443B),
    onSurface = Color(0xFFEDF5F0),
    onSurfaceVariant = Color(0xFFB6C5BD),
    surfaceVariant = Color(0xFF223A30),
    outline = Color(0xFF93A89C),
    outlineVariant = Color(0xFF34443B),
    error = Color(0xFFF87171),
)

private val PaymentAlertTypography = Typography(
    headlineLarge = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
)

@Composable
fun PaymentAlertTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = PaymentAlertTypography,
        content = content,
    )
}
