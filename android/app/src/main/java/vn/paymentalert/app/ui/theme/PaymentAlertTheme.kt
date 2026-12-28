package vn.paymentalert.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val PaForest = Color(0xFF0C3D36)
internal val PaLime = Color(0xFFD5FA9A)
internal val WarningAmber = Color(0xFF925811)
internal val LocalPaDark = staticCompositionLocalOf { false }

private val LightColors = lightColorScheme(
    primary = Color(0xFF087F65), onPrimary = Color.White,
    primaryContainer = Color(0xFFE4F5EB), onPrimaryContainer = Color(0xFF087F65),
    secondary = Color(0xFF087F65), secondaryContainer = Color(0xFFCFF0DA),
    onSecondaryContainer = Color(0xFF067D5B),
    background = Color(0xFFF5F7F3), onBackground = Color(0xFF102D29),
    surface = Color.White, onSurface = Color(0xFF102D29),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF5F7F3), surfaceContainerHigh = Color(0xFFEFF2EE),
    surfaceContainerHighest = Color(0xFFE4EAE3),
    surfaceVariant = Color(0xFFEFF2EE), onSurfaceVariant = Color(0xFF627770),
    outline = Color(0xFF627770), outlineVariant = Color(0xFFE4EAE3),
    tertiary = WarningAmber, tertiaryContainer = Color(0xFFFFF0D4), onTertiaryContainer = WarningAmber,
    error = Color(0xFFB23C47), errorContainer = Color(0xFFFBEAEA), onErrorContainer = Color(0xFFB23C47),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FE5AD), onPrimary = Color(0xFF183426),
    primaryContainer = Color(0xFF284D3E), onPrimaryContainer = Color(0xFF8FE5AD),
    secondary = Color(0xFF8FE5AD), secondaryContainer = Color(0xFF2D5B43),
    onSecondaryContainer = Color(0xFFA8EDBD),
    background = Color(0xFF102722), onBackground = Color(0xFFF2F7F3),
    surface = Color(0xFF1A362F), onSurface = Color(0xFFF2F7F3),
    surfaceContainerLowest = Color(0xFF102722), surfaceContainerLow = Color(0xFF1A362F),
    surfaceContainer = Color(0xFF244638), surfaceContainerHigh = Color(0xFF284D3E),
    surfaceContainerHighest = Color(0xFF355148),
    surfaceVariant = Color(0xFF304B40), onSurfaceVariant = Color(0xFFA8C4B9),
    outline = Color(0xFFA8C4B9), outlineVariant = Color(0xFF355148),
    tertiary = Color(0xFFFFCE89), tertiaryContainer = Color(0xFF594127), onTertiaryContainer = Color(0xFFFFCE89),
    error = Color(0xFFFFD4D9), errorContainer = Color(0xFF58343B), onErrorContainer = Color(0xFFFFD4D9),
)

private val PaymentAlertTypography = Typography(
    headlineLarge = TextStyle(fontSize = 35.sp, lineHeight = 42.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
    headlineSmall = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp),
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.ExtraBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold),
)

@Composable
fun PaymentAlertTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPaDark provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = PaymentAlertTypography,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(13.dp),
                medium = RoundedCornerShape(17.dp), large = RoundedCornerShape(22.dp),
                extraLarge = RoundedCornerShape(27.dp),
            ),
            content = content,
        )
    }
}
