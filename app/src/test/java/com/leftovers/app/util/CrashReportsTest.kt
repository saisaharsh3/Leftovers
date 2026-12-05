package com.leftovers.app.util

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The report offered after a crash: what's in it, that it waits for the next launch, and the GitHub link it opens. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CrashReportsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @After fun tearDown() = CrashReports.clear(context)

    /** An error as deep as a real Compose crash: hundreds of frames under the message. */
    private fun deepError(): Throwable {
        val e = IllegalStateException("Asking for intrinsic measurements of SubcomposeLayout layouts is not supported.")
        e.stackTrace = Array(400) { i -> StackTraceElement("cq$i", "b", "r8-map-id-4acd5d61219ada80f8fac764da7e7767eeeb2a5563d2379950aba322ff3eb489", i) }
        return e
    }

    @Test fun theReportSaysWhatAndWhereButNothingElse() {
        val report = CrashReports.report(context, IllegalArgumentException("boom"))
        val lines = report.lines()
        assertTrue(lines[0].startsWith("Leftovers "))
        assertTrue(lines[1].startsWith("Android "))
        // Phone model, a blank line, then the error.
        assertEquals("", lines[3])
        assertTrue(lines[4].startsWith("java.lang.IllegalArgumentException: boom"))
    }

    @Test fun aVeryDeepErrorIsCutShort() {
        assertTrue(CrashReports.report(context, deepError()).length <= 12_200)
    }

    @Test fun itWaitsForTheNextLaunchUntilDealtWith() {
        assertNull(CrashReports.pending(context))
        // The crash itself: the handler keeps the report, then hands the error on as before.
        var handedOn: Throwable? = null
        Thread.setDefaultUncaughtExceptionHandler { _, e -> handedOn = e }
        CrashReports.install(context)
        val error = RuntimeException("closed")
        Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), error)
        assertEquals(error, handedOn)
        assertTrue(CrashReports.pending(context)!!.contains("RuntimeException: closed"))
        // Not now, or after reporting: gone.
        CrashReports.clear(context)
        assertNull(CrashReports.pending(context))
    }

    @Test fun theGitHubLinkIsTitledByTheErrorAndAsksWhatHappened() {
        val url = CrashReports.issueUrl(CrashReports.report(context, deepError()))
        assertTrue(url.startsWith("https://github.com/saisaharsh3/Leftovers/issues/new?title="))
        val uri = Uri.parse(url)
        assertEquals("Crash: IllegalStateException", uri.getQueryParameter("title"))
        val body = uri.getQueryParameter("body")!!
        assertTrue(body.startsWith("What were you doing when it closed?"))
        assertTrue(body.contains("Asking for intrinsic measurements"))
        assertTrue(body.trimEnd().endsWith("```"))
    }

    @Test fun theGitHubLinkStaysShortEnoughForGitHubToOpen() {
        // GitHub turns away a new-issue link much past 8,000 characters; a deep error mustn't make one.
        val url = CrashReports.issueUrl(CrashReports.report(context, deepError()))
        assertTrue("link is ${url.length} long", url.length <= 8_000)
        // A short one is kept whole.
        val short = CrashReports.report(context, IllegalArgumentException("boom"))
        assertTrue(Uri.parse(CrashReports.issueUrl(short)).getQueryParameter("body")!!.contains(short.trim()))
    }

    @Test fun noErrorLineStillMakesATitle() {
        assertFalse(CrashReports.issueUrl("Leftovers 1\nAndroid 15\nPixel\n\n").contains("title=Crash%3A"))
    }
}
