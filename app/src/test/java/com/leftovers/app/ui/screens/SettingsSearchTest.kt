package com.leftovers.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Settings' search finds every setting, by its name (English & Spanish) and by the words people type for it. */
class SettingsSearchTest {
    /** English string resources from strings.xml and strings_settings.xml, keyed by resource name. */
    private val englishStrings: Map<String, String> by lazy {
        loadStrings(
            File("src/main/res/values/strings.xml"),
            File("src/main/res/values/strings_settings.xml"),
        )
    }

    /** Every switch and row on Settings' pages, by the English title it's drawn with. */
    private val rowTitles: List<String> by lazy {
        val source = File("src/main/java/com/leftovers/app/ui/screens/SettingsScreen.kt").readText()
        val pattern = Regex("""\b(?:ToggleRow|NavRow|ListRow)\(\s*(?:[^"()]*?,\s*)?(?:stringResource\(R\.string\.([a-z0-9_]+)\)|"([^"$]+)")""")
        pattern.findAll(source).mapNotNull { match ->
            val resKey = match.groupValues[1]
            if (resKey.isNotEmpty()) englishStrings[resKey]?.takeUnless { it.contains("%1$") }
            else match.groupValues[2]
        }.toList()
    }

    /** Rows that aren't settings on a page: Help sits under the search itself; these are choices inside a dialog. */
    private val notOnAPage = setOf("Help & features", "A folder", "My WebDAV server", "Also unlock with fingerprint or face")

    @Test fun everyRowIsFoundByItsName() {
        assertTrue("the rows were read (${rowTitles.size})", rowTitles.size > 30)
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
        assertEquals("Language", SettingsIndex.search("language").first().title)
    }

    @Test fun spanishQueriesFindExpectedSettings() {
        assertEquals("Language", SettingsIndex.search("idioma").first().title)
        assertEquals("Language", SettingsIndex.search("español").first().title)
        assertEquals("Currency", SettingsIndex.search("divisa").first().title)
        assertEquals("Currency", SettingsIndex.search("moneda").first().title)
        assertEquals("Theme", SettingsIndex.search("tema").first().title)
        assertTrue(SettingsIndex.search("oscuro").any { it.title == "Theme" })
        assertEquals("Back up", SettingsIndex.search("copia").first().title)
        assertEquals("App lock", SettingsIndex.search("bloqueo").first().title)
        assertEquals("Sounds", SettingsIndex.search("sonido").first().title)
        assertEquals("Haptic feedback", SettingsIndex.search("vibración").first().title)
        assertEquals("Haptic feedback", SettingsIndex.search("vibracion").first().title)
        assertEquals("Daily reminder", SettingsIndex.search("recordatorio").first().title)
        assertEquals("Block screenshots", SettingsIndex.search("capturas").first().title)
        assertEquals("Sync between devices", SettingsIndex.search("sincronizar").first().title)
        assertEquals("Restore", SettingsIndex.search("restaurar").first().title)
        assertEquals("Reset app", SettingsIndex.search("restablecer").first().title)
    }

    @Test fun everyEntryIsOnARealPage() {
        val pages = SettingsIndex.pages.map { it.title }.toSet()
        SettingsIndex.entries.forEach { assertTrue("${it.title} on ${it.page}", it.page in pages) }
    }

    @Test fun spanishSettingsStringsMatchEnglishKeys() {
        val enKeys = loadStrings(File("src/main/res/values/strings_settings.xml")).keys
        val esKeys = loadStrings(File("src/main/res/values-es/strings_settings.xml")).keys
        assertTrue("strings_settings.xml has entries", enKeys.size > 100)
        assertEquals("Spanish strings_settings.xml keys match English 1:1", enKeys, esKeys)
    }

    private fun loadStrings(vararg files: File): Map<String, String> {
        val entryRegex = Regex("""<string\s+name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        val result = mutableMapOf<String, String>()
        files.filter { it.exists() }.forEach { file ->
            entryRegex.findAll(file.readText()).forEach { m ->
                result[m.groupValues[1]] = m.groupValues[2]
                    .replace("&amp;", "&")
                    .replace("\\'", "'")
            }
        }
        return result
    }
}
