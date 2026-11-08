package com.open.snaptube.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The ONLY place colours are defined. Sample them from the mockups (docs/screens) when there are
 * some. Screens use AppColors.X, never raw hex. Check muted text against WCAG AA (≥ 4.5:1)
 * on both Background and Surface — outdoor/sunlight apps fail here first.
 */
object AppColors {
    val Brand = Color(0xFF0B3A6B)         // top bars, splash, titles
    val Primary = Color(0xFF15528F)       // main buttons
    val PrimarySoft = Color(0xFFE4EDF8)   // secondary/tonal buttons, nav indicator
    val Background = Color(0xFFEEF2F7)
    val Surface = Color.White
    val Outline = Color(0xFFD9E0EA)
    val TextMain = Color(0xFF1B2430)
    val TextMuted = Color(0xFF59636F)     // 5.4:1 on Background — keep ≥ 4.5
    val Success = Color(0xFF1F7A3A)
    val Warning = Color(0xFFB35C00)
    val Danger = Color(0xFFC62828)
}

// Map EVERY slot Material 3 uses for tonal buttons, nav bar and surfaces — otherwise the
// default purple leaks into FilledTonalButton and NavigationBar.
private val colorScheme = lightColorScheme(
    primary = AppColors.Primary,
    onPrimary = Color.White,
    secondary = AppColors.Brand,
    onSecondary = Color.White,
    secondaryContainer = AppColors.PrimarySoft,
    onSecondaryContainer = AppColors.Brand,
    tertiary = AppColors.Warning,
    background = AppColors.Background,
    onBackground = AppColors.TextMain,
    surface = AppColors.Surface,
    onSurface = AppColors.TextMain,
    surfaceContainer = AppColors.Surface,
    surfaceContainerLow = AppColors.Surface,
    surfaceContainerHigh = AppColors.Surface,
    outline = AppColors.Outline,
    error = AppColors.Danger,
)

private val typography = Typography(
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
)

private val shapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colorScheme, typography = typography, shapes = shapes, content = content)
}
