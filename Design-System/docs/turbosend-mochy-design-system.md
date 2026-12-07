# Mochy Design System & TurboSend Implementation Guide

This document combines the **Mochy Music Design System** with the exact **TurboSend (`com.turbosend.app`)** Jetpack Compose implementation.

---

## 1. Core Design Tokens (`MochyTheme.kt`)

```kotlin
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
```

### Specular Glass Border & Surface Gradient
```kotlin
val glassBorderBrush = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.20f),
        Color.White.copy(alpha = 0.04f),
    ),
)

val glassSurfaceBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF1C1C1C).copy(alpha = 0.85f),
        Color(0xFF121212).copy(alpha = 0.90f),
    ),
)
```

---

## 2. Typography & Shapes

- **Tight Negative Tracking**: `-0.05.em` on `displaySmall` (`34.sp`, `SemiBold`), `-0.03.em` on `titleLarge` (`20.sp`, `SemiBold`), `-0.02.em` on `titleMedium` (`16.sp`, `Medium`).
- **Shapes**: `12.dp` (small), `20.dp` (medium), `24.dp` (large), `32.dp` (floating NavPill).

---

## 3. Spring Press Physics (`mochyPressScale`)

```kotlin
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
```

---

## 4. Ambient `HomeTopGlow` Backdrop

```kotlin
Box(
    modifier = Modifier
        .fillMaxWidth()
        .height(340.dp)
        .background(
            Brush.verticalGradient(
                colors = listOf(
                    MochyTokens.AccentCoral.copy(alpha = 0.22f),
                    MochyTokens.AccentCoral.copy(alpha = 0.06f),
                    Color.Transparent,
                ),
            ),
        ),
)
```

---

## 5. Floating `MochyFloatingNavPill`

```kotlin
Surface(
    modifier = modifier
        .fillMaxWidth()
        .height(64.dp),
    shape = RoundedCornerShape(32.dp),
    color = Color(0xFF161616).copy(alpha = 0.92f),
    border = BorderStroke(1.dp, glassBorderBrush),
    shadowElevation = 12.dp,
) {
    // NavPillItem uses animateColorAsState + spring() for active coral pill
}
```

---

## 6. Signature Mochy Components Applied in TurboSend

| Screen | File | Mochy Elements Applied |
| :--- | :--- | :--- |
| **Onboarding** | `TurboSendOnboardingScreen.kt` | Coral gradient icon badge, `HomeTopGlow`, 3 frosted glass feature cards, `mochyPressScale` CTA |
| **Home** | `TurboSendHomeScreen.kt` | `NEARBY • READY` status pill, coral/glass 2-column action cards, browser link card, `MochyFloatingNavPill` |
| **Send** | `TurboSendSendScreen.kt` | 2×2 glass picker grid (`File`, `Media`, `Folder`, `App`), animated `Files to send` queue, floating action bar |
| **Choose Device** | `TurboSendChooseDeviceScreen.kt` | `Canvas` pulsing coral radar rings, `SCANNING` pill, frosted nearby device cards |
| **Live Transfer** | `TurboSendTransferScreen.kt` | `Canvas` rounded `ProgressRing`, live MB/s header, `Transfer Complete` check state |
| **Receive** | `TurboSendReceiveScreen.kt` | `LISTENING` pill, `rememberInfiniteTransition` linear-gradient shimmer skeleton rows |
| **Web Share** | `TurboSendWebShareScreen.kt` | `LIVE` pill, frosted QR card, `Copy Link` + `TopToast` |
| **Settings** | `TurboSendSettingsScreen.kt` | Grouped glass sections (`PROFILE`, `PREFERENCES`, `ABOUT`), `ModalBottomSheet` editors, `SharedPreferences` persistence |
