package com.leftovers.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Settings' search finds every setting, by its name and by the words people type for it. */
class SettingsSearchTest {
    /** Every switch and row on Settings' pages, by the title it's drawn with. */
    private val rowTitles: List<String> by lazy {
        val source = File("src/main/java/com/leftovers/app/ui/screens/SettingsScreen.kt").readText()
        Regex("""\b(?:ToggleRow|NavRow|ListRow)\(\s*(?:[^"()]*?,\s*)?"([^"$]+)"""").findAll(source).map { it.groupValues[1] }.toList()
    }

    /** Rows that aren't settings on a page: Help sits under the search itself; these are choices inside a dialog. */
    private val notOnAPage = setOf("Help & features", "A folder", "My WebDAV server", "Also unlock with fingerprint or face")

    @Test fun everyRowIsFoundByItsName() {
        assertTrue("the rows were read", rowTitles.size > 30)
        val missing = rowTitles.filter { it !in notOnAPage && SettingsIndex.search(it).isEmpty() }
        assertEquals("rows search can't find", emptyList<String>(), missing)
    }

    @Test fun aRowShownOnlyWithItsSwitchOnLeadsToThatSwitch() {
        // Shown under their switch once it's on: the search opens the page with the switch.
        assertEquals("App lock", SettingsIndex.search("Lock options").first().title)
        assertEquals("Daily reminder", SettingsIndex.search("Remind me at").first().title)
        assertEquals("Add small payments automatically", SettingsIndex.search("Up to").first().title)
        assertEquals("Detect payment apps", SettingsIndex.search("Payment apps").first().title)
        assertEquals("Automatic backup", SettingsIndex.search("Back up now").first().title)
        assertEquals("Sync between devices", SettingsIndex.search("Sync now").first().title)
        assertEquals("UPI ID", SettingsIndex.search("Name on it").first().title)
    }

    @Test fun soundsAndHapticsByTheWordsPeopleUse() {
        listOf("haptic", "Haptics", "vibration", "vibrate", "feel").forEach { assertEquals(it, "Haptic feedback", SettingsIndex.search(it).first().title) }
        listOf("sound", "Sounds", "audio", "mute", "click", "loud").forEach { assertEquals(it, "Sounds", SettingsIndex.search(it).first().title) }
        assertEquals("Hide amounts when the app opens", SettingsIndex.search("hide amounts").first().title)
        assertTrue(SettingsIndex.search("blur").any { it.title == "Hide amounts when the app opens" })
        assertEquals("Reset app", SettingsIndex.search("reset").first().title)
        assertEquals("Delete all entries", SettingsIndex.search("delete all").first().title)
    }

    @Test fun everyEntryIsOnARealPage() {
        val pages = SettingsIndex.pages.map { it.title }.toSet()
        SettingsIndex.entries.forEach { assertTrue("${it.title} on ${it.page}", it.page in pages) }
    }
}
