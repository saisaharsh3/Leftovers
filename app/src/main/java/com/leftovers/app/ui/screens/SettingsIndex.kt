package com.leftovers.app.ui.screens

import androidx.compose.ui.graphics.vector.ImageVector
import com.leftovers.app.data.Palette
import com.leftovers.app.ui.icons.Lucide

/**
 * Settings' pages, like a phone's: each category opens a page of its own, and the search finds a setting by its
 * name or a word for it. The titles here are the rows' own, so search (and Help) can open the page and light the row.
 */
object SettingsIndex {
    const val APPEARANCE = "Appearance"
    const val SECURITY = "Security"
    const val REMINDERS = "Reminders & alerts"
    const val DETECTION = "Payment detection"
    const val PAID = "Getting paid"
    const val AI = "AI assistant"
    const val GENERAL = "General"
    const val DATA = "Backup & data"
    const val SYNC = "Sync"
    const val ABOUT = "About"

    /** [color]: its icon's, so each category is found by colour as much as by name, as on a phone. */
    class Page(val title: String, val icon: ImageVector, val summary: String, val color: Long)

    /** [row]: false for a setting with no row of its own to light up (the page opens at its top). */
    class Entry(val title: String, val page: String, val icon: ImageVector, val words: String = "", val row: Boolean = true)

    /**
     * The categories in groups that go together, each group a card of its own: how the app counts and looks, what it
     * does for you, where your data is kept, and the app itself.
     */
    val groups: List<List<Page>> by lazy {
        listOf(
            listOf(
                Page(GENERAL, Lucide.SlidersHorizontal, "Currency, categories, accounts", Palette.SLATE),
                Page(APPEARANCE, Lucide.Palette, "Theme, background, glass, widgets", Palette.LILAC),
            ),
            listOf(
                Page(DETECTION, Lucide.Smartphone, "Bank SMS, payment apps, email", Palette.MINT),
                Page(PAID, Lucide.HandCoins, "UPI ID or other ways friends pay you back", Palette.LIME),
                Page(REMINDERS, Lucide.Bell, "Daily reminder, bills, budget alerts", Palette.AMBER),
                Page(AI, Lucide.BotMessageSquare, "", Palette.IRIS),
            ),
            listOf(
                Page(SECURITY, Lucide.Shield, "App lock, hide amounts, screenshots", Palette.CORAL),
                Page(DATA, Lucide.Download, "Backups, import, export, deleted entries", Palette.SKY),
                Page(SYNC, Lucide.Repeat, "Between your devices", Palette.TEAL),
            ),
            listOf(Page(ABOUT, Lucide.Info, "Version, updates, feedback", Palette.SAND)),
        )
    }

    val pages: List<Page> by lazy { groups.flatten() }

    /** A page's colour, for its settings in search results. */
    fun colorOf(page: String): Long = pages.firstOrNull { it.title == page }?.color ?: Palette.SLATE

    val entries: List<Entry> by lazy {
        listOf(
            Entry("Theme", APPEARANCE, Lucide.Moon, "dark light system automatic mode night", row = false),
            Entry("Display size", APPEARANCE, Lucide.SlidersHorizontal, "bigger smaller large small standard medium zoom text font scale"),
            Entry("Background", APPEARANCE, Lucide.Palette, "glow photo wallpaper picture plain", row = false),
            Entry("Accent from wallpaper", APPEARANCE, Lucide.Palette, "colour color dynamic material you"),
            Entry("Glass effects", APPEARANCE, Lucide.Droplet, "blur transparent liquid battery"),
            Entry("Pure black (AMOLED)", APPEARANCE, Lucide.Moon, "oled dark battery"),
            Entry("Time", APPEARANCE, Lucide.CalendarClock, "24 hour 12 clock format am pm"),
            Entry("Home screen widgets", APPEARANCE, Lucide.Palette, "widget launcher"),
            Entry("Hide amounts when the app opens", SECURITY, Lucide.EyeOff, "blur balance privacy eye screenshot someone looking"),
            Entry("App lock", SECURITY, Lucide.Lock, "pin password fingerprint face biometric privacy lock options lock after timeout delay"),
            Entry("Block screenshots", SECURITY, Lucide.Camera, "privacy recent apps screen record allow screenshots app lock"),
            Entry("Remind me before bills", REMINDERS, Lucide.Repeat, "recurring subscription due notification"),
            Entry("Daily reminder", REMINDERS, Lucide.Bell, "notification log every day remind me at time"),
            Entry("Budget alerts", REMINDERS, Lucide.Bell, "limit overspend notification warning"),
            Entry("Detect bank SMS", DETECTION, Lucide.Smartphone, "text message upi automatic"),
            Entry("Add small payments automatically", DETECTION, Lucide.Zap, "auto sms limit amount without asking up to maximum"),
            Entry("Detect payment apps", DETECTION, Lucide.Bell, "notification gpay google pay phonepe paytm upi which payment apps choose"),
            Entry("Detect payments in email", DETECTION, Lucide.Mail, "gmail mailbox inbox outlook"),
            Entry("Detection keywords", DETECTION, Lucide.Tag, "bank words test a message not detected"),
            Entry("UPI ID", PAID, Lucide.Wallet, "upi vpa gpay phonepe paytm bhim pay me back reminder name on it"),
            Entry("Payment link or bank details", PAID, Lucide.ExternalLink, "paypal revolut wise venmo cash app monzo pay me back iban account sort code swift bic transfer bank"),
            Entry("Add how to pay me", PAID, Lucide.Bell, "remind money owed share payment details"),
            Entry("Add app link", PAID, Lucide.Link, "link preview card whatsapp message url share"),
            Entry("Currency", GENERAL, Lucide.Coins, "rupee dollar euro symbol money"),
            Entry("Show exact amounts", GENERAL, Lucide.Banknote, "decimals cents paise rounded round exact two 2"),
            Entry("Show a split bill as one entry", GENERAL, Lucide.Split, "split friends parts"),
            Entry("Categories", GENERAL, Lucide.Tag, "icons needs wants hide"),
            Entry("Own & owe", GENERAL, Lucide.Wallet, "accounts cash bank card balance loan investments net worth assets liabilities"),
            Entry("Sounds", GENERAL, Lucide.Volume2, "sound audio click tap tick chime noise volume quiet normal loud mute silent ringer asmr"),
            Entry("Haptic feedback", GENERAL, Lucide.Vibrate, "haptics vibration vibrate feel tick buzz motor low medium high touch"),
            Entry("Back up", DATA, Lucide.Download, "backup save file google drive"),
            Entry("Restore", DATA, Lucide.Repeat, "backup file load"),
            Entry("Deleted entries", DATA, Lucide.History, "trash bin undo restore recover"),
            Entry("Automatic backup", DATA, Lucide.CalendarClock, "backup daily weekly monthly folder back up now"),
            Entry("Password-protect backups", DATA, Lucide.Lock, "encrypt backup"),
            Entry("Include photos in backups", DATA, Lucide.Camera, "receipt pictures backup"),
            Entry("Export to CSV", DATA, Lucide.ReceiptText, "excel sheets spreadsheet"),
            Entry("Import entries", DATA, Lucide.Download, "statement pdf csv other apps bank imported remove"),
            Entry("Delete all entries", DATA, Lucide.Trash2, "erase wipe clear remove everything transactions", row = false),
            Entry("Reset app", DATA, Lucide.RotateCcw, "erase everything start fresh factory wipe clear", row = false),
            Entry("Sync between devices", SYNC, Lucide.Smartphone, "webdav folder server two phones sync now"),
            Entry("AI assistant", AI, Lucide.BotMessageSquare, "chat gemini claude openai api key on this phone"),
            Entry("Report a problem or suggest an idea", ABOUT, Lucide.MessageCircle, "bug feedback github issue"),
            Entry("Tell me about new versions", ABOUT, Lucide.Bell, "update notification"),
            Entry("Check for a new version", ABOUT, Lucide.Download, "update"),
        )
    }

    /** Settings whose name, page or words have every word typed, closest first. */
    fun search(query: String): List<Entry> {
        val words = query.lowercase().split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return entries
            .filter { e -> words.all { w -> "${e.title} ${e.page} ${e.words}".lowercase().contains(w) } }
            .sortedBy { e ->
                // The whole phrase first ("remind me at" is the daily reminder's time, though "Remind me before bills"
                // starts with "remind"), then the first word in the name.
                val t = e.title.lowercase()
                val phrase = words.joinToString(" ")
                when {
                    t.startsWith(phrase) -> 0
                    t.contains(phrase) -> 1
                    e.words.lowercase().contains(phrase) -> 2
                    t.startsWith(words.first()) -> 3
                    t.contains(words.first()) -> 4
                    else -> 5
                }
            }
    }

    /**
     * The page to open for a path's second part (Help says "Settings → Payment detection → Detect bank SMS"), going by
     * the row when it names one. "bottom" is About; an unknown page name falls back to the row's page, else the list.
     */
    fun pageFor(section: String, row: String?): String? {
        row?.let { r -> entries.firstOrNull { it.title == r }?.let { return it.page } }
        if (section == "bottom") return ABOUT
        return pages.firstOrNull { it.title == section }?.title
    }
}
