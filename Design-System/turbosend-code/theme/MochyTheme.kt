package com.turbosend.app.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Mochy Design System tokens adapted for TurboSend:
 * - Forced dark glass canvas (#000000 / #1A1A1A)
 * - Tight negative letter-spacing (-0.05em) on headings
 * - Smooth squircle-style rounded corners
 * - Spring-based press physics
 */
object MochyTokens {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF000000)
    val SurfaceVariant = Color(0xFF1A1A1A)
    val NavBarSurface = Color(0xFF121212)
    val GlassBorder = Color.White.copy(alpha = 0.08f)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB0B0B0)
    val AccentCoral = Color(0xFFD87A56)
    val OnAccentCoral = Color(0xFF1A100C)
    val IconContainer = Color(0xFF262626)

    val CardRadius = 20.dp
    val IconBoxRadius = 12.dp
}

private val MochyDarkColorScheme = darkColorScheme(
    primary = Color(0xFFE0E0E0),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF333333),
    onPrimaryContainer = Color.White,
    secondary = MochyTokens.TextSecondary,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF2C2C2C),
    onSecondaryContainer = Color.White,
    background = MochyTokens.Background,
    onBackground = MochyTokens.TextPrimary,
    surface = MochyTokens.Surface,
    onSurface = MochyTokens.TextPrimary,
    surfaceVariant = MochyTokens.SurfaceVariant,
    onSurfaceVariant = MochyTokens.TextPrimary,
)

private val MochyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.05).em,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.03).em,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.02).em,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

private val MochyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun TurboSendMochyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MochyDarkColorScheme,
        typography = MochyTypography,
        shapes = MochyShapes,
        content = content,
    )
}

/**
 * Mochy-style spring press scale for tactile cards.
 */
@Composable
fun Modifier.mochyPressScale(pressed: Boolean): Modifier {
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "mochyPressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
