# Mochy Music — Complete Design System (Extracted from APK)

> **Source**: `C:\Users\JISHNU PG\Videos\Localsend\Mochy-Music` (`com.mochy.mochymusic`, v10.0.0 build#1316)  
> **Stack**: Kotlin 2.3.10 · Jetpack Compose 1.10.2 · Material 3 `1.5.0-alpha18` · MaterialKolor `4.1.1` · AndroidX Palette

---

## 1. Color System & Dynamic Album-Art Extraction (`Theme.kt`)

Mochy enforces a dark-glass canvas (`ForceDarkTheme = true`) so white typography, translucent glass cards, and album-art gradients remain high-contrast.

### Base Dark Color Scheme
```kotlin
val DefaultThemeColor = Color(0xFF8E8E8E)
const val ForceDarkTheme = true

darkColorScheme(
    primary = Color(0xFFE0E0E0),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF333333),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFB0B0B0),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF2C2C2C),
    onSecondaryContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = Color.White,
    surfaceTint = Color.Black
)
```

### Album-Art Color & Gradient Extraction
```kotlin
fun Bitmap.extractThemeColor(): Color {
    val colorsToPopulation = Palette.from(this)
        .maximumColorCount(8)
        .generate()
        .swatches
        .associate { it.rgb to it.population }
    val rankedColors = Score.score(colorsToPopulation)
    return Color(rankedColors.first())
}

fun Bitmap.extractGradientColors(): List<Color> {
    val extractedColors = Palette.from(this)
        .maximumColorCount(64)
        .generate()
        .swatches
        .associate { it.rgb to it.population }

    val orderedColors = Score.score(extractedColors, 2, 0xff4285f4.toInt(), true)
        .sortedByDescending { Color(it).luminance() }

    return if (orderedColors.size >= 2)
        listOf(Color(orderedColors[0]), Color(orderedColors[1]))
    else
        listOf(Color(0xFF595959), Color(0xFF0D0D0D))
}
```

---

## 2. Typography & Role-Based Font System (`Type.kt`)

- **Bundled Fonts**: `BundledInter` (`inter_thin` → `inter_bold`, plus `inter_extrabold` override) and `BundledBbhBartle` (`bbh_bartle_regular`).
- **Global Defaults**: `FontWeight.SemiBold`, `letterSpacing = (-0.05).em`.
- **Role Caching (`RoleTextStyle`)**: Caches `FontRole.HEADING`, `FontRole.SUBHEADING`, and `FontRole.GLOBAL` without allocating on recomposition.

```kotlin
private val GlobalFontWeight = FontWeight.SemiBold
private val GlobalLetterSpacing = (-0.05).em

internal val BundledInter = FontFamily(
    Font(R.font.inter_thin, FontWeight.Thin),
    Font(R.font.inter_extralight, FontWeight.ExtraLight),
    Font(R.font.inter_light, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)
```

---

## 3. Shapes (`Theme.kt`, `SmoothCornerShape.kt`)

```kotlin
private val DefaultShapes = Shapes()

private val SquareShapes = Shapes(
    extraSmall = RoundedCornerShape(0),
    small = RoundedCornerShape(0),
    medium = RoundedCornerShape(0),
    large = RoundedCornerShape(0),
    extraLarge = RoundedCornerShape(0),
)
```
- `LookShapes.square` switches all Material shapes to `0.dp` for retro/terminal looks; `SmoothCornerShape.kt` provides continuous squircle corners.

---

## 4. Glassmorphism, Blur & Shader Engine (`GlassKit.kt`, `AgslShader.kt`)

- **AGSL Runtime Shaders (API 33+)**: `AgslShader.kt` & `AgslTranspiler.kt`
- **OpenGL ES Fallback (Legacy)**: `GlFallbackEngine.kt` & `GlFallbackSurfaces.kt`
- **RenderNode Backdrop Recording (API 29+)**:

```kotlin
@Stable
class GlassState {
    var renderNode by mutableStateOf<Any?>(null)
    var rootPosition by mutableStateOf(Offset.Zero)
    internal var drawGeneration: Long = 0L
    internal val fallbackReaders = mutableIntStateOf(0)

    fun discard() {
        val node = renderNode ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) glassNodeDiscard(node)
    }
}
```
- **Blur Components**: `FrostedGlass.kt`, `ModuleGlass.kt`, `ProgressiveBlur.kt`, `BlurEffectCache.kt`, `OnlineBlur.kt`, `SoftBlur.kt`, `BackdropBlurTransformation.kt`, `SeamBlur.kt`.

---

## 5. Motion, Animations & Transitions (`AppMotion.kt`)

- **Global Speed Scale**: `AnimationSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)` synced with Android's `ANIMATOR_DURATION_SCALE`:

```kotlin
object AppMotion {
    var enabled by mutableStateOf(true)
    var speed by mutableFloatStateOf(1f)
    private var _elementBlur by mutableStateOf(true)
    var elementBlur: Boolean
        get() = _elementBlur && !LookTheme.noBlur
        set(value) { _elementBlur = value }

    private var systemScale by mutableFloatStateOf(1f)

    val durationScale: MotionDurationScale = object : MotionDurationScale {
        override val scaleFactor: Float
            get() = if (!enabled) 0f else systemScale / speed.coerceAtLeast(0.1f)
    }
}
```

- **Navigation Transitions**: `motionEnter` / `motionExit` / `defaultMotionEnter` / `defaultMotionExit` (supports `FlickerEnter` / `FlickerExit`).
- **Signature Animations**:
  - `MorphingCover.kt` & `MorphingSongInfo.kt` (`AnimatedContent`, `animateFloatAsState`, `animateDpAsState`, `asComposeRenderEffect`)
  - `LikeBurst.kt` (`Canvas` particle burst + `spring()` + `HapticFeedbackType`)
  - `OdometerText.kt`, `RubberBand.kt`, `Press3D.kt`, `DeviceTilt.kt`, `PageWipe.kt`, `ContainerTransform.kt`, `SharedElementTransition.kt`

---

## 6. Component Inventory
- **Sliders**: `SquigglySlider.kt`, `WavySlider.kt`, `BigSeekBar.kt`, `SeekBarStyles.kt`, `PlayerSlider.kt`, `VolumeSlider.kt`
- **Lyrics**: `LyricsV2.kt`, `MochyLyrics.kt`, `MetroLyrics.kt`, `LyricsGlowLine.kt`, `LyricsSoftLight.kt`, `LyricsStagger.kt`, `LyricsInterludeDots.kt`, `MiniLyricsTicker.kt`, `TerminalLyricsScreen.kt`
- **Navigation & Chrome**: `AppNavigation.kt`, `NavPill.kt`, `ModuleNavBar.kt`, `WideBar.kt`, `HideOnScrollFAB.kt`
- **Carousels & Cards**: `HeroCarousel.kt`, `SongCarousel.kt`, `PlaylistCoverCarousel.kt`, `HomeCards.kt`, `SpeedDialHero.kt`, `RewrapHero.kt`
- **Overlays & Badges**: `BottomSheet.kt`, `PopupSheet.kt`, `GridMenu.kt`, `TopToast.kt`, `PlayingIndicator.kt`, `AudioFormatBadge.kt`, `BetaBadge.kt`
