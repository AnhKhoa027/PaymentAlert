package vn.paymentalert.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.paymentalert.app.R
import vn.paymentalert.app.ui.theme.LocalPaColors
import vn.paymentalert.app.ui.theme.PaGold
import vn.paymentalert.app.ui.theme.PaGoldInk
import vn.paymentalert.app.ui.theme.PaHeroDashed
import vn.paymentalert.app.ui.theme.PaHeroText

internal enum class PaTone { GREEN, BLUE, GOLD, ROSE }
internal enum class PaBadgeTone { GREEN, AMBER, GRAY, HERO }

@Composable
internal fun isCompactWidth(): Boolean = LocalConfiguration.current.screenWidthDp <= 360

@Composable
internal fun screenHorizontalPadding(): Dp = if (isCompactWidth()) 16.dp else 18.dp

/**
 * Official Payment Alert transparent logo.
 * Strictly NO background, NO border, NO shadow, NO white square, NO clip, NO tint.
 */
@Composable
internal fun PaymentAlertLogo(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(R.drawable.payment_alert_logo),
        contentDescription = "Payment Alert",
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit,
    )
}

/**
 * Official Counter Motion Final wordmark: transparent logo (40dp) + 9dp gap + "Payment Alert".
 */
@Composable
internal fun PaWordmark(
    modifier: Modifier = Modifier,
    logoSize: Dp = 40.dp,
    compact: Boolean = isCompactWidth(),
    logoModifier: Modifier = Modifier,
    haloAlpha: Float = 0f,
    haloScale: Float = 1f,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(logoSize),
            contentAlignment = Alignment.Center,
        ) {
            if (haloAlpha > 0.01f) {
                Box(
                    Modifier
                        .size(logoSize + 6.dp)
                        .graphicsLayer {
                            alpha = haloAlpha
                            scaleX = haloScale
                            scaleY = haloScale
                        }
                        .border(2.dp, PaGold, CircleShape),
                )
            }
            PaymentAlertLogo(size = logoSize, modifier = logoModifier)
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = "Payment Alert",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = if (compact) 19.sp else 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.45).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Immutable Home / Home-offline header geometry:
 * - Logo 40x40dp, gap 9dp (ALL widths including 320dp), "Payment Alert" 20sp/19sp
 * - Avatar circle 40x40dp inside 48x48dp touch target, vertically centered with logo
 */
@Composable
internal fun PaBrandHeader(
    accountName: String?,
    accountPhotoUrl: String?,
    onAccount: () -> Unit,
    modifier: Modifier = Modifier,
    logoModifier: Modifier = Modifier,
    haloAlpha: Float = 0f,
    haloScale: Float = 1f,
) {
    val compact = isCompactWidth()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PaWordmark(
            modifier = Modifier.weight(1f),
            logoSize = 40.dp,
            compact = compact,
            logoModifier = logoModifier,
            haloAlpha = haloAlpha,
            haloScale = haloScale,
        )
        Spacer(Modifier.width(4.dp))
        val avatarLabel = if (!accountName.isNullOrBlank()) "Tài khoản $accountName" else "Tài khoản"
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onAccount)
                .semantics { contentDescription = avatarLabel },
            contentAlignment = Alignment.Center,
        ) {
            PaAvatar(
                photoUrl = accountPhotoUrl,
                displayName = accountName,
                size = 40.dp,
            )
        }
    }
}

/**
 * Real Google profile avatar when available, otherwise clean circular initials ("PA" fallback).
 */
@Composable
internal fun PaAvatar(
    photoUrl: String?,
    displayName: String?,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val paColors = LocalPaColors.current
    var bitmap by remember(photoUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(photoUrl) {
        bitmap = loadGoogleAvatarBitmap(photoUrl)
    }
    val loaded = bitmap
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(paColors.avatarBg),
        contentAlignment = Alignment.Center,
    ) {
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(size).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = userInitials(displayName),
                color = paColors.avatarInk,
                fontSize = if (size >= 48.dp) 16.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/**
 * P24 Top bar: 54dp height, bottom hairline divider, 42dp bordered back button (48dp hit target),
 * 18sp bold title, optional bordered tool button.
 */
@Composable
internal fun PaymentAlertTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val hPad = screenHorizontalPadding()
    Column(Modifier.fillMaxWidth().background(colors.background)) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 54.dp)
                .padding(horizontal = hPad, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                PaIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Quay lại", onBack)
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f).semantics { heading() },
                style = if (onBack == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            actions()
        }
        if (onBack != null) {
            HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
        }
    }
}

/**
 * P24 Icon button: transparent background, 1dp hairline border, 11dp radius, 48dp hit target.
 */
@Composable
internal fun PaIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(48.dp)
            .paPressScale(interactionSource)
            .clip(RoundedCornerShape(11.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(bounded = true),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(20.dp), tint = colors.onBackground)
        }
    }
}

@Composable
internal fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    val paColors = LocalPaColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = paColors.buttonContainer,
            contentColor = paColors.buttonContent,
            disabledContainerColor = MaterialTheme.colorScheme.outlineVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
            .paPressScale(interactionSource),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun PaSecondaryButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.surface,
            contentColor = colors.onSurface,
        ),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
            .paPressScale(interactionSource),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun PaSoftButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    val paColors = LocalPaColors.current
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primaryContainer,
            contentColor = paColors.accentGreen,
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
            .paPressScale(interactionSource),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun PaDangerButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    val paColors = LocalPaColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = paColors.dangerBg,
            contentColor = paColors.dangerInk,
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
            .paPressScale(interactionSource),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun PaHeroButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PaGold,
            contentColor = PaGoldInk,
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .paPressScale(interactionSource),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
internal fun PaCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            Modifier.padding(padding),
            verticalArrangement = if (padding == 0.dp) Arrangement.Top else Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/**
 * Flat full-width divider list (no rounded card border around rows), matching P24 `.ledger` & `.flat-list`.
 */
@Composable
internal fun PaFlatList(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().background(colors.surface)) {
        HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
        content()
        HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
    }
}

/**
 * P24 solid forest hero container (#163E35 light, #244B3C + #416752 border dark).
 * NO gradients, NO blobs, NO glow, NO concentric circles.
 */
@Composable
internal fun PaHero(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val paColors = LocalPaColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        color = paColors.heroBg,
        border = paColors.heroBorder?.let { BorderStroke(1.dp, it) },
        contentColor = PaHeroText,
    ) {
        CompositionLocalProvider(LocalContentColor provides PaHeroText) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun PaDashedDivider(
    color: Color = PaHeroDashed,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()), 0f),
        )
    }
}

/**
 * P24 Ticket card with 5dp left accent bar (trial / plan summary).
 */
@Composable
internal fun PaTrialTicket(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val paColors = LocalPaColors.current
    val colors = MaterialTheme.colorScheme
    val accent = paColors.trialAccent
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = accent,
                        topLeft = Offset.Zero,
                        size = Size(5.dp.toPx(), size.height),
                    )
                }
                .padding(start = 21.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
internal fun PaProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 5.dp,
    fillColor: Color = LocalPaColors.current.accentGreen,
) {
    val paColors = LocalPaColors.current
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(3.dp))
            .background(paColors.progressTrack),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(height)
                .clip(RoundedCornerShape(3.dp))
                .background(fillColor),
        )
    }
}

@Composable
internal fun PaBadge(
    label: String,
    warning: Boolean = false,
    tone: PaBadgeTone? = null,
    dot: Boolean = false,
    maxLines: Int = 1,
) {
    val paColors = LocalPaColors.current
    val resolved = tone ?: if (warning) PaBadgeTone.AMBER else PaBadgeTone.GREEN
    val (bg, fg) = when (resolved) {
        PaBadgeTone.GREEN -> paColors.badgeBg to paColors.badgeInk
        PaBadgeTone.AMBER -> paColors.badgeAmberBg to paColors.badgeAmberInk
        PaBadgeTone.GRAY -> paColors.badgeGrayBg to paColors.badgeGrayInk
        PaBadgeTone.HERO -> Color.White.copy(alpha = 0.14f) to Color(0xFFF2FFE9)
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(6.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dot) {
                Box(Modifier.size(7.dp).background(fg, CircleShape))
            }
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = maxLines)
        }
    }
}

@Composable
internal fun PaNotice(
    label: String,
    warning: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val paColors = LocalPaColors.current
    val bg = if (warning) paColors.warningBg else paColors.infoBg
    val ink = if (warning) paColors.warningInk else paColors.infoInk
    val border = if (warning) BorderStroke(1.dp, paColors.warningBorder) else null
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bg,
        contentColor = ink,
        shape = RoundedCornerShape(10.dp),
        border = border,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(13.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                if (warning) Icons.Outlined.Warning else Icons.Outlined.Info,
                null,
                Modifier.size(18.dp).padding(top = 1.dp),
                tint = ink,
            )
            Text(label, style = MaterialTheme.typography.bodySmall, color = ink, lineHeight = 18.sp)
        }
    }
}

@Composable
internal fun PaIconTile(
    icon: ImageVector,
    tone: PaTone = PaTone.GREEN,
    size: Dp = 38.dp,
    transparent: Boolean = false,
    cornerRadius: Dp = 10.dp,
) {
    val paColors = LocalPaColors.current
    val colors = MaterialTheme.colorScheme
    val (bg, ink) = when (tone) {
        PaTone.GREEN -> colors.primaryContainer to paColors.accentGreen
        PaTone.BLUE -> paColors.tileBlueBg to paColors.tileBlueInk
        PaTone.GOLD -> paColors.tileGoldBg to paColors.tileGoldInk
        PaTone.ROSE -> paColors.tileRoseBg to paColors.tileRoseInk
    }
    Box(
        Modifier
            .size(size)
            .then(if (transparent) Modifier else Modifier.background(bg, RoundedCornerShape(cornerRadius))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            null,
            Modifier.size(if (size >= 56.dp) 30.dp else 21.dp),
            tint = if (transparent) paColors.accentGreen else ink,
        )
    }
}

/**
 * P24 flat setup scene (#E9EFE6 light / #2A4335 dark, 17dp radius, hairline border).
 * Strictly NO concentric rings, NO sparkles, NO gradients.
 */
@Composable
internal fun PaSetupScene(
    icon: ImageVector,
    label: String,
    wave: Boolean = false,
    height: Dp = 168.dp,
) {
    val paColors = LocalPaColors.current
    Surface(
        modifier = Modifier.fillMaxWidth().height(height),
        shape = RoundedCornerShape(17.dp),
        color = paColors.sceneBg,
        border = BorderStroke(1.dp, paColors.sceneBorder),
    ) {
        Box(Modifier.fillMaxWidth().padding(16.dp)) {
            Surface(
                modifier = Modifier.size(65.dp).align(Alignment.Center),
                shape = RoundedCornerShape(17.dp),
                color = if (paColors.isDark) MaterialTheme.colorScheme.surface else Color.White,
                border = BorderStroke(1.dp, paColors.sceneBorder),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(31.dp), tint = paColors.accentGreen)
                }
            }
            Surface(
                modifier = Modifier.align(Alignment.BottomEnd),
                shape = RoundedCornerShape(12.dp),
                color = paColors.sceneFloatBg,
                border = BorderStroke(1.dp, paColors.sceneBorder),
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.CheckCircle, null, Modifier.size(17.dp), tint = paColors.accentGreen)
                    Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = paColors.sceneFloatInk)
                }
            }
        }
    }
}

@Composable
internal fun PaPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val paColors = LocalPaColors.current
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 40.dp),
        shape = RoundedCornerShape(7.dp),
        color = if (selected) paColors.buttonContainer else Color.Transparent,
        border = BorderStroke(1.dp, if (selected) paColors.buttonContainer else colors.outlineVariant),
    ) {
        Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(
                label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) paColors.buttonContent else colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun PaSectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val paColors = LocalPaColors.current
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (actionLabel != null && onAction != null) {
            Row(
                Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(actionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = paColors.accentGreen)
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(15.dp), tint = paColors.accentGreen)
            }
        }
    }
}

@Composable
internal fun PaListRow(
    title: String,
    subtitle: String? = null,
    leading: @Composable () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    showChevron: Boolean = onClick != null && trailing == null,
    backgroundColor: Color = Color.Transparent,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .background(backgroundColor)
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier,
            )
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        trailing?.invoke()
        if (showChevron) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = colors.onSurfaceVariant,
            )
        }
    }
}

/**
 * Official real bank logo mapping strictly by BankRegistry.bankId.
 * Zero abbreviation fallback, zero recoloring, zero cropping.
 */
internal fun bankLogoResource(bankId: String): Int? = when (bankId) {
    "vietcombank" -> R.drawable.pa_bank_vcb
    "mbbank" -> R.drawable.pa_bank_mb
    "techcombank" -> R.drawable.pa_bank_tcb
    "acb" -> R.drawable.pa_bank_acb
    "bidv" -> R.drawable.pa_bank_bidv
    else -> null
}

@Composable
internal fun PaBankLogo(bankId: String, size: Dp = 36.dp) {
    val logo = bankLogoResource(bankId)
    if (logo == null) {
        PaIconTile(Icons.Outlined.AccountBalance, size = size, cornerRadius = size / 2)
    } else {
        Image(
            painter = painterResource(logo),
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
internal fun EmptyState(
    message: String,
    icon: ImageVector? = null,
    title: String? = null,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) {
            PaIconTile(icon, size = 54.dp, cornerRadius = 13.dp)
        }
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
        Text(
            message,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
internal fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PaNotice(message, warning = true)
        PaSecondaryButton("Thử lại", onRetry)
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
