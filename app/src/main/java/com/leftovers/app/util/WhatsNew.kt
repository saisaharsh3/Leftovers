package com.leftovers.app.util

import android.content.Context

/**
 * What changed, shown once on Home after the app updates. Release and Dev builds read the same notes:
 * keep them to the few changes worth telling, and rewrite them with each update.
 */
object WhatsNew {
    /** One change: an icon (a [com.leftovers.app.ui.icons.Lucide] name), a short title and a line about it. */
    data class Note(val icon: String, val title: String, val text: String)

    /**
     * The version the Highlights page is about. It opens by itself once for it; a smaller update after it (1.10.1)
     * doesn't open it again, and a new page means changing this along with the page.
     */
    const val HIGHLIGHTS = "1.11"

    /**
     * Which edition of this version's page: raised when sections are added to it (as in a later pre-release), so it
     * opens by itself once more after that update. Back to 1 with a new [HIGHLIGHTS].
     */
    const val EDITION = 3

    /** What's kept once the page has been seen: "highlights:1.11", then "highlights:1.11/2" for its second edition. */
    val seenKey: String get() = "highlights:$HIGHLIGHTS" + if (EDITION > 1) "/$EDITION" else ""

    /** The big changes, each a section of Highlights: its kicker, title and line. */
    data class Headline(val kicker: String, val title: String, val text: String)

    val headlines = listOf(
        Headline("Transfers", "Moving money, its own page.", "Spending, Income or Transfer on the add screen. Swap the accounts, see both balances before and after, pay off a card in one tap, or do a recent one again."),
        Headline("Repeating transfers", "Savings on payday, by themselves.", "Turn on Repeat and a transfer happens every month on its day, catching up if the app wasn't opened. Into a dollar or euro account, say what the bank really gave."),
        Headline("Subscriptions", "Every 28 days, or every 2 years.", "Repeats in days, weeks, months or years, each on its own dial. A 28-day recharge or a gym every 4 weeks falls on its own dates, and the monthly total counts the average."),
        Headline("Insights", "Your money, at a glance.", "Your balance over time, money in and out by month, any period, account or category, and a financial health score with one thing that would lift it."),
        Headline("The dial", "Amounts on a dial.", "Drag the ruler, or flick it and it rolls on and slows to rest, with a tick you feel at each mark. Accounts come as cards, categories on a wheel."),
        Headline("Shopping list", "From list to spending.", "What to buy, how much and where, last time's prices, a limit for the shop, and the basket added to your spending in one go."),
        Headline("Bank messages", "Paste it, or share it in.", "Share a bank message into Leftovers, or long-press the amount to paste one, and the entry fills itself in. Detected payments: add all the plain ones at once."),
        Headline("Sound and feel", "Every tap, heard and felt.", "Soft recorded sounds for buttons, keys, dials and saves, only when the ringer is on, and haptics Low, Medium or High. Both in Settings."),
        Headline("Safe to spend", "Never more than you have.", "It's capped at what's really in your accounts, a bill paid today doesn't eat today's allowance, and a bill paid early isn't counted again on its day."),
        Headline("Privacy", "Hide the big numbers.", "The eye on Home blurs your balances and the month's totals, for screenshots or when someone's looking, and it stays hidden until you show them."),
        Headline("The assistant", "Charts and reports.", "It draws charts from your entries and makes PDF, Excel and Word files, in a side panel of chats like other AI apps."),
        Headline("Your size", "Large, Standard or Small.", "Make the whole app bigger or smaller, like your phone's display size, and show amounts with their cents if you like."),
        Headline("Own & owe", "All you have, and all you owe.", "Accounts holds cash and bank, investments, a car or gold at its value, and a card or a loan by what's owed. Your net worth sits on top."),
        // Builds that install their own updates (the -ai APK, Dev) say so instead: see [updatesHeadline].
        Headline("New versions", "Updates, its own page.", "The bell on Home opens Updates: what's new in each version, and word as soon as a newer one is out, as a banner while you use the app."),
        Headline("New here", "Every page explains itself.", "The first time you open a page, a short sheet says what it is, what it can do and how. Help & features has each one step by step, with pictures."),
    )

    /** The smaller changes, listed after the big ones. */
    val items = listOf(
        Note("coins", "Sums on the keypad", "Add up a bill as you type it: + − × ÷, with the total shown."),
        Note("search", "Search that understands", "Search Activity for \"food >500 last month\"."),
        Note("share", "Share entries", "Send one, or a whole list, to a friend's Leftovers."),
        Note("calendar", "No-spend days", "Marked on the calendar, to keep the streak going."),
        Note("smartphone", "App icon shortcuts", "Hold the icon for Add spending, Add income or the shopping list."),
        Note("globe", "More countries", "Bank messages in more currencies and languages."),
        Note("search", "Find a category", "A search beside Category turns the wheel to it."),
        Note("wallet", "Many accounts", "With more than six, choosing one opens a list with a search."),
        Note("palette", "Nothing cut off", "Long amounts and labels shrink to fit on smaller phones."),
        Note("smartphone", "Fits every phone", "On a narrow screen the app draws a little smaller, so nothing moves."),
        Note("search", "Pick several", "Filter Activity and Insights by more than one account or category."),
        Note("coins", "Carry-over, kept sensible", "A month takes in at most its own plan from the month before."),
        Note("handcoins", "To pay, to receive", "Bills paid later and income still to come, settled with one tap."),
    )

    /** The New versions section for a build that downloads and installs its own updates. */
    val updatesHeadline = Headline("New versions", "Update without leaving the app.", "Updates downloads the new version and installs it right here. One that comes out while you're using the app drops in as a banner, and a notification tells you when you're not.")

    /** The changes in a line each, for the AI assistant. */
    val notes: List<String> get() = headlines.map { "${it.kicker}: ${it.title} ${it.text}" } + items.map { "${it.title}: ${it.text}" }

    fun version(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()

    /** A fresh install has nothing new to tell: the app is new. */
    fun freshInstall(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).let { it.firstInstallTime == it.lastUpdateTime } }.getOrDefault(false)
}
