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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.open.snaptube.R

/**
 * The ONLY place colours are defined. Screens never use raw hex.
 *
 * Structure = the house depth system: 4 neutral layers dark->light (bg -> base -> elevated ->
 * elevatedHover) plus an inset tone for troughs, a 1dp hairline for edges, and functional colours
 * that carry status ONLY (success/warning/danger) — one accent (the brand blue) for interactive
 * emphasis. NO gradients, NO violet/purple, NO glow (user rule 2026-11-08); dark-first neutrals
 * from the working-app plan so thumbnails carry the colour.
 *
 * Text contrast: muted must stay >= 4.5:1 on bg and base in BOTH palettes.
 */

/** User-selectable theme mode; DARK is the default for new installs (media app = dark-first). */
enum class ThemeMode(val stored: String) {
    SYSTEM("system"), DARK("dark"), LIGHT("light");

    companion object {
        fun fromStored(value: String?): ThemeMode = entries.firstOrNull { it.stored == value } ?: DARK
    }
}

/** One palette instance per dark/light. Depth layers + status colours, nothing else. */
class AppPalette(
    val bg: Color,            // level 0 — page background, troughs sit on it
    val base: Color,          // level 1 — cards, panels
    val elevated: Color,      // level 2 — buttons, inputs, floating controls
    val elevatedHover: Color, // level 3 — pressed/hover step-up
    val inset: Color,         // sunken: progress troughs, pressed surfaces
    val hairline: Color,      // 1dp edges that make depth read without gloss
    val text: Color,
    val textMuted: Color,
    val textFaint: Color,     // timestamps, supporting metadata (large enough contrast only)
    val accent: Color,        // THE brand blue: CTAs, selection, links
    val onAccent: Color,
    val accentSoft: Color,    // quiet accent wash (selected chips, nav indicator)
    val onAccentSoft: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val shadow: Color,        // base colour of the two tight depth shadows
)

private val Light = AppPalette(
    bg = Color(0xFFF5F6FA),
    base = Color(0xFFFFFFFF),
    elevated = Color(0xFFECEFF6),    // controls/inputs on white cards (surface2)
    elevatedHover = Color(0xFFE2E7F1),
    inset = Color(0xFFE7EAF3),
    hairline = Color(0xFFE1E5EF),
    text = Color(0xFF12151E),
    textMuted = Color(0xFF556078),   // >= 4.5:1 on white — keep >= 4.5
    textFaint = Color(0xFF667089),   // >= 4.5:1 on white — keep >= 4.5
    accent = Color(0xFF15528F),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFE2ECF7),
    onAccentSoft = Color(0xFF0B3A6B),
    success = Color(0xFF1F7A3A),
    warning = Color(0xFFB35C00),
    danger = Color(0xFFC62828),
    shadow = Color(0x33293A52),
)

private val Dark = AppPalette(
    bg = Color(0xFF0B0D12),
    base = Color(0xFF141821),
    elevated = Color(0xFF1B2030),
    elevatedHover = Color(0xFF242A3C),
    inset = Color(0xFF0E1118),
    hairline = Color(0xFF262C3D),
    text = Color(0xFFF2F4FA),
    textMuted = Color(0xFF9AA3B8),   // >= 7:1 on bg
    textFaint = Color(0xFF7C869C),   // >= 4.5:1 on base
    accent = Color(0xFF8FBAEE),
    onAccent = Color(0xFF0E2340),
    accentSoft = Color(0xFF243449),
    onAccentSoft = Color(0xFFC6DDF5),
    success = Color(0xFF74C58F),
    warning = Color(0xFFE3A85C),
    danger = Color(0xFFE57373),
    shadow = Color(0x66000000),
)

val LocalAppPalette = staticCompositionLocalOf { Light }

/** Depth-aware palette access: `DepthTheme.colors.elevated`, `DepthTheme.hairline`, etc. */
object DepthTheme {
    val colors: AppPalette
        @Composable get() = LocalAppPalette.current
}

// Map EVERY slot Material 3 uses — otherwise framework defaults leak into buttons,
// NavigationBar, dialogs and dropdowns.
private val LightScheme = lightColorScheme(
    primary = Light.accent,
    onPrimary = Light.onAccent,
    secondary = Light.accent,
    onSecondary = Light.onAccent,
    secondaryContainer = Light.accentSoft,
    onSecondaryContainer = Light.onAccentSoft,
    tertiary = Light.warning,
    background = Light.bg,
    onBackground = Light.text,
    surface = Light.base,
    onSurface = Light.text,
    surfaceVariant = Light.inset,
    onSurfaceVariant = Light.textMuted,
    surfaceContainer = Light.base,
    surfaceContainerLow = Light.bg,
    surfaceContainerHigh = Light.elevated,
    surfaceContainerHighest = Light.elevatedHover,
    outline = Light.hairline,
    outlineVariant = Light.hairline,
    error = Light.danger,
)

private val DarkScheme = darkColorScheme(
    primary = Dark.accent,
    onPrimary = Dark.onAccent,
    secondary = Dark.accent,
    onSecondary = Dark.onAccent,
    secondaryContainer = Dark.accentSoft,
    onSecondaryContainer = Dark.onAccentSoft,
    tertiary = Dark.warning,
    background = Dark.bg,
    onBackground = Dark.text,
    surface = Dark.base,
    onSurface = Dark.text,
    surfaceVariant = Dark.inset,
    onSurfaceVariant = Dark.textMuted,
    surfaceContainer = Dark.base,
    surfaceContainerLow = Dark.bg,
    surfaceContainerHigh = Dark.elevated,
    surfaceContainerHighest = Dark.elevatedHover,
    outline = Dark.hairline,
    outlineVariant = Dark.hairline,
    error = Dark.danger,
)

/**
 * Plus Jakarta Sans (OFL), bundled as one variable TTF; weights are instances of the wght axis.
 * Scale: Display 28/800 · Title 20/700 · Body 15/500 · Label 13/600 · Caption 12/500.
 */
private val Jakarta = FontFamily(
    Font(R.font.plusjakartasans_variable, FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.plusjakartasans_variable, FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.plusjakartasans_variable, FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.plusjakartasans_variable, FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800))),
)

private fun appTypography() = Typography(
    displaySmall = TextStyle(fontFamily = Jakarta, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 34.sp),
    titleLarge = TextStyle(fontFamily = Jakarta, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Jakarta, fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = Jakarta, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Jakarta, fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Jakarta, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = Jakarta, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = Jakarta, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontFamily = Jakarta, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp),
    labelSmall = TextStyle(fontFamily = Jakarta, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),   // controls: buttons, chips
    medium = RoundedCornerShape(14.dp),  // rows, inner cards (inner radius = outer - padding)
    large = RoundedCornerShape(20.dp),   // panels, cards
    extraLarge = RoundedCornerShape(28.dp), // dialogs, bottom sheets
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
