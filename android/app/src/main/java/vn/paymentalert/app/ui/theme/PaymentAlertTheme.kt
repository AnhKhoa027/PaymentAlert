package vn.paymentalert.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MerchantGreen = Color(0xFF087F5B)
val SecondaryGreen = Color(0xFF16A34A)
val SoftGreenSurface = Color(0xFFE6F4EF)
val WarningAmber = Color(0xFFB45309)
val ErrorRed = Color(0xFFB91C1C)

private val LightColors = lightColorScheme(
    primary = MerchantGreen,
    onPrimary = Color.White,
    primaryContainer = SoftGreenSurface,
    onPrimaryContainer = Color(0xFF043D2B),
    secondary = SecondaryGreen,
    onSecondary = Color.White,
    background = Color(0xFFF6F8F7),
    onBackground = Color(0xFF121816),
    surface = Color.White,
    onSurface = Color(0xFF121816),
    error = ErrorRed,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF032E20),
    primaryContainer = Color(0xFF0A4D37),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = SecondaryGreen,
    onSecondary = Color.White,
    background = Color(0xFF0D1412),
    onBackground = Color(0xFFE8F1ED),
    surface = Color(0xFF15201D),
    onSurface = Color(0xFFE8F1ED),
    error = Color(0xFFF87171),
)

@Composable
fun PaymentAlertTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
