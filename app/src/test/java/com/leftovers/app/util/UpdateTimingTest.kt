package com.leftovers.app.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** When the app looks for a new version by itself, and how often it says so. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UpdateTimingTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs get() = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    @Test fun opensCheckEachTimeButNotTwiceInTenMinutes() {
        prefs.edit().clear().apply()
        assertTrue(UpdateCheck.autoCheckDue(context))
        assertFalse(UpdateCheck.autoCheckDue(context)) // opened again straight away
        prefs.edit().putLong("last_auto", System.currentTimeMillis() - UpdateCheck.AUTO_GAP_MS - 1).apply()
        assertTrue(UpdateCheck.autoCheckDue(context))
    }

    @Test fun theHourlyCheckWhileOpenIsAlwaysDue() {
        prefs.edit().putLong("last_auto", System.currentTimeMillis() - UpdateCheck.WHILE_OPEN_MS).apply()
        assertTrue(UpdateCheck.autoCheckDue(context))
    }

    @Test fun theBannerShowsOncePerVersion() {
        prefs.edit().clear().apply()
        assertTrue(UpdateCheck.bannerOnce(context, "1.12.0\nurl\n0\n"))
        assertFalse(UpdateCheck.bannerOnce(context, "1.12.0\nurl\n0\n"))
        assertTrue(UpdateCheck.bannerOnce(context, "1.13.0\nurl\n0\n"))
    }
}
