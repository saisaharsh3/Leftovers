package com.leftovers.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FittedDensityTest {
    private fun widthAt(phoneDensity: Float, phonePx: Int, d: androidx.compose.ui.unit.Density) = phonePx / d.density

    @Test fun aWideScreenIsLeftAsItIs() {
        // 1080 px at 2.625: 411 dp, Standard size.
        val d = fittedDensity(2.625f, 1f, 411, 1f)
        assertEquals(2.625f, d.density, 0.0001f)
    }

    @Test fun aNarrowScreenIsFittedToTheWidth() {
        // 720 px at 2.0: 360 dp, laid out as 380 dp.
        val d = fittedDensity(2f, 1f, 360, 1f)
        assertEquals(380f, widthAt(2f, 720, d), 0.5f)
    }

    @Test fun smallSizeAlreadyFitsSoNothingMoreIsTaken() {
        // 360 dp at Small (0.9) is 400 dp wide: no extra shrinking on top.
        val d = fittedDensity(2f, 1f, 360, 0.9f)
        assertEquals(1.8f, d.density, 0.0001f)
    }

    @Test fun largeSizeOnANarrowPhoneStillFits() {
        // 393 dp at Large (1.12) would be 351 dp; it's fitted to 380.
        val d = fittedDensity(2.75f, 1f, 393, 1.12f)
        assertEquals(380f, widthAt(2.75f, (393 * 2.75f).toInt(), d), 0.5f)
    }

    @Test fun itNeverShrinksTooFar() {
        // A tiny 300 dp screen stops at 82%.
        val d = fittedDensity(2f, 1f, 300, 1f)
        assertEquals(2f * FIT_FLOOR, d.density, 0.0001f)
    }

    @Test fun theFontSizeIsCappedButFollowedBelowIt() {
        assertEquals(1.3f, fittedDensity(2f, 2f, 411, 1f).fontScale, 0.0001f)
        assertEquals(1.15f, fittedDensity(2f, 1.15f, 411, 1f).fontScale, 0.0001f)
        assertEquals(0.85f, fittedDensity(2f, 0.85f, 411, 1f).fontScale, 0.0001f)
    }
}
