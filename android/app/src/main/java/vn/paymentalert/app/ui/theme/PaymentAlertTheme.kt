package vn.paymentalert.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val PaGold = Color(0xFFFFD36B)
internal val PaGoldInk = Color(0xFF233326)
internal val PaSignalDot = Color(0xFFA7DE96)
internal val PaHeroText = Color(0xFFFFFDF6)
internal val PaHeroMuted = Color(0xFFC5DAD1)
internal val PaHeroStatus = Color(0xFFDBF0DA)
internal val PaHeroDashed = Color(0xFF9EB6A8)
internal val PaForest = Color(0xFF163E35)

// Kept as alias for any existing internal references to brand accent.
internal val PaLime = PaGold
internal val WarningAmber = Color(0xFF805E24)

@Immutable
internal data class PaExtendedColors(
    val isDark: Boolean,
    val accentGreen: Color,
    val buttonContainer: Color,
    val buttonContent: Color,
    val heroBg: Color,
    val heroBorder: Color?,
    val quickQrBg: Color,
    val quickQrBorder: Color,
    val quickQrInk: Color,
    val quickQrSub: Color,
    val planSymbolBg: Color,
    val planSymbolInk: Color,
    val avatarBg: Color,
    val avatarInk: Color,
    val infoBg: Color,
    val infoInk: Color,
    val warningBg: Color,
    val warningInk: Color,
    val warningBorder: Color,
    val offlineNoticeBg: Color,
    val offlineNoticeInk: Color,
    val badgeBg: Color,
    val badgeInk: Color,
    val badgeAmberBg: Color,
    val badgeAmberInk: Color,
    val badgeGrayBg: Color,
    val badgeGrayInk: Color,
    val sceneBg: Color,
    val sceneBorder: Color,
    val sceneFloatBg: Color,
    val sceneFloatInk: Color,
    val chartGrid: Color,
    val barInactive: Color,
    val barActive: Color,
    val progressTrack: Color,
    val qrDropBorder: Color,
    val rowNoticeBg: Color,
    val dangerBg: Color,
    val dangerInk: Color,
    val tileGoldBg: Color,
    val tileGoldInk: Color,
    val tileBlueBg: Color,
    val tileBlueInk: Color,
    val tileRoseBg: Color,
    val tileRoseInk: Color,
    val trialAccent: Color,
    val bankStateInk: Color,
)

private val LightExtended = PaExtendedColors(
    isDark = false,
    accentGreen = Color(0xFF0B6A5A),
    buttonContainer = Color(0xFF0B6A5A),
    buttonContent = Color.White,
    heroBg = Color(0xFF163E35),
    heroBorder = null,
    quickQrBg = Color(0xFFFFF5D9),
    quickQrBorder = Color(0xFFF1E8CC),
    quickQrInk = Color(0xFF25312D),
    quickQrSub = Color(0xFF71634A),
    planSymbolBg = Color(0xFFFFD36B),
    planSymbolInk = Color(0xFF3A3E29),
    avatarBg = Color(0xFFDDECE3),
    avatarInk = Color(0xFF0B6A5A),
    infoBg = Color(0xFFE9F1E8),
    infoInk = Color(0xFF355547),
    warningBg = Color(0xFFFEF1D0),
    warningInk = Color(0xFF735321),
    warningBorder = Color(0xFFF4E3BE),
    offlineNoticeBg = Color(0xFFFEF1D0),
    offlineNoticeInk = Color(0xFF513D21),
    badgeBg = Color(0xFFE8F1EC),
    badgeInk = Color(0xFF0B6A5A),
    badgeAmberBg = Color(0xFFFEF1D0),
    badgeAmberInk = Color(0xFF805E24),
    badgeGrayBg = Color(0xFFEBECE7),
    badgeGrayInk = Color(0xFF65746C),
    sceneBg = Color(0xFFE9EFE6),
    sceneBorder = Color(0xFFE0E7DD),
    sceneFloatBg = Color.White,
    sceneFloatInk = Color(0xFF25312D),
    chartGrid = Color(0xFFEAE9E2),
    barInactive = Color(0xFFB4CDBA),
    barActive = Color(0xFF0B6A5A),
    progressTrack = Color(0xFFDDE6DD),
    qrDropBorder = Color(0xFFB9CCBF),
    rowNoticeBg = Color(0xFFFFF1C8),
    dangerBg = Color(0xFFFBEAEA),
    dangerInk = Color(0xFFAD4242),
    tileGoldBg = Color(0xFFFAECD1),
    tileGoldInk = Color(0xFF926728),
    tileBlueBg = Color(0xFFEDF0ED),
    tileBlueInk = Color(0xFF3A655B),
    tileRoseBg = Color(0xFFF2EDE8),
    tileRoseInk = Color(0xFF90675B),
    trialAccent = Color(0xFF0B6A5A),
    bankStateInk = Color(0xFF805E24),
)

private val DarkExtended = PaExtendedColors(
    isDark = true,
    accentGreen = Color(0xFF9FDCBD),
    buttonContainer = Color(0xFF8DD3AF),
    buttonContent = Color(0xFF163E35),
    heroBg = Color(0xFF244B3C),
    heroBorder = Color(0xFF416752),
    quickQrBg = Color(0xFF3D462F),
    quickQrBorder = Color(0xFF5D6149),
    quickQrInk = Color(0xFFF7F3DD),
    quickQrSub = Color(0xFFD3C5A0),
    planSymbolBg = Color(0xFFFFD36B),
    planSymbolInk = Color(0xFF3A3E29),
    avatarBg = Color(0xFF3D6350),
    avatarInk = Color(0xFFC6E6CE),
    infoBg = Color(0xFF2F4C3E),
    infoInk = Color(0xFFD2EBDC),
    warningBg = Color(0xFF544326),
    warningInk = Color(0xFFFFEDC5),
    warningBorder = Color(0xFF715030),
    offlineNoticeBg = Color(0xFF544326),
    offlineNoticeInk = Color(0xFFFFEDC5),
    badgeBg = Color(0xFF345645),
    badgeInk = Color(0xFFB8E9CB),
    badgeAmberBg = Color(0xFF544326),
    badgeAmberInk = Color(0xFFFFDF9A),
    badgeGrayBg = Color(0xFF405349),
    badgeGrayInk = Color(0xFFC2D1C7),
    sceneBg = Color(0xFF2A4335),
    sceneBorder = Color(0xFF3C5747),
    sceneFloatBg = Color(0xFFEFF4E9),
    sceneFloatInk = Color(0xFF163E35),
    chartGrid = Color(0xFF3C5145),
    barInactive = Color(0xFF456C55),
    barActive = Color(0xFF9FDCBD),
    progressTrack = Color(0xFF3D5C47),
    qrDropBorder = Color(0xFF557363),
    rowNoticeBg = Color(0xFF465133),
    dangerBg = Color(0xFF58343B),
    dangerInk = Color(0xFFFFD4D9),
    tileGoldBg = Color(0xFF54492A),
    tileGoldInk = Color(0xFFFCE39E),
    tileBlueBg = Color(0xFF29485B),
    tileBlueInk = Color(0xFFB9DEFF),
    tileRoseBg = Color(0xFF59343E),
    tileRoseInk = Color(0xFFF5B9CC),
    trialAccent = Color(0xFF9FDCBD),
    bankStateInk = Color(0xFFE4C77D),
)

internal val LocalPaDark = staticCompositionLocalOf { false }
internal val LocalPaColors = staticCompositionLocalOf { LightExtended }

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B6A5A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8F1EC),
    onPrimaryContainer = Color(0xFF0B6A5A),
    secondary = Color(0xFF0B6A5A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8F1EC),
    onSecondaryContainer = Color(0xFF0B6A5A),
    background = Color(0xFFFAF9F5),
    onBackground = Color(0xFF25312D),
    surface = Color.White,
    onSurface = Color(0xFF25312D),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFFAF9F5),
    surfaceContainerHigh = Color(0xFFF3F2EC),
    surfaceContainerHighest = Color(0xFFE7E5DD),
    surfaceVariant = Color(0xFFEBECE7),
    onSurfaceVariant = Color(0xFF65746C),
    outline = Color(0xFF65746C),
    outlineVariant = Color(0xFFE7E5DD),
    tertiary = Color(0xFF805E24),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF1D0),
    onTertiaryContainer = Color(0xFF805E24),
    error = Color(0xFFAD4242),
    onError = Color.White,
    errorContainer = Color(0xFFFBEAEA),
    onErrorContainer = Color(0xFFAD4242),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8DD3AF),
    onPrimary = Color(0xFF163E35),
    primaryContainer = Color(0xFF304F3F),
    onPrimaryContainer = Color(0xFF9FDCBD),
    secondary = Color(0xFF9FDCBD),
    onSecondary = Color(0xFF163E35),
    secondaryContainer = Color(0xFF345645),
    onSecondaryContainer = Color(0xFF9FDCBD),
    background = Color(0xFF152922),
    onBackground = Color(0xFFF0F0E7),
    surface = Color(0xFF22382F),
    onSurface = Color(0xFFF0F0E7),
    surfaceContainerLowest = Color(0xFF152922),
    surfaceContainerLow = Color(0xFF22382F),
    surfaceContainer = Color(0xFF22382F),
    surfaceContainerHigh = Color(0xFF304F3F),
    surfaceContainerHighest = Color(0xFF3C5145),
    surfaceVariant = Color(0xFF304F3F),
    onSurfaceVariant = Color(0xFFB2C2B5),
    outline = Color(0xFFB2C2B5),
    outlineVariant = Color(0xFF3C5145),
    tertiary = Color(0xFFF5CF83),
    onTertiary = Color(0xFF3A3018),
    tertiaryContainer = Color(0xFF544326),
    onTertiaryContainer = Color(0xFFFFEDC5),
    error = Color(0xFFFFD4D9),
    onError = Color(0xFF58343B),
    errorContainer = Color(0xFF58343B),
    onErrorContainer = Color(0xFFFFD4D9),
)

private val PaymentAlertTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 39.sp, lineHeight = 42.sp, fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.4).sp, fontFeatureSettings = "tnum",
    ),
    headlineLarge = TextStyle(
        fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.3).sp, fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-0.8).sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-0.7).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold,
    ),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun PaymentAlertTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalPaDark provides darkTheme,
        LocalPaColors provides if (darkTheme) DarkExtended else LightExtended,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = PaymentAlertTypography,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(6.dp),
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(12.dp),
                large = RoundedCornerShape(15.dp),
                extraLarge = RoundedCornerShape(17.dp),
            ),
            content = content,
        )
    }
}
