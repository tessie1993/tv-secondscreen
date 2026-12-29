package com.samsungsecondscreen.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val ObsidianBg = Color(0xFF050811)
val MidnightBg = Color(0xFF080D1B)
val SlateSurface = Color(0xFF0F172A)
val SlateSurfaceElevated = Color(0xFF152038)
val SlateSurfaceHigh = Color(0xFF1A2847)
val ElectricBlue = Color(0xFF2F7CF6)
val ElectricIndigo = Color(0xFF4F46E5)
val SkyAccent = Color(0xFF38BDF8)
val CyanGlow = Color(0xFF22D3EE)
val EmeraldLive = Color(0xFF10B981)
val AmberWarn = Color(0xFFF59E0B)
val CoralError = Color(0xFFEF4444)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val HairlineBorder = Color(0xFF243352)

val PremiumCardGradient = Brush.verticalGradient(
    colors = listOf(Color(0xFF141E36), Color(0xFF0C1324))
)

val PremiumBorderBrush = Brush.verticalGradient(
    colors = listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.03f))
)

val PrimaryCtaGradient = Brush.horizontalGradient(
    colors = listOf(ElectricBlue, Color(0xFF2563EB), Color(0xFF0EA5E9))
)

val DisabledCtaGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFF1E293B), Color(0xFF1E293B))
)

private val SamsungDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF172D5E),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = SkyAccent,
    onSecondary = Color(0xFF031826),
    secondaryContainer = Color(0xFF0E3454),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = EmeraldLive,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = HairlineBorder,
    error = CoralError
)

private val SamsungPremiumTypography = Typography(
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.5.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    )
)

@Composable
fun SamsungSecondScreenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SamsungDarkColorScheme,
        typography = SamsungPremiumTypography,
        content = content
    )
}

/**
 * Elevated dark OLED glass card with subtle top-edge specular border.
 */
@Composable
fun PremiumGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    accentBorderColor: Color? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderModifier = if (accentBorderColor != null) {
        Modifier.border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(accentBorderColor.copy(alpha = 0.55f), accentBorderColor.copy(alpha = 0.14f))
            ),
            shape = shape
        )
    } else {
        Modifier.border(width = 1.dp, brush = PremiumBorderBrush, shape = shape)
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(PremiumCardGradient)
            .then(borderModifier)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Signature electric-sapphire-to-cyan gradient primary action button.
 */
@Composable
fun PremiumGradientButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fullWidth: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 13.dp),
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContentColor = TextSecondary
        ),
        modifier = modifier
    ) {
        val innerMod = if (fullWidth) Modifier.weight(1f) else Modifier
        Row(
            modifier = innerMod
                .clip(shape)
                .background(if (enabled) PrimaryCtaGradient else DisabledCtaGradient)
                .border(
                    width = 1.dp,
                    color = if (enabled) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.05f),
                    shape = shape
                )
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            content = content
        )
    }
}

/**
 * Subtle luminous telemetry dot (live emerald / standby amber) with concentric halo.
 */
@Composable
fun LuminousStatusDot(
    color: Color,
    size: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size + 8.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Frosted circular/squircle icon container with subtle colored halo.
 */
@Composable
fun PremiumIconWell(
    tint: Color,
    size: Dp = 44.dp,
    cornerRadius: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = 0.26f), tint.copy(alpha = 0.08f))
                )
            )
            .border(1.dp, tint.copy(alpha = 0.35f), shape),
        contentAlignment = Alignment.Center,
        content = content
    )
}
