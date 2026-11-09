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
 * Design = "Daylight & Basalt" (2026-11-09 redesign, user-approved:
 * design-mockups/redesign-2026-11-09/). Supersedes "Daylight & The Deep" (2026-11-08):
 * the teal water column retires entirely, and with it the camel accent — nothing teal,
 * nothing violet returns.
 *
 *  LIGHT "Daylight" — the approved neutrals stand: crisp flint canvas #F2F3F4 (zero
 *      yellow cast), white raised cards, COFFEE-BLUE ink #222D37 and slate tiers,
 *      blue-silver hairlines, molten-lava #6F1A07 danger. One change: COFFEE BLUE
 *      #2589D8 takes the interaction role camel held — fills, switches, links
 *      (#1668A8 text grade), a 16% wash for selected chips.
 *  DARK "Basalt" — new from the canvas up: graphite stone #101418; raised cards step
 *      UP the stone #171C21 → #1E242A → #262D34; wells sink BELOW the canvas (#0B0F12
 *      trough, #0A0D10 abyss for toasts/snackbars); the #333B42 hairline carries every
 *      dark edge (see Depth.kt). Same coffee blue on the quiet interactions; pressed
 *      walks deeper (#1B6FAF); bright #66ACE2 carries accent text/strokes.
 *  BOTH — TANGERINE #E0752B is THE important-actions hue (primary CTA, log in /
 *      retry): one loud fill per screen, every other control stays quiet coffee blue.
 *
 * Rules that survive the retheme: NO gradients, NO violet, NO glow, exactly ONE
 * accent-filled control per screen, text tiers >= 4.5:1 on their worst surface
 * (machine-verified — design-mockups/_tools/contrast_check_basalt.py).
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
    val accent: Color,      // THE accent — ordinary interaction (links, chips, switches)
    val accentText: Color,  // accent as text/thin strokes (contrast-safe grade)
    val accentDeep: Color,  // accent pressed state — one step deeper
    val onAccent: Color,    // ink on accent fills
    val accentSoft: Color,  // quiet accent wash (selected chips, badges)
    val accentAbyss: Color, // accent actions on abyss capsules (snackbar Undo)
    val success: Color,
    val danger: Color,
    val green: Color,       // switch-on fill (house: = accent, not iOS green)
    val red: Color,         // destructive accents, badges
    val important: Color,   // tangerine fill — THE important actions (primary CTA, log in)
    val importantText: Color, // tangerine text grade (>= 4.5:1 on light surfaces)
    val onImportant: Color, // ink on tangerine fills
    val gray: Color,        // inactive tab tint (>= 4.5:1 — readable, hue-distinct)
    val bar: Color,         // floating bar fill (near-opaque, frosted feel without blur)
    val shadow: Color,      // card shadow
    val heroShadow: Color,  // hero-card shadow (stronger)
    val scrim: Color,       // frosted panel over media (site chip on thumbnails)
    val scrimStrong: Color, // stronger frosted panel over media (hero info bar)
)

private val Light = AppPalette(
    isDark = false,
    bg = Color(0xFFF2F3F4),         // crisp flint — neutral with the faintest cool cast
    card = Color(0xFFFFFFFF),       // white lift
    step2 = Color(0xFFF9FAFB),      // panels inside cards
    step3 = Color(0xFFF4F6F7),      // deepest light chrome
    abyss = Color(0xFF1E2933),      // deep coffee-blue: toasts/snackbars (ink inverted)
    trough = Color(0xFFE3E6E8),     // sunken slate
    fill = Color(0xFFEAECED),       // coffee-blue neutral fill
    fillHi = Color(0xFFDDE0E2),     // pressed/selected neutral
    hairline = Color(0xFFA7B0B6),   // blue-silver edge on the flint canvas
    text = Color(0xFF222D37),       // deep coffee-blue ink
    text2 = Color(0xFF5A6671),      // coffee-blue gray (5.29:1 on canvas)
    text3 = Color(0xFF5C6873),      // lighter slate (4.55:1 worst surface)
    accent = Color(0xFF2589D8),     // coffee blue — fills, switches
    accentText = Color(0xFF1668A8), // deep coffee blue — links/strokes (4.5:1+ on light surfaces)
    accentDeep = Color(0xFF1D74B8), // pressed: one step deeper
    onAccent = Color(0xFF0A1B29),   // dark coffee-blue ink ON blue fills (4.70:1)
    accentSoft = Color(0x292589D8), // blue wash (16%) for selected chips
    accentAbyss = Color(0xFF66ACE2),// snackbar action on the abyss capsule (6.0:1)
    success = Color(0xFF2B7531),    // 4.80:1 worst surface on the cooler fills
    danger = Color(0xFF6F1A07),     // molten-lava
    green = Color(0xFF2589D8),      // switches are coffee blue in daylight
    red = Color(0xFF6F1A07),
    important = Color(0xFFE0752B),      // tangerine — the important actions
    importantText = Color(0xFFA4520C),  // deep tangerine (4.67:1 worst surface)
    onImportant = Color(0xFF2E1602),    // dark coffee-orange ink ON tangerine (5.48:1)
    gray = Color(0xFF616C76),       // 4.52:1 on the dock, hue-distinct from text2
    bar = Color(0xE6E9ECEE),        // near-opaque flint chrome
    shadow = Color(0x14000000),     // neutral — coffee shadow tinted the old canvas dirty
    heroShadow = Color(0x38000000),
    scrim = Color(0x8C1E1E20),
    scrimStrong = Color(0x941E1E20),
)

private val Dark = AppPalette(
    isDark = true,
    bg = Color(0xFF101418),         // graphite canvas — Basalt stone
    card = Color(0xFF171C21),       // raised step 1
    step2 = Color(0xFF1E242A),      // step two — dialogs, embedded panels
    step3 = Color(0xFF262D34),      // step three — dock, floating chrome
    abyss = Color(0xFF0A0D10),      // below the canvas: toasts, snackbars
    trough = Color(0xFF0B0F12),     // sunken wells: URL field, progress tracks
    fill = Color(0xFF1C2227),       // chips/inputs at rest, inside cards
    fillHi = Color(0xFF252C32),     // pressed/selected neutral
    hairline = Color(0xFF333B42),   // graphite edge — carries every dark surface step
    text = Color(0xFFF0F2F4),       // 15.3:1 on card
    text2 = Color(0xFFA8B1B8),      // 7.9:1 on card, 7.2:1 on dialog step2
    text3 = Color(0xFF8E989F),      // 5.8:1 on card
    accent = Color(0xFF2589D8),     // coffee blue — same fill as Daylight
    accentText = Color(0xFF66ACE2), // bright coffee blue — text/stroke grade (7.0:1 on card)
    accentDeep = Color(0xFF1B6FAF), // pressed: one step deeper
    onAccent = Color(0xFF0A1B29),   // ink on blue fills (4.70:1)
    accentSoft = Color(0x382589D8), // blue wash (22%) for selected chips
    accentAbyss = Color(0xFF66ACE2),// snackbar action on the abyss capsule (7.9:1)
    success = Color(0xFF58C46F),
    danger = Color(0xFFFF8A73),
    green = Color(0xFF2589D8),      // switches are coffee blue in Basalt
    red = Color(0xFFFF8A73),
    // Tangerine is the important-actions hue in BOTH themes now (Basalt ruling): one
    // loud fill per screen, everything else stays quiet coffee blue.
    important = Color(0xFFE0752B),      // tangerine — same fill as Daylight
    importantText = Color(0xFFF09A55),  // bright tangerine text grade (7.7:1 on card)
    onImportant = Color(0xFF2E1602),    // dark coffee-orange ink ON tangerine (5.5:1)
    gray = Color(0xFF99A3AB),       // inactive tabs, >=4.5:1 on the dock
    bar = Color(0xF0171C21),        // floating dock, near-opaque graphite
    shadow = Color(0x00000000),     // tone steps + hairline carry depth in dark; no gloss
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
    val body15 = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.2).sp, lineHeight = 21.sp)
    val semibold14 = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    val body13 = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp)
    val medium13 = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
    val semibold13 = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    val footnote12 = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal)
    val semibold12 = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    val emptyTitle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp, lineHeight = 25.sp)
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
