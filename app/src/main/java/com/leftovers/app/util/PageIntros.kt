package com.leftovers.app.util

/**
 * What each main page is, what it can do and how, said once the first time a new user opens it, with the way to
 * the full guide (Settings → Help & features) and the assistant for anything still unclear. When a page changes, its
 * intro here changes with it, like [HelpGuide].
 */
object PageIntros {
    /** [key]: kept once seen; [canDo]: what the page is for; [how]: the first steps; [place]: its part of the guide. */
    data class Intro(
        val key: String,
        val title: String,
        val what: String,
        val canDo: List<String>,
        val how: List<String>,
        val place: HelpGuide.Place,
    )

    val all: List<Intro> = listOf(
        Intro(
            "home", "Home", "Your money at a glance, every time you open the app.",
            listOf(
                "See what's safe to spend today and stay on budget",
                "See your total balance, and about where it'll be at the month's end",
                "Add payments found in your bank messages with one tap",
                "Keep an eye on bills coming up and money owed",
            ),
            listOf(
                "Tap + at the bottom to add a spend or income",
                "Tap the big number for this month's budget",
                "Tap Total balance to see one account or open Accounts",
                "Pull down to refresh",
            ),
            HelpGuide.Place.HOME,
        ),
        Intro(
            "activity", "Activity", "Every entry you've added, newest first.",
            listOf(
                "Go month by month, or see everything at once",
                "Search in plain words, like food >500 last month",
                "Filter by account, category or #tag",
                "See each day's spending on a calendar",
            ),
            listOf(
                "Tap an entry to change or delete it",
                "Use the search and filter buttons at the top",
                "Use the arrows to move between months",
            ),
            HelpGuide.Place.ACTIVITY,
        ),
        Intro(
            "insights", "Insights", "Charts of where your money goes, and how you're doing.",
            listOf(
                "Your balance over time, and money in and out",
                "Spending by category, with your biggest entries",
                "A financial health score, and the one thing that would lift it most",
                "A monthly recap, and a PDF statement to share",
            ),
            listOf(
                "Pick a period at the top: a month, a few months, a year or your own dates",
                "Choose an account or a category to look at just that",
                "Touch a chart to read a day",
            ),
            HelpGuide.Place.INSIGHTS,
        ),
        Intro(
            "plan", "Plan", "Plan ahead: your budget, regular bills, a shopping list and savings goals.",
            listOf(
                "Set a monthly budget and get a daily allowance",
                "Keep rent, phone, streaming and salary logged for you",
                "Keep a shopping list with what it'll cost",
                "Save for something with a price and a date",
            ),
            listOf(
                "Tap Create budget and choose an amount",
                "Tap Subscriptions to add a regular bill or income",
                "Tap Start saving for something to add a goal",
            ),
            HelpGuide.Place.PLAN,
        ),
        Intro(
            "accounts", "Accounts", "Everything you own and everything you owe, and your net worth.",
            listOf(
                "Cash, bank, cards, loans, investments and things you own",
                "Each account's balance, and how it adds up",
                "Move money between your accounts",
                "Bills not paid yet, and who's to pay you",
            ),
            listOf(
                "Tap New account and choose what it is",
                "Enter what it has now, or what's owed on a card or loan",
                "Tap an account to see its entries and how its balance adds up",
            ),
            HelpGuide.Place.ACCOUNTS,
        ),
        Intro(
            "debts", "Money owed", "Who owes you, and whom you owe, kept out of your budget.",
            listOf(
                "Money you lent or borrowed",
                "Friends' shares of a bill you split",
                "Bills you'll pay later, and income still to come in",
                "A reminder to send, with how to pay you",
            ),
            listOf(
                "Tap Add to note money lent or borrowed",
                "Tap Received or Paid back when it's settled",
                "Tap the bell to send someone a reminder",
            ),
            HelpGuide.Place.DEBTS,
        ),
        Intro(
            "subscriptions", "Subscriptions", "Payments and income that come round again, logged for you.",
            listOf(
                "Rent, phone, streaming, insurance, salary",
                "Monthly, yearly or every few weeks",
                "A reminder before each one",
                "What they cost you a month",
            ),
            listOf(
                "Tap Add subscription and fill in the name, amount and day",
                "Turn on Wait for its payment to log it when the bank message comes",
                "Tap one to change, pause or stop it",
            ),
            HelpGuide.Place.SUBSCRIPTIONS,
        ),
        Intro(
            "goals", "Savings goals", "Save for something, with a price and a date.",
            listOf(
                "How much to put by each month to get there",
                "What you've saved so far",
                "Goals on Home, to keep in view",
            ),
            listOf(
                "Tap New goal and give it a name, a price and a date",
                "Tap a goal to add money to it",
            ),
            HelpGuide.Place.GOALS,
        ),
        Intro(
            "shopping", "Shopping list", "What to buy, with what it's likely to cost.",
            listOf(
                "Amounts, prices and links, grouped by aisle",
                "Buy again brings back things you get often",
                "Tick things into the basket as you shop",
            ),
            listOf(
                "Type an item and tap +",
                "Tap an item to put it in the basket",
                "Add the basket to your spending in one go when you're done",
            ),
            HelpGuide.Place.SHOPPING,
        ),
    )

    /** The intro for the page at [route], a navigation route; null for a page without one. */
    fun forRoute(route: String?): Intro? {
        val key = when (route?.substringBefore('?')?.substringBefore('/')) {
            "home" -> "home"
            "activity" -> "activity"
            "insights" -> "insights"
            "plan" -> "plan"
            "accounts" -> "accounts"
            "debts" -> "debts"
            "subscriptions" -> "subscriptions"
            "goals" -> if (route == "goals") "goals" else null // the list, not one goal
            "shopping" -> "shopping"
            else -> null
        }
        return all.firstOrNull { it.key == key }
    }

    /** What to show on [route]: an intro not yet seen, for a new user ([on]). */
    fun due(route: String?, on: Boolean, seen: Set<String>): Intro? =
        if (!on) null else forRoute(route)?.takeIf { it.key !in seen }
}
