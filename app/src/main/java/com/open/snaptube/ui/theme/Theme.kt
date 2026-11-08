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
 * Design = OpenSnaptube-Redesign-v5 (design-mockups): Apple's language, no invented identity.
 * Colours are the iOS system palette — systemGroupedBackground / secondarySystemGroupedBackground /
 * label hierarchy / systemBlue — light and true-black dark. NO gradients, NO violet/purple,
 * NO glow (standing user rule). Roboto stands in for SF on Android (mockup footer note).
 */

/** User-selectable theme mode; LIGHT is the default for new installs (v5 mockup default). */
enum class ThemeMode(val stored: String) {
    SYSTEM("system"), DARK("dark"), LIGHT("light");

    companion object {
        fun fromStored(value: String?): ThemeMode = entries.firstOrNull { it.stored == value } ?: LIGHT
    }
}

/** One palette instance per dark/light — mirrors the mockup's `PAL` map verbatim. */
class IosPalette(
    val isDark: Boolean,
    val bg: Color,          // systemGroupedBackground
    val card: Color,        // secondarySystemGroupedBackground (inset grouped lists)
    val fill: Color,        // systemFill (input fields, tag tracks)
    val fillHi: Color,      // systemFill high-contrast (pressed, progress tracks, switches off)
    val hairline: Color,    // separator
    val text: Color,        // label
    val text2: Color,       // secondaryLabel
    val text3: Color,       // tertiaryLabel
    val accent: Color,      // systemBlue (fills)
    val accentText: Color,  // systemBlue (text on light) — slightly darker/lighter per mode
    val onAccent: Color,
    val accentSoft: Color,  // quiet accent wash
    val success: Color,
    val danger: Color,
    val green: Color,       // switches
    val red: Color,         // badges, destructive alerts
    val orange: Color,
    val gray: Color,        // inactive tab tint
    val bar: Color,         // frosted bar fill (near-opaque approximation of the blur)
    val shadow: Color,      // list-card shadow (light only; dark = none)
    val heroShadow: Color,  // the live-card shadow (stronger)
)

private val Light = IosPalette(
    isDark = false,
    bg = Color(0xFFF2F2F7),
    card = Color(0xFFFFFFFF),
    fill = Color(0xFFEDEDF1),
    fillHi = Color(0xFFD1D1D6),
    hairline = Color(0xFFD9D9DE),
    text = Color(0xFF000000),
    text2 = Color(0xFF6C6C70),
    text3 = Color(0xFF76767B),
    accent = Color(0xFF007AFF),
    accentText = Color(0xFF0A66D6),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x1F007AFF),
    success = Color(0xFF248A3D),
    danger = Color(0xFFD70015),
    green = Color(0xFF34C759),
    red = Color(0xFFFF3B30),
    orange = Color(0xFFFF9500),
    gray = Color(0xFF8E8E93),
    bar = Color(0xDBF9F9F9),
    shadow = Color(0x0A000000),
    heroShadow = Color(0x38000000),
)

private val Dark = IosPalette(
    isDark = true,
    bg = Color(0xFF000000),
    card = Color(0xFF1C1C1E),
    fill = Color(0xFF2C2C2E),
    fillHi = Color(0xFF48484A),
    hairline = Color(0xFF38383A),
    text = Color(0xFFFFFFFF),
    text2 = Color(0xFF98989F),
    text3 = Color(0xFF8E8E93),
    accent = Color(0xFF0A84FF),
    accentText = Color(0xFF409CFF),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x330A84FF),
    success = Color(0xFF30D158),
    danger = Color(0xFFFF453A),
    green = Color(0xFF30D158),
    red = Color(0xFFFF453A),
    orange = Color(0xFFFF9F0A),
    gray = Color(0xFF8E8E93),
    bar = Color(0xD11D1D1F),
    shadow = Color(0x00000000),
    heroShadow = Color(0x99000000),
)

val LocalAppPalette = staticCompositionLocalOf { Light }

/** Palette access: `val t = Tokens.t` at the top of a composable, then `t.accent`, `t.fill`… */
object Tokens {
    val t: IosPalette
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
 * Type scale from the mockup (SF sizes; Roboto stands in on Android). Exposed as named styles —
 * screens use these, not ad-hoc TextStyles.
 */
object IosType {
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
    displayLarge = IosType.largeTitle,
    displaySmall = IosType.largeTitle,
    titleLarge = IosType.sectionHead,
    titleMedium = IosType.semibold16,
    titleSmall = IosType.semibold15,
    bodyLarge = IosType.body17,
    bodyMedium = IosType.body13,
    bodySmall = IosType.footnote12,
    labelLarge = IosType.semibold14,
    labelMedium = IosType.medium13,
    labelSmall = IosType.semibold12,
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(7.dp),
    small = RoundedCornerShape(9.dp),    // segments, small pills
    medium = RoundedCornerShape(12.dp),  // inset grouped lists
    large = RoundedCornerShape(14.dp),   // hero buttons, alerts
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
