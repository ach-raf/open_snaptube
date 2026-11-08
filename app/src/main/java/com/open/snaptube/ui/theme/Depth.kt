package com.open.snaptube.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The house depth language (same system used across our apps, e.g. OpenMacro ui/kit/Depth.kt):
 *
 *  - An element's elevation is communicated by a FLAT TONE STEP (bg -> base -> elevated), a
 *    1dp hairline edge, and two tight shadows (a sharp close one + a soft ambient one).
 *  - No gloss, no gradients, no glows — depth comes from tone + hairline + shadow, nothing else.
 *  - Shadows mean elevation; static/decorative elements stay flat.
 *
 *  raised()  — element sits above its context (cards, buttons, floating controls)
 *  trough()  — element is sunk below its context (progress tracks, pressed/disabled surfaces)
 */

/** Elevation steps: close/spot + ambient shadow pair per level. */
enum class Depth(val spot: Dp, val ambient: Dp) {
    SMALL(spot = 1.dp, ambient = 3.dp),   // chips, small controls, inputs
    MEDIUM(spot = 1.dp, ambient = 6.dp),  // the default card
    LARGE(spot = 2.dp, ambient = 12.dp),  // floating panels, bars
    XLARGE(spot = 4.dp, ambient = 20.dp), // dialogs, modals
}

/**
 * Raise above the context: flat [fill] tone, 1dp hairline, two tight shadows.
 * Shadow alpha is deliberately low — visible structure, not decoration.
 */
@Composable
fun Modifier.raised(
    shape: Shape,
    depth: Depth = Depth.MEDIUM,
    fill: Color? = null,
): Modifier {
    val shadowColor = DepthTheme.colors.shadow
    val hairline = DepthTheme.colors.hairline
    return this
        .shadow(depth.spot, shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
        .shadow(depth.ambient, shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
        .then(fill?.let { Modifier.background(it, shape) } ?: Modifier)
        .border(1.dp, hairline, shape)
}

/** Sink below the context: inset tone + hairline, no shadow. */
@Composable
fun Modifier.trough(
    shape: Shape,
    fill: Color? = null,
): Modifier {
    val hairline = DepthTheme.colors.hairline
    return this
        .then(fill?.let { Modifier.background(it, shape) } ?: Modifier)
        .border(1.dp, hairline, shape)
}
