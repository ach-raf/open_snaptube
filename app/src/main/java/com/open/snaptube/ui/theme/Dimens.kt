package com.open.snaptube.ui.theme

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextStyle

/**
 * The ONLY place spacing is defined. 4dp grid — screens compose from these values, never
 * ad-hoc dp numbers (non-uniform gaps are the #1 thing that makes a UI feel unbalanced).
 */
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Radius scale — one source of truth for corner geometry. */
object Radius {
    val control = 14.dp  // buttons, inputs, url bar (was 10 — controls read softer at 56dp heights)
    val row = 14.dp      // list rows, inner cards
    val panel = 20.dp    // cards, panels
    val sheet = 28.dp    // dialogs, sheets
    val thumb = 16.dp    // media thumbnails
    val pill = 999.dp

    /**
     * Inner radius = outer radius - padding (the nesting rule that keeps concentric corners
     * visually parallel). Clamped so very small paddings never produce 0/negative radii.
     */
    fun inner(outer: Dp, padding: Dp): Dp = (outer - padding).coerceAtLeast(4.dp)
}

/** Tabular (monospaced-digit) figures for anything numeric that updates or aligns: dates, sizes, versions. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")
