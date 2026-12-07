package com.example.core.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R

enum class ThemeMode {
    System,
    Light,
    Dark,
    Oled
}

@Immutable
data class TsColors(
    val bg: Color,
    val s1: Color,
    val s2: Color,
    val line: Color,
    val on: Color,
    val on2: Color,
    val pri: Color,
    val onPri: Color,
    val sec: Color,
    val glow: Color,
    val isDark: Boolean
) {
    val tonalBorder: Color get() = pri.copy(alpha = 0.28f)
    val speedPillBorder: Color get() = pri.copy(alpha = 0.30f)
    val greenPillBorder: Color get() = lerp(line, sec, 0.40f)
    val orangePillBorder: Color get() = lerp(line, pri, 0.40f)
}

val TsSuccessBadgeContent = Color(0xFF04210F)
val TsFailedRed = Color(0xFFFF5252)
val TsQrBackground = Color(0xFFFFFFFF)
val TsQrModule = Color(0xFF0B0D10)
val TsPlaceholder = Color(0xFF757575)

val TsDark = TsColors(
    bg = Color(0xFF141413),
    s1 = Color(0xFF1F1E1D),
    s2 = Color(0xFF2A2927),
    line = Color(0xFF343330),
    on = Color(0xFFFAF9F5),
    on2 = Color(0xFFB0AEA5),
    pri = Color(0xFFD97757),
    onPri = Color(0xFF141413),
    sec = Color(0xFF788C5D),
    glow = Color(0x24D97757),
    isDark = true
)

val TsOled = TsDark.copy(
    bg = Color(0xFF000000),
    s1 = Color(0xFF0A0C0F),
    s2 = Color(0xFF14181F),
    line = Color(0xFF1C222B)
)

val TsLight = TsColors(
    bg = Color(0xFFFAF9F5),
    s1 = Color(0xFFFFFFFF),
    s2 = Color(0xFFE8E6DC),
    line = Color(0xFFD1CFC5),
    on = Color(0xFF141413),
    on2 = Color(0xFF5E5D59),
    pri = Color(0xFFD97757),
    onPri = Color(0xFFFFFFFF),
    sec = Color(0xFF788C5D),
    glow = Color(0x1AD97757),
    isDark = false
)

object TsEasing {
    val Page = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f)
    val Pop = CubicBezierEasing(0.3f, 1.8f, 0.5f, 1f)
    val Lift = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)
    val CssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
}

@OptIn(ExperimentalTextApi::class)
private fun variableFont(resId: Int, weight: FontWeight): Font =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Font(
            resId = resId,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
        )
    } else {
        Font(resId = resId, weight = weight)
    }

val SpaceGroteskFamily: FontFamily = FontFamily(
    variableFont(R.font.space_grotesk, FontWeight.Normal),
    variableFont(R.font.space_grotesk, FontWeight.Medium),
    variableFont(R.font.space_grotesk, FontWeight.Bold)
)

val InterFamily: FontFamily = FontFamily(
    variableFont(R.font.inter, FontWeight.Normal),
    variableFont(R.font.inter, FontWeight.Medium),
    variableFont(R.font.inter, FontWeight.SemiBold)
)

fun tsStyle(
    f: FontFamily,
    w: FontWeight,
    size: Float,
    line: Float? = null,
    ls: Float = 0f,
    tnum: Boolean = false
): TextStyle = TextStyle(
    fontFamily = f,
    fontWeight = w,
    fontSize = size.sp,
    lineHeight = line?.sp ?: TextUnit.Unspecified,
    letterSpacing = ls.em,
    fontFeatureSettings = if (tnum) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None
    )
)

@Immutable
data class TsTypography(
    val greeting: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 38f, 39.9f, -0.02f),
    val tot: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 34f, 37.4f, 0f, tnum = true),
    val displayL: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 32f, 48f, -0.02f),
    val headline: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 28f, 42f, -0.02f),
    val titleDevice: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 26f, 39f, -0.02f),
    val titleIncoming: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 22f, 33f, -0.02f),
    val appBar: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 20f, 30f, -0.02f),
    val tile: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 18f, null, 0f),
    val input: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Medium, 18f, null, 0f),
    val inputSmall: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Medium, 16f, null, 0f),
    val totUnit: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Medium, 15f, null, 0f),
    val percent: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Medium, 15f, 22.5f, -0.02f),
    val basketTitle: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 15f, 22.5f, -0.02f),
    val url: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Medium, 15f, 22.5f, -0.02f),
    val section: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 14f, 18f, 0f),
    val stat: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 14f, 21f, -0.02f),
    val speed: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Bold, 13f, null, 0f, tnum = true),
    val fileSize: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Normal, 13f, 19.5f, -0.02f),
    val filePct: TextStyle = tsStyle(SpaceGroteskFamily, FontWeight.Normal, 12f, 18f, -0.02f),
    val body: TextStyle = tsStyle(InterFamily, FontWeight.Normal, 15f, 22.5f, 0f),
    val button: TextStyle = tsStyle(InterFamily, FontWeight.SemiBold, 15f, 22.5f, 0f),
    val cardTitle: TextStyle = tsStyle(InterFamily, FontWeight.Medium, 15f, 22.5f, 0f),
    val cardTitleStrong: TextStyle = tsStyle(InterFamily, FontWeight.SemiBold, 15f, 22.5f, 0f),
    val rowTitle: TextStyle = tsStyle(InterFamily, FontWeight.Medium, 14f, 21f, 0f),
    val caption: TextStyle = tsStyle(InterFamily, FontWeight.Normal, 13f, 19.5f, 0f),
    val captionSelected: TextStyle = tsStyle(InterFamily, FontWeight.SemiBold, 13f, 19.5f, 0f),
    val captionTnum: TextStyle = tsStyle(InterFamily, FontWeight.Normal, 13f, 19.5f, 0f, tnum = true),
    val rowSub: TextStyle = tsStyle(InterFamily, FontWeight.Normal, 12f, 18f, 0f),
    val pill: TextStyle = tsStyle(InterFamily, FontWeight.Medium, 12f, 18f, 0f),
    val sectionHint: TextStyle = tsStyle(InterFamily, FontWeight.Normal, 12f, null, 0f),
    val tileSub: TextStyle = tsStyle(InterFamily, FontWeight.Normal, 12f, 16.2f, 0f),
    val cellName: TextStyle = tsStyle(InterFamily, FontWeight.Medium, 11f, 16.5f, 0f),
    val cellSize: TextStyle = tsStyle(InterFamily, FontWeight.Normal, 11f, 16.5f, 0f),
    val nav: TextStyle = tsStyle(InterFamily, FontWeight.Normal, 11f, 16.5f, 0f),
    val navSelected: TextStyle = tsStyle(InterFamily, FontWeight.SemiBold, 11f, 16.5f, 0f)
)

val LocalTsColors = staticCompositionLocalOf { TsDark }
val LocalTsType = staticCompositionLocalOf { TsTypography() }
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun TurboSendTheme(
    themeMode: ThemeMode = ThemeMode.System,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val targetColors = when (themeMode) {
        ThemeMode.System -> if (systemDark) TsDark else TsLight
        ThemeMode.Light -> TsLight
        ThemeMode.Dark -> TsDark
        ThemeMode.Oled -> TsOled
    }

    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    val animatedBg = if (reducedMotion) {
        targetColors.bg
    } else {
        animateColorAsState(
            targetValue = targetColors.bg,
            animationSpec = tween(durationMillis = 400, easing = TsEasing.CssEase),
            label = "theme_bg"
        ).value
    }

    val resolvedColors = targetColors.copy(bg = animatedBg)
    val primaryContainer = resolvedColors.glow.compositeOver(resolvedColors.bg)

    val m3Scheme = if (resolvedColors.isDark) {
        darkColorScheme(
            primary = resolvedColors.pri,
            onPrimary = resolvedColors.onPri,
            primaryContainer = primaryContainer,
            onPrimaryContainer = resolvedColors.pri,
            secondary = resolvedColors.sec,
            onSecondary = TsSuccessBadgeContent,
            secondaryContainer = resolvedColors.s2,
            onSecondaryContainer = resolvedColors.sec,
            tertiary = resolvedColors.pri,
            onTertiary = resolvedColors.onPri,
            background = resolvedColors.bg,
            onBackground = resolvedColors.on,
            surface = resolvedColors.s1,
            onSurface = resolvedColors.on,
            surfaceVariant = resolvedColors.s2,
            onSurfaceVariant = resolvedColors.on2,
            surfaceContainerLowest = resolvedColors.bg,
            surfaceContainerLow = resolvedColors.s1,
            surfaceContainer = resolvedColors.s1,
            surfaceContainerHigh = resolvedColors.s2,
            surfaceContainerHighest = resolvedColors.s2,
            outline = resolvedColors.line,
            outlineVariant = resolvedColors.line,
            error = TsFailedRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = resolvedColors.pri,
            onPrimary = resolvedColors.onPri,
            primaryContainer = primaryContainer,
            onPrimaryContainer = resolvedColors.pri,
            secondary = resolvedColors.sec,
            onSecondary = Color.White,
            secondaryContainer = resolvedColors.s2,
            onSecondaryContainer = resolvedColors.sec,
            tertiary = resolvedColors.pri,
            onTertiary = resolvedColors.onPri,
            background = resolvedColors.bg,
            onBackground = resolvedColors.on,
            surface = resolvedColors.s1,
            onSurface = resolvedColors.on,
            surfaceVariant = resolvedColors.s2,
            onSurfaceVariant = resolvedColors.on2,
            surfaceContainerLowest = resolvedColors.bg,
            surfaceContainerLow = resolvedColors.s1,
            surfaceContainer = resolvedColors.s1,
            surfaceContainerHigh = resolvedColors.s2,
            surfaceContainerHighest = resolvedColors.s2,
            outline = resolvedColors.line,
            outlineVariant = resolvedColors.line,
            error = TsFailedRed,
            onError = Color.White
        )
    }

    val typography = remember { TsTypography() }

    CompositionLocalProvider(
        LocalTsColors provides resolvedColors,
        LocalTsType provides typography,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
