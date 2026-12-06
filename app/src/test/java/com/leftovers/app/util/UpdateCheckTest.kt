package com.leftovers.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckTest {
    @Test
    fun comparesVersionsByNumber() {
        assertTrue(UpdateCheck.isNewer("1.8.2", "1.8.1"))
        assertTrue(UpdateCheck.isNewer("1.10.0", "1.9.3"))
        assertTrue(UpdateCheck.isNewer("2.0", "1.9.9"))
        assertFalse(UpdateCheck.isNewer("1.8.1", "1.8.1"))
        assertFalse(UpdateCheck.isNewer("1.8.0", "1.8.1"))
        assertFalse(UpdateCheck.isNewer("1.8", "1.8.0"))
        // A pre-release: the full release it leads to is newer, the release before it isn't.
        assertTrue(UpdateCheck.isNewer("1.10.0", "1.10.0-rc1"))
        assertFalse(UpdateCheck.isNewer("1.9.0", "1.10.0-rc1"))
        assertFalse(UpdateCheck.isNewer("1.10.0-rc1", "1.10.0"))
        assertFalse(UpdateCheck.isNewer("1.10.0-rc1", "1.10.0-rc1"))
        assertTrue(UpdateCheck.isNewer("1.10.0-rc1", "1.9.0"))
    }

    @Test
    fun aLaterPreReleaseIsNewer() {
        assertTrue(UpdateCheck.isNewer("1.11.0-rc7", "1.11.0-rc6"))
        assertTrue(UpdateCheck.isNewer("1.11.0-rc10", "1.11.0-rc9"))
        assertFalse(UpdateCheck.isNewer("1.11.0-rc6", "1.11.0-rc7"))
        assertTrue(UpdateCheck.isNewer("1.12.0-rc1", "1.11.0-rc7"))
    }

    @Test
    fun keepsTheFileToInstall() {
        val r = UpdateCheck.Release("1.11.0-rc7", "https://example.org/r", 5, "https://example.org/leftovers-v1.11.0-rc7-ai.apk")
        assertEquals(r, UpdateCheck.decode(UpdateCheck.encode(r)))
        // One saved before the file was kept still reads, without it.
        assertEquals(UpdateCheck.Release("1.11.0-rc6", "u", 3), UpdateCheck.decode("1.11.0-rc6\nu\n3"))
    }
}
