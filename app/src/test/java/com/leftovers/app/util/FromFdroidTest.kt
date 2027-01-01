package com.leftovers.app.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Installed from F-Droid (or an app using its repository), the update notes say GitHub has it sooner. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FromFdroidTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun installedBy(installer: String?) =
        shadowOf(context.packageManager).setInstallSourceInfo(context.packageName, installer, installer)

    @Test fun fdroidAndItsClients() {
        listOf("org.fdroid.fdroid", "org.fdroid.basic", "com.looker.droidify").forEach {
            installedBy(it)
            assertTrue(it, UpdateCheck.fromFdroid(context))
        }
    }

    @Test fun notFromFdroid() {
        listOf(null, "com.android.vending", "com.google.android.packageinstaller", "dev.imranr.obtainium").forEach {
            installedBy(it)
            assertFalse("$it", UpdateCheck.fromFdroid(context))
        }
    }
}
