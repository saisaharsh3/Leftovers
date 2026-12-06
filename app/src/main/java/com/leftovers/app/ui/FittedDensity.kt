package com.leftovers.app.ui

import androidx.compose.ui.unit.Density

/** The narrowest the app is laid out for, in dp: a narrower screen draws it a little smaller instead of squeezing it. */
const val FIT_WIDTH_DP = 380f

/** How far fitting to the width may shrink the app, so it never gets too small to read. */
const val FIT_FLOOR = 0.82f

/** The largest of the phone's font sizes the app follows: big enough to help, small enough not to break a layout. */
const val MAX_FONT_SCALE = 1.3f

/**
 * The density the app is drawn at. [appScale] is Settings' Small, Standard or Large. On a screen narrower than
 * [FIT_WIDTH_DP] at that size, everything is scaled down to fit (never below [FIT_FLOOR], never up on a wide one),
 * so every phone sees the same layout. The phone's font size counts up to [MAX_FONT_SCALE].
 */
fun fittedDensity(phoneDensity: Float, phoneFontScale: Float, phoneWidthDp: Int, appScale: Float): Density {
    val width = phoneWidthDp / appScale
    val fit = if (phoneWidthDp <= 0 || width >= FIT_WIDTH_DP) 1f else (width / FIT_WIDTH_DP).coerceAtLeast(FIT_FLOOR)
    return Density(phoneDensity * appScale * fit, phoneFontScale.coerceAtMost(MAX_FONT_SCALE))
}
