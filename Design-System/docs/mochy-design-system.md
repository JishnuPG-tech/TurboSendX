# Mochy Music — Complete Design System Specification

> **Source**: `C:\Users\JISHNU PG\Videos\Localsend\Mochy-Music` (`com.mochy.mochymusic`, v10.0.0 build#1316)  
> **Stack**: Kotlin 2.3.10 · Jetpack Compose 1.10.2 · Material 3 (`1.5.0-alpha18`) · MaterialKolor `4.1.1` · AndroidX Palette

---

## 1. Design Philosophy & UX Architecture
Mochy Music is built around a **dark-glass, artwork-driven** aesthetic:
- **Forced Dark Canvas**: `ForceDarkTheme = true` in `Theme.kt` pins the app to dark mode so white typography, translucent glass cards, and vibrant album-art gradients maintain high contrast without light-modewashed-out states.
- **Tactile & Fluid**: Every interaction is backed by spring physics, custom touch indications (`FlickerTap`), optional 3D press depth (`Press3D`), gyroscope tilt parallax (`DeviceTilt`), and haptic feedback (`HapticFeedbackType`).
- **Modular "Looks"**: The UI can morph between distinct player/app skins (`flagship`, `studio`, `ipod`, `bedside`, `video`, `styles`) via `ActiveSkin.theme` and `LookTheme`.

---

## 2. Color System & Dynamic Theming

### Base Dark Palette (`Theme.kt`)
| Token | Hex / Value | Role |
| :--- | :--- | :--- |
| `primary` | `#FFE0E0E0` | Primary interactive accents |
| `onPrimary` | `#000000` | Text/icons on primary |
| `primaryContainer` | `#333333` | Elevated primary containers |
| `onPrimaryContainer` | `#FFFFFF` | Text/icons on primary containers |
| `secondary` | `#B0B0B0` | Secondary accents |
| `secondaryContainer` | `#2C2C2C` | Secondary containers |
| `background` / `surface` | `#000000` | True black canvas |
| `onBackground` / `onSurface` | `#FFFFFF` | Primary text |
| `surfaceVariant` | `#1A1A1A` | Subtle card/panel elevation |
| `pureBlack` | `#000000` | AMOLED pure-black override |

### Dynamic Album-Art Extraction
- **`extractThemeColor()`**: Uses `androidx.palette.graphics.Palette` (max 8 colors) + `com.materialkolor.score.Score` to pick the highest-scoring dominant accent color from cover art.
- **`extractGradientColors()`**: Extracts up to 64 swatches, scores top 2 colors sorted by luminance, and falls back to `listOf(Color(0xFF595959), Color(0xFF0D0D0D))`.
- **Gradient & Tint Helpers**: `AlbumGradient.kt`, `CoverTint.kt`, `HomeTopGlow.kt`, `ArtworkPalette.kt`, `PlayerColorExtractor.kt`, `PlayerSliderColors.kt`.

---

## 3. Typography & Font System (`Type.kt`, `AppFonts.kt`)
- **Primary Font**: **Bundled Inter** (`inter_thin` through `inter_bold`, plus `inter_extrabold` when `InterBoldOverride` is enabled).
- **Display / Accent Font**: **BBH Bartle** (`bbh_bartle_regular.ttf` via `BundledBbhBartle`).
- **Custom Fonts**: `FontMetadataParser.kt` & `FontFileInput.kt` allow importing user-provided `.ttf`/`.otf` fonts.
- **Role-Based Caching (`RoleTextStyle`)**:
  - `FontRole.HEADING` (default `FontWeight.SemiBold`, `letterSpacing = -0.05.em`)
  - `FontRole.SUBHEADING`
  - `FontRole.GLOBAL`
- **Look Override**: `LookFont.family` dynamically swaps Inter across the app when a skin/look specifies its own typeface.

---

## 4. Shapes & Surfaces
- **Default Shapes**: Standard Material 3 rounded shapes (`DefaultShapes`).
- **Smooth Corners**: `SmoothCornerShape.kt` provides iOS-style continuous squircle corners.
- **Square Mode**: `LookShapes.square` swaps all `Shapes` (`extraSmall` through `extraLarge`) to `RoundedCornerShape(0)` for retro/brutalist looks (e.g., iPod/Terminal).

---

## 5. Glassmorphism, Blur & Shader Engine
- **AGSL Runtime Shaders (Android 13+)**: `AgslShader.kt` & `AgslTranspiler.kt` compile and run custom AGSL fragment shaders.
- **OpenGL ES Fallback (Android 10–12 / legacy)**: `GlFallbackEngine.kt` & `GlFallbackSurfaces.kt` provide hardware-accelerated fallback surfaces.
- **RenderNode Glass (`GlassKit.kt`)**:
  - Uses `android.graphics.RenderNode` (`GlassRoot`) on API 29+ to record the backdrop display list once and sample it for frosted glass panels (`FrostedGlass.kt`, `ModuleGlass.kt`).
  - Automatically calls `discardDisplayList()` when hidden to reclaim GPU textures.
- **Blur Variants**: `ProgressiveBlur.kt` (gradient-masked blur), `BlurEffectCache.kt`, `OnlineBlur.kt`, `SoftBlur.kt`, `BackdropBlurTransformation.kt`, `SeamBlur.kt`.

---

## 6. Motion, Animations & Transitions (`AppMotion.kt`)
- **Global Motion Scale**: `AppMotion.durationScale` (`MotionDurationScale`) respects Android's `ANIMATOR_DURATION_SCALE` and multiplies by user-configurable `AnimationSpeeds` (`0.5x`, `0.75x`, `1x`, `1.25x`, `1.5x`, `1.75x`, `2x`).
- **Element Blur Toggle**: `AppMotion.elementBlur` toggles motion blur on lyric lines, title morphs, menus, and page wipes independently of glass blur.
- **Navigation Transitions**:
  - `motionEnter` / `motionExit` / `defaultMotionEnter` / `defaultMotionExit`
  - Supports `FlickerEnter` / `FlickerExit` for retro/flicker themes, or `EnterTransition.None` when animations are disabled.
- **Signature Animations**:
  - **Morphing Player**: `MorphingCover.kt` & `MorphingSongInfo.kt` (`AnimatedContent`, `animateFloatAsState`, `animateDpAsState`, `asComposeRenderEffect`).
  - **Particle & Spring Micro-interactions**: `LikeBurst.kt` (`Animatable`, `spring()`, `Canvas` particle bursts + `HapticFeedbackType`), `OdometerText.kt` (rolling digits), `RubberBand.kt` (overscroll physics).
  - **Screen Transitions**: `ContainerTransform.kt`, `SharedElementTransition.kt`, `PageWipe.kt`, `PlayerPageTransition.kt`, `LookTransitionGlitch.kt`, `SplashScreenExit.kt`.
  - **3D & Sensor**: `Press3D.kt`, `DeviceTilt.kt`, `TouchFeedback.kt` (`FlickerTap`).

---

## 7. Core UI Components & Visual Elements
- **Sliders & Seekbars**: `SquigglySlider.kt`, `WavySlider.kt`, `BigSeekBar.kt`, `SeekBarStyles.kt`, `PlayerSlider.kt`, `VolumeSlider.kt`.
- **Lyrics System**: `LyricsV2.kt`, `MochyLyrics.kt`, `MetroLyrics.kt`, `LyricsGlowLine.kt`, `LyricsSoftLight.kt`, `LyricsStagger.kt`, `LyricsInterludeDots.kt`, `MiniLyricsTicker.kt`, `TerminalLyricsScreen.kt`, `LyricsImageCard.kt`.
- **Navigation & Chrome**: `AppNavigation.kt`, `NavPill.kt`, `ModuleNavBar.kt`, `ModuleNavBarMotion.kt`, `WideBar.kt`, `HideOnScrollFAB.kt`, `PinnedBottomScaffold.kt`.
- **Carousels & Hero Cards**: `HeroCarousel.kt`, `SongCarousel.kt`, `PlaylistCoverCarousel.kt`, `HomeCards.kt`, `SpeedDialHero.kt`, `RewrapHero.kt`.
- **Overlays, Sheets & Badges**: `BottomSheet.kt`, `PopupSheet.kt`, `GridMenu.kt`, `TopToast.kt`, `PlayingIndicator.kt`, `AudioFormatBadge.kt`, `BetaBadge.kt`, and `ui/component/shimmer/` loading skeletons.
