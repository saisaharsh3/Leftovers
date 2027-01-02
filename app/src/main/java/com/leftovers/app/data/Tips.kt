package com.leftovers.app.data

/**
 * One-time tips on Home, each shown when it first becomes useful and never again once closed or followed. Only one
 * at a time, the first that applies in this order.
 */
object Tips {
    const val BUDGET = "budget"
    const val OWED = "owed"
    const val ACCOUNTS = "accounts"
    const val DETECT = "detect"
    /** Over the add button, not a card: holding + has more ways to add (#98). */
    const val HOLD_ADD = "holdAdd"

    /**
     * Whether to point out that + can be held: once a few entries have been added the usual way, until it's closed,
     * + is tapped while it shows, or the hold is used.
     */
    fun showHoldAdd(seen: Set<String>, entries: Int): Boolean = entries >= 3 && HOLD_ADD !in seen

    /** Over Home's Recent, not a card: an entry can be held to pick several and group, move or delete them (#102). */
    const val PICK = "pick"

    /**
     * Whether to point out that entries can be held and picked: after the tip about holding + is done with, so
     * only one shows at a time, until it's closed or an entry is held.
     */
    fun showPick(seen: Set<String>, entries: Int): Boolean = entries >= 3 && HOLD_ADD in seen && PICK !in seen

    /*
     * Where something new is used, once, until it's closed or used (rememberOnceTip): what came after a release.
     */
    /** In the add screen, under Group and Lasts: spending can be spread over the days it lasts (#106). */
    const val LASTS = "lasts"
    /** In the add screen, after [LASTS]: a friend can have paid for it, off what they owe you. */
    const val PAID_BY = "paidBy"
    /** On an account: a balance can be set to what the bank shows (#104). */
    const val CORRECT = "correct"
    /** On a group in Activity: its name can be tapped to rename it (#102). */
    const val RENAME_GROUP = "renameGroup"
    /** On Money owed's Settled list: a settle-up tapped by mistake can be reopened (#109). */
    const val REOPEN = "reopen"
    /**
     * Under Insights' Cushion, for money kept in a Money account left out of the total: set to Invest, it counts
     * as put by (#112).
     */
    const val INVEST_SAVINGS = "investSavings"
    /** In Subscriptions: there's a widget for what's charged next (#105). */
    const val SUBSCRIPTIONS_WIDGET = "subscriptionsWidget"

    data class Tip(val key: String, val text: String, val action: String)

    /**
     * The tip to show, or null. [entries]: how many entries there are; [planSet]: a budget is set; [owed]: anything
     * lent or borrowed; [accounts]: how many accounts; [detecting]: payment detection is on.
     */
    fun next(
        seen: Set<String>,
        entries: Int,
        planSet: Boolean,
        owed: Boolean,
        accounts: Int,
        detecting: Boolean,
    ): Tip? = listOfNotNull(
        Tip(OWED, "Everyone you've lent to or borrowed from is kept in Money owed, with who owes whom.", "Open")
            .takeIf { owed },
        Tip(BUDGET, "Set a monthly budget, and Home shows what's safe to spend each day.", "Set a budget")
            .takeIf { entries >= 5 && !planSet },
        Tip(ACCOUNTS, "Have a bank account or card too? Add it, and see where all your money is.", "Add one")
            .takeIf { entries >= 8 && accounts <= 1 },
        Tip(DETECT, "Tired of typing? Leftovers can pick up payments from your bank's messages, on this phone only.", "Set up")
            .takeIf { entries >= 10 && !detecting },
    ).firstOrNull { it.key !in seen }
}
