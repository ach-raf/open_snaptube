package com.open.snaptube.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The ONLY place colours are defined. Screens never use raw hex.
 *
 * Design = "Daylight & The Deep" (2026-11-08 identity retheme, user-supplied palette).
 * The v5 Apple-clone skin (iOS system palette) is gone: the structure keeps what makes Apple
 * read as quality — 4dp grid discipline, restrained type ramp, single accent, grouped content —
 * but the surface language is the house DEPTH system (see Depth.kt) and the colours are ours:
 *
 *  LIGHT "Daylight" — ivory-mist canvas #F7F3E3, white raised cards, dark-coffee ink #2B2118,
 *      CAMEL accent #AF9164 with dark-on-tan fills (anti-iOS: no white-on-blue buttons),
 *      molten-lava #6F1A07 carries danger, silver #B3B6B7 hairlines.
 *  DARK "The Deep" — the user's teal→violet ramp is a water column, used as DISCRETE tonal
 *      steps (never a gradient): canvas #212F45 floats at the surface; raised cards SINK below
 *      it (#272640 → #312244 → #3E1F47); the abyss #4D194D appears only at the bottom chrome
 *      (dialogs, toasts). Stormy-teal #006466 is the accent; pressed states walk deeper
 *      (#065A60), bright teal #45B8B0 carries accent text/strokes.
 *
 * Rules that survive the retheme: NO gradients, NO violet as accent (violet is surface depth
 * only), NO glow, exactly ONE accent-filled control per screen, text tiers >= 4.5:1 on their
 * worst surface (machine-verified — design-mockups/_tools/contrast_check.py).
 */

/** User-selectable theme mode; LIGHT is the default for new installs. */
enum class ThemeMode(val stored: String) {
    SYSTEM("system"), DARK("dark"), LIGHT("light");

    companion object {
        fun fromStored(value: String?): ThemeMode = entries.firstOrNull { it.stored == value } ?: LIGHT
    }
}

/**
 * One palette instance per mode. Field names are the design vocabulary — screens read
 * `t.bg`, `t.card`, `t.accent`… plus the depth ladder (`step2`, `step3`, `abyss`, `trough`)
 * consumed by Modifier.raised/sunk in Depth.kt.
 */
class AppPalette(
    val isDark: Boolean,
    val bg: Color,          // canvas
    val card: Color,        // raised step 1 — the standard card surface
    val step2: Color,       // raised step 2 — cards-on-cards, embedded panels
    val step3: Color,       // raised step 3 — deepest floating chrome
    val abyss: Color,       // bottom-of-column surfaces: dialogs, toasts, scrims
    val trough: Color,      // sunken surface: URL field, progress tracks, pressed wells
    val fill: Color,        // interactive fill (chips off, inputs at rest)
    val fillHi: Color,      // pressed/selected neutral fill
    val hairline: Color,    // 1dp edges where surfaces meet
    val text: Color,        // primary ink
    val text2: Color,       // secondary ink  (>= 4.5:1 on worst surface)
    val text3: Color,       // tertiary ink   (>= 4.5:1 on worst surface)
    val accent: Color,      // THE accent — large fills (buttons, switch tracks)
    val accentText: Color,  // accent as text/thin strokes (contrast-safe grade)
    val accentDeep: Color,  // accent pressed state — one step deeper
    val onAccent: Color,    // ink on accent fills
    val accentSoft: Color,  // quiet accent wash (selected chips, badges)
    val success: Color,
    val danger: Color,
    val green: Color,       // switch-on fill (house: = accent, not iOS green)
    val red: Color,         // destructive accents, badges
    val orange: Color,
    val gray: Color,        // inactive tab tint (>= 4.5:1 — readable, hue-distinct)
    val bar: Color,         // floating bar fill (near-opaque, frosted feel without blur)
    val shadow: Color,      // card shadow
    val heroShadow: Color,  // hero-card shadow (stronger)
    val scrim: Color,       // frosted panel over media (site chip on thumbnails)
    val scrimStrong: Color, // stronger frosted panel over media (hero info bar)
)

private val Light = AppPalette(
    isDark = false,
    bg = Color(0xFFF7F3E3),         // ivory-mist
    card = Color(0xFFFFFFFF),       // white lift on ivory
    step2 = Color(0xFFFDFBF2),      // warmer white — panels inside cards
    step3 = Color(0xFFFBF7EA),      // deepest light chrome
    abyss = Color(0xFF2B2118),      // dark-coffee surfaces: dialogs/toasts (ink inverted)
    trough = Color(0xFFEAE3CD),     // sunken ivory
    fill = Color(0xFFEFE9D6),
    fillHi = Color(0xFFE2DAC2),
    hairline = Color(0xFFB3B6B7),   // silver — crisp cool edge on the warm canvas
    text = Color(0xFF2B2118),       // dark-coffee
    text2 = Color(0xFF71614F),      // warm taupe        (5.36:1 on ivory)
    text3 = Color(0xFF7A6B57),      // light taupe       (4.64:1 on ivory)
    accent = Color(0xFFAF9164),     // camel
    accentText = Color(0xFF856B42), // deep camel        (5.03:1 on white)
    accentDeep = Color(0xFF9A7C50), // pressed camel
    onAccent = Color(0xFF2B2118),   // dark ink ON camel (5.29:1)
    accentSoft = Color(0x2EAF9164), // camel wash
    success = Color(0xFF2F7A34),
    danger = Color(0xFF6F1A07),     // molten-lava
    green = Color(0xFFAF9164),      // switches are camel in daylight
    red = Color(0xFF6F1A07),
    orange = Color(0xFF9A6100),
    gray = Color(0xFF6E685C),       // 4.97:1 on ivory, hue-distinct from text2
    bar = Color(0xE6F5F0DF),        // near-opaque ivory chrome
    shadow = Color(0x142B2118),
    heroShadow = Color(0x3D2B2118),
    scrim = Color(0x8C1E1E20),
    scrimStrong = Color(0x941E1E20),
)

private val Dark = AppPalette(
    isDark = true,
    bg = Color(0xFF212F45),         // deep-space-blue — the surface of the water
    card = Color(0xFF272640),       // space-indigo — step 1 down
    step2 = Color(0xFF312244),      // midnight-violet — step 2
    step3 = Color(0xFF3E1F47),      // midnight-violet-2 — step 3
    abyss = Color(0xFF4D194D),      // deep-purple — the floor (dialogs, toasts)
    trough = Color(0xFF1A2438),     // below the canvas line
    fill = Color(0xFF1B3A4B),       // charcoal-blue — shallow interactive fill
    fillHi = Color(0xFF144552),     // dark-teal-3 — pressed/selected neutral
    hairline = Color(0xFF3E1F47),   // subtle violet edge
    text = Color(0xFFF2F5F8),       // 12.3:1 on canvas
    text2 = Color(0xFFA9BACB),      // 6.79:1 on canvas, 7.35:1 on card
    text3 = Color(0xFF93A5B8),      // 5.34:1 on canvas
    accent = Color(0xFF006466),     // stormy-teal
    accentText = Color(0xFF45B8B0), // bright teal — text/stroke grade (6.08:1 on card)
    accentDeep = Color(0xFF065A60), // pressed: one step deeper
    onAccent = Color(0xFFFFFFFF),   // 6.97:1 on stormy-teal
    accentSoft = Color(0x33006466), // teal wash
    success = Color(0xFF5CD07A),
    danger = Color(0xFFFF8A73),
    green = Color(0xFF006466),      // switches are teal in the deep
    red = Color(0xFFFF8A73),
    orange = Color(0xFFF2B33D),
    gray = Color(0xFF8B9CAF),       // 4.8:1 on canvas
    bar = Color(0xD9272640),        // floating dock, card tone
    shadow = Color(0x00000000),     // tone steps carry depth in dark; no gloss
    heroShadow = Color(0x66000000),
    scrim = Color(0x8C1E1E20),
    scrimStrong = Color(0x941E1E20),
)

val LocalAppPalette = staticCompositionLocalOf { Light }

/** Palette access: `val t = Tokens.t` at the top of a composable, then `t.accent`, `t.fill`… */
object Tokens {
    val t: AppPalette
        @Composable get() = LocalAppPalette.current
}

// Map every slot Material 3 uses so framework defaults never leak into dialogs/menus.
private val LightScheme = lightColorScheme(
    primary = Light.accent,
    onPrimary = Light.onAccent,
    secondary = Light.accent,
    onSecondary = Light.onAccent,
    background = Light.bg,
    onBackground = Light.text,
    surface = Light.card,
    onSurface = Light.text,
    surfaceVariant = Light.fill,
    onSurfaceVariant = Light.text2,
    surfaceContainer = Light.card,
    surfaceContainerLow = Light.bg,
    surfaceContainerHigh = Light.fill,
    surfaceContainerHighest = Light.fillHi,
    outline = Light.hairline,
    outlineVariant = Light.hairline,
    error = Light.danger,
)

private val DarkScheme = darkColorScheme(
    primary = Dark.accent,
    onPrimary = Dark.onAccent,
    secondary = Dark.accent,
    onSecondary = Dark.onAccent,
    background = Dark.bg,
    onBackground = Dark.text,
    surface = Dark.card,
    onSurface = Dark.text,
    surfaceVariant = Dark.fill,
    onSurfaceVariant = Dark.text2,
    surfaceContainer = Dark.card,
    surfaceContainerLow = Dark.bg,
    surfaceContainerHigh = Dark.fill,
    surfaceContainerHighest = Dark.fillHi,
    outline = Dark.hairline,
    outlineVariant = Dark.hairline,
    error = Dark.danger,
)

/**
 * Type ramp — system Roboto, v5 sizes kept (the discipline was right, the skin was wrong).
 * Exposed as named styles; screens use these, not ad-hoc TextStyles.
 */
object AppType {
    val largeTitle = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp, lineHeight = 36.sp)
    val sectionHead = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp)
    val navTitle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp)
    val body17 = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.3).sp)
    val medium17 = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.3).sp)
    val semibold16 = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp)
    val semibold15 = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, lineHeight = 19.sp)
    val medium15 = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.2).sp)
    val semibold14 = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    val body13 = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp)
    val medium13 = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
    val semibold13 = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    val footnote12 = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal)
    val semibold12 = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    val tabLabel = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp)
    val capsule14 = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp)
    val tag = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
    val alertTitle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp)
    val alertMessage = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp)
    val alertButton = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Normal)
    val alertButtonBold = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
}

// Feed the same styles into MaterialTheme so any leftover M3 widget inherits the scale.
private fun appTypography() = Typography(
    displayLarge = AppType.largeTitle,
    displaySmall = AppType.largeTitle,
    titleLarge = AppType.sectionHead,
    titleMedium = AppType.semibold16,
    titleSmall = AppType.semibold15,
    bodyLarge = AppType.body17,
    bodyMedium = AppType.body13,
    bodySmall = AppType.footnote12,
    labelLarge = AppType.semibold14,
    labelMedium = AppType.medium13,
    labelSmall = AppType.semibold12,
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),   // segments, small pills
    medium = RoundedCornerShape(14.dp),  // cards / panels
    large = RoundedCornerShape(16.dp),   // dialogs, large controls
    extraLarge = RoundedCornerShape(22.dp), // the live hero card
)

@Composable
fun AppTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val darkTheme = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val palette = if (darkTheme) Dark else Light
    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = appTypography(),
            shapes = shapes,
            content = content,
        )
    }
}
