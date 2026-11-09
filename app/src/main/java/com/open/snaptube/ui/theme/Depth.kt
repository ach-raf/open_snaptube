package com.open.snaptube.ui.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * The house depth language — "Daylight & Basalt" (2026-11-09 redesign).
 *
 * Elevation is expressed as DISCRETE palette tone steps plus one tight shadow — never
 * gradients, never gloss, never glow. The metaphor is literal in dark mode: surfaces step
 * UP the graphite stone ladder (card → step2 → step3) while wells sink BELOW the canvas
 * (trough → abyss); the hairline carries every dark edge.
 *
 *  - [raised] — content lifted off the canvas: cards, panels, the hero, floating bars.
 *  - [sunk]   — content pressed into the surface: the URL field, progress tracks, wells.
 *  Pressed interactive states step one tone DEEPER (a deeper coffee blue in both themes)
 *  via AppPalette.accentDeep — depth responds to touch.
 */

/** Standard card (step 1). */
const val DEPTH_STEP1 = 1

/** Panel inside a card (step 2). */
const val DEPTH_STEP2 = 2

/** Deepest floating chrome — bottom dock, floating headers (step 3). */
const val DEPTH_STEP3 = 3

/** Surface tone for a depth step (1..3); anything else falls back to the canvas. */
fun depthTone(p: AppPalette, level: Int): androidx.compose.ui.graphics.Color = when (level) {
    DEPTH_STEP1 -> p.card
    DEPTH_STEP2 -> p.step2
    DEPTH_STEP3 -> p.step3
    else -> p.bg
}

/**
 * Lift [level] steps off the canvas: clip → tight shadow → tone fill → (dark only) a 1dp
 * graphite hairline so the step edge stays legible where tone contrast is subtle.
 */
fun Modifier.raised(shape: Shape, level: Int = DEPTH_STEP1): Modifier = composed {
    val t = Tokens.t
    val elevation = when (level) {
        DEPTH_STEP1 -> 3.dp
        DEPTH_STEP2 -> 5.dp
        DEPTH_STEP3 -> 7.dp
        else -> 0.dp
    }
    this
        .clip(shape)
        .shadow(elevation, shape, clip = false, ambientColor = t.shadow, spotColor = t.shadow)
        .background(depthTone(t, level), shape)
        .then(if (t.isDark) Modifier.border(1.dp, t.hairline, shape) else Modifier)
}

/** Press a surface into the canvas: trough tone + a soft inset edge on top. */
fun Modifier.sunk(shape: Shape): Modifier = composed {
    val t = Tokens.t
    this
        .clip(shape)
        .background(t.trough, shape)
        .border(1.dp, t.hairline.copy(alpha = 0.45f), shape)
}
