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
 * Structure = the house depth system: 4 neutral layers dark->light (bg -> base -> elevated ->
 * elevatedHover) plus an inset tone for troughs, a 1dp hairline for edges, and functional colours
 * that carry status ONLY (success/warning/danger) — one accent (the brand blue) for interactive
 * emphasis. No gradients, no glows, no second accent.
 *
 * Text contrast: muted must stay >= 4.5:1 on bg and base in BOTH palettes.
 */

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
    bg = Color(0xFFE8EDF4),
    base = Color(0xFFF4F7FB),
    elevated = Color(0xFFFFFFFF),
    elevatedHover = Color(0xFFF3F7FC),
    inset = Color(0xFFE0E6EF),
    hairline = Color(0xFFD3DCE7),
    text = Color(0xFF1B2430),
    textMuted = Color(0xFF59636F),   // 5.4:1 on bg — keep >= 4.5
    textFaint = Color(0xFF5E6873),   // 4.8:1 on bg, 5.2:1 on base — keep >= 4.5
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
    bg = Color(0xFF15171F),
    base = Color(0xFF1D202B),
    elevated = Color(0xFF292D3B),
    elevatedHover = Color(0xFF323747),
    inset = Color(0xFF12141A),
    hairline = Color(0xFF3A3E4E),
    text = Color(0xFFE6E9F2),
    textMuted = Color(0xFFA2AAB9),   // >= 7:1 on bg
    textFaint = Color(0xFF8B93A3),   // >= 4.5:1 on base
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
 * Single type family (system default), hierarchy built only from size / weight / line height.
 * Buttons are SemiBold (Bold reads shouty on a full-width CTA); small uppercase labels get
 * letter-spacing so they scan; body copy gets relaxed line height.
 */
private fun appTypography() = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),   // controls: buttons, chips
    medium = RoundedCornerShape(14.dp),  // rows, inner cards (inner radius = outer - padding)
    large = RoundedCornerShape(20.dp),   // panels, cards
    extraLarge = RoundedCornerShape(28.dp), // dialogs, bottom sheets
)

@Composable
fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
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
