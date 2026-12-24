package com.leftovers.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Where money lives: cash, a bank account, a UPI wallet, a card. */
@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Icon key from CategoryIcons. */
    val icon: String,
    val color: Long,
    /** Balance before any entries were logged in the app. */
    val openingMinor: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    /** Last digits of the bank account or card, so payments spotted in SMS land in this account. */
    val smsDigits: String? = null,
    /**
     * The account's own currency, when it isn't the app's (a USD card, a wallet in euros); null for the app's.
     * Its entries are entered and shown in it; totals and budgets count them converted, at the account's rate (#30).
     */
    val currency: String? = null,
    /** With [currency]: the opening balance in that currency ([openingMinor] holds it converted). */
    val openingNative: Long? = null,
    /** Left out of Safe to spend and the budget: its spending doesn't use up the budget (a savings account) (#33). */
    @androidx.room.ColumnInfo(defaultValue = "0") val outOfBudget: Boolean = false,
    /** Left out of the All accounts balance on Home and in Accounts (#33). */
    @androidx.room.ColumnInfo(defaultValue = "0") val outOfTotal: Boolean = false,
    /** Where it comes in the list, as the user put it (#47); new accounts go last. */
    @androidx.room.ColumnInfo(defaultValue = "0") val position: Int = 0,
    /** What it is, from [AccountKind]: money to spend, investments, things you own, or a card or loan you owe on. */
    @androidx.room.ColumnInfo(defaultValue = "'cash'") val kind: String = "cash",
)

/**
 * What an account holds. Cash and bank accounts are money to spend; investments (a demat account, PPF) and things
 * (a bike, gold, at a value you set) are what else you own; a credit card or a loan is what you owe, its balance
 * below zero by what's still to pay. Moving money between any of them is a transfer, never spending.
 */
object AccountKind {
    const val CASH = "cash"
    const val INVEST = "invest"
    const val THING = "thing"
    const val CARD = "card"
    const val LOAN = "loan"
    val all = listOf(CASH, INVEST, THING, CARD, LOAN)

    /** A card or loan: what it shows is owed, not held. */
    fun owes(kind: String) = kind == CARD || kind == LOAN

    /** Investments, things and loans start out of Home's balance and the budget: they aren't money to spend. */
    fun spendable(kind: String) = kind == CASH || kind == CARD

    fun label(kind: String) = when (kind) {
        INVEST -> "Investments"
        THING -> "Things you own"
        CARD -> "Credit card"
        LOAN -> "Loan"
        else -> "Cash or bank"
    }
}

data class AccountWithBalance(
    val id: Long,
    val name: String,
    val icon: String,
    val color: Long,
    val openingMinor: Long,
    val createdAt: Long,
    val smsDigits: String?,
    val balanceMinor: Long,
    val currency: String? = null,
    val openingNative: Long? = null,
    val outOfBudget: Boolean = false,
    val outOfTotal: Boolean = false,
    /** With [currency]: the balance in that currency, which is what the account shows. */
    val nativeMinor: Long? = null,
    val position: Int = 0,
    val kind: String = "cash",
) {
    fun toAccount() = Account(id, name, icon, color, openingMinor, createdAt, smsDigits, currency, openingNative, outOfBudget, outOfTotal, position, kind)

    /** The balance as this account shows it: in its own currency when it has one, else in the app's. */
    fun shownBalance(appMoney: com.leftovers.app.util.Money, whole: Boolean = false): String {
        val money = currency?.let { com.leftovers.app.util.Money(it, appMoney.exact) } ?: appMoney
        val amount = if (currency != null) nativeMinor ?: 0L else balanceMinor
        return if (whole) money.formatWhole(amount) else money.format(amount)
    }

    /** Whether the shown balance is below zero. */
    val shownNegative: Boolean get() = (if (currency != null) nativeMinor ?: 0L else balanceMinor) < 0

    /** True when a message naming account or card digits [digits] belongs to this account. */
    fun matchesDigits(digits: String?): Boolean {
        val mine = smsDigits?.filter(Char::isDigit)?.takeLast(4)
        if (digits.isNullOrEmpty() || mine.isNullOrEmpty()) return false
        // Banks show 3 or 4 digits ("XX234", "*1234"); match on what both have.
        val n = minOf(digits.length, mine.length)
        return n >= 3 && digits.takeLast(n) == mine.takeLast(n)
    }

    /**
     * True when a bank message uses this account's name as an account: "in your HBL A/C", "HDFC Bank card",
     * "credited to your Revolut account". A name on its own isn't enough ("Cash withdrawal" isn't the Cash account).
     */
    fun namedIn(text: String): Boolean = nameForms().any { form ->
        val n = Regex.escape(form)
        Regex(
            """\b$n(?:\s+bank)?\s*(?:a/c|ac|acct|account|card|credit card|debit card|wallet)\b|""" +
                """\b(?:to|in|into|from|on)\s+your\s+$n\b""",
            RegexOption.IGNORE_CASE,
        ).containsMatchIn(text)
    }

    /** The account's name, and the same without words like "Bank" or "Savings" ("HBL Bank" also answers to "HBL"). */
    private fun nameForms(): List<String> {
        val full = name.trim()
        val core = full.replace(ACCOUNT_WORDS, "").trim()
        return listOf(full, core).distinct().filter { it.length >= 2 && it.any(Char::isLetter) }
    }

    private companion object {
        val ACCOUNT_WORDS = Regex("""(?:\s+(?:bank|account|a/c|savings|saving|current|salary|card|wallet))+$""", RegexOption.IGNORE_CASE)
    }
}

/**
 * The account a bank message names by its own words, as in "in your HBL A/C" → "HBL", for a hint when none of
 * the user's accounts matches. Null when it names none.
 */
fun namedAccountIn(text: String): String? = Regex(
    """\byour\s+([A-Za-z][A-Za-z&.\- ]{0,24}?)\s+(?:bank\s+)?(?:a/c|ac|acct|account|card|credit card|debit card)\b""",
    RegexOption.IGNORE_CASE,
).find(text)?.groupValues?.get(1)?.trim()?.takeIf { it.lowercase() !in setOf("bank", "savings", "current", "the") }

/**
 * The account a bank message belongs to: the one whose last digits it names, otherwise the only one it names
 * as an account by name. Null when it's unclear, so the usual default is used.
 */
fun List<AccountWithBalance>.matchFor(text: String): AccountWithBalance? {
    val digits = com.leftovers.app.util.SmsParser.accountDigits(text)
    firstOrNull { it.matchesDigits(digits) }?.let { return it }
    return filter { it.namedIn(text) }.singleOrNull()
}

/** Money moved between two of the user's own accounts; not income or spending. */
@Entity(
    tableName = "transfers",
    foreignKeys = [
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["fromAccountId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["toAccountId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("fromAccountId"), Index("toAccountId")],
)
data class Transfer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromAccountId: Long,
    val toAccountId: Long,
    val amountMinor: Long,
    val epochDay: Long,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /**
     * For an account in its own currency: what left it, or reached it, in that currency, as the bank did it
     * ($119.50 for ₹10,000), so its balance doesn't drift with later rates. Null for accounts in the app's currency.
     */
    val fromNativeMinor: Long? = null,
    val toNativeMinor: Long? = null,
)

/**
 * A correction to an account's balance (#104): it was off from what the bank says, from entries never logged, so
 * it's set right. It moves the balance only: it's not spending or income, and stays out of budgets, Safe to spend,
 * Insights' totals and the health score, like a transfer. It shows in Activity on its day and in how the balance
 * adds up, so it's clear why the balance changed.
 */
@Entity(
    tableName = "balance_corrections",
    foreignKeys = [ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("accountId")],
)
data class BalanceCorrection(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    /** What it adds to the balance, in the app's currency: less than nothing takes away. */
    val amountMinor: Long,
    val epochDay: Long,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** For an account in its own currency: the correction in that currency, which its balance counts. */
    val nativeMinor: Long? = null,
)

/** What [account] shows: in its own currency when it has one; for a card or loan, what's owed, as a positive amount. */
fun shownAmount(account: AccountWithBalance): Long {
    val held = if (account.currency != null) account.nativeMinor ?: 0L else account.balanceMinor
    return if (AccountKind.owes(account.kind)) -held else held
}

/**
 * The correction that makes [account] show [target] (#104), as [shownAmount] reads it: in the account's own
 * currency for one that has it (counted at [rate]), what's owed for a card or loan. Null when it already does.
 */
fun correctionTo(account: AccountWithBalance, target: Long, epochDay: Long, note: String = "", rate: String? = null): BalanceCorrection? {
    val owes = AccountKind.owes(account.kind)
    val delta = (target - shownAmount(account)).let { if (owes) -it else it }
    if (delta == 0L) return null
    return if (account.currency != null) {
        BalanceCorrection(accountId = account.id, amountMinor = toAppCurrency(delta, rate), epochDay = epochDay, note = note.trim(), nativeMinor = delta)
    } else {
        BalanceCorrection(accountId = account.id, amountMinor = delta, epochDay = epochDay, note = note.trim())
    }
}

/**
 * A transfer that happens again every [everyMonths] months on [dayOfMonth] (the last day in a shorter month), such
 * as savings put aside on payday. Each time it's due it's logged as an ordinary [Transfer], from [startMonth] on.
 */
@Entity(
    tableName = "repeating_transfers",
    foreignKeys = [
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["fromAccountId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["toAccountId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("fromAccountId"), Index("toAccountId")],
)
data class RepeatingTransfer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromAccountId: Long,
    val toAccountId: Long,
    val amountMinor: Long,
    val dayOfMonth: Int,
    val startMonth: String,
    val lastPostedMonth: String? = null,
    val everyMonths: Int = 1,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** Just once, on its day (an FD maturing): it goes away once it's moved the money (#97). */
    @ColumnInfo(defaultValue = "0") val once: Boolean = false,
    /** Moves all that's in the From account on the day, not [amountMinor] (which is what it held when set up). */
    @ColumnInfo(defaultValue = "0") val whole: Boolean = false,
    /** The last day it can move money, as "yyyy-MM-dd" (#97: a recurring deposit's last instalment); null for no end. */
    val endsOn: String? = null,
) {
    /** The last day it can move money; null when it doesn't end. */
    val endDate: java.time.LocalDate? get() = endsOn?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }

    fun chargeDate(month: java.time.YearMonth): java.time.LocalDate = month.atDay(dayOfMonth.coerceIn(1, month.lengthOfMonth()))

    /** When it last moved money, for a list to show; null before the first time. */
    fun lastDate(): java.time.LocalDate? = lastPostedMonth?.let { chargeDate(java.time.YearMonth.parse(it)) }

    fun isDueIn(month: java.time.YearMonth): Boolean {
        val start = java.time.YearMonth.parse(startMonth)
        if (month < start) return false
        if (once) return month == start && lastPostedMonth == null
        endDate?.let { if (chargeDate(month) > it) return false }
        val months = (month.year - start.year) * 12 + (month.monthValue - start.monthValue)
        return months % everyMonths.coerceAtLeast(1) == 0
    }

    /** Every date it's due from the month after the last one logged up to [today], oldest first. */
    fun dueDates(today: java.time.LocalDate): List<Pair<java.time.YearMonth, java.time.LocalDate>> {
        var month = lastPostedMonth?.let { java.time.YearMonth.parse(it).plusMonths(1) } ?: java.time.YearMonth.parse(startMonth)
        val out = mutableListOf<Pair<java.time.YearMonth, java.time.LocalDate>>()
        while (month <= java.time.YearMonth.from(today)) {
            if (isDueIn(month)) chargeDate(month).takeIf { it <= today }?.let { out += month to it }
            month = month.plusMonths(1)
        }
        return out
    }

    /** It has an end, and every transfer up to it has been made: nothing more will move. */
    val isOver: Boolean get() {
        val end = endDate ?: return false
        var month = lastPostedMonth?.let { java.time.YearMonth.parse(it).plusMonths(1) } ?: java.time.YearMonth.parse(startMonth)
        while (month <= java.time.YearMonth.from(end)) {
            if (isDueIn(month)) return false
            month = month.plusMonths(1)
        }
        return true
    }

    /** The next date it will move money, from [today] on. */
    fun nextDate(today: java.time.LocalDate = java.time.LocalDate.now()): java.time.LocalDate {
        val afterLogged = lastPostedMonth?.let { java.time.YearMonth.parse(it).plusMonths(1) }
        var month = listOfNotNull(java.time.YearMonth.from(today), java.time.YearMonth.parse(startMonth), afterLogged).max()
        repeat(everyMonths.coerceAtLeast(1) + 1) {
            if (isDueIn(month)) return chargeDate(month)
            month = month.plusMonths(1)
        }
        return chargeDate(month)
    }
}

/** A payment spotted in a bank SMS or an email, waiting for the user to confirm or dismiss it. */
@Entity(tableName = "sms_suggestions")
data class SmsSuggestion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMinor: Long,
    val merchant: String,
    val sender: String,
    val epochDay: Long,
    /** A hash for spotting repeats, never the message itself. */
    val body: String,
    val receivedAt: Long = System.currentTimeMillis(),
    /** Where it was spotted: [SOURCE_SMS], [SOURCE_EMAIL] or [SOURCE_APP] (a payment app's notification). */
    @ColumnInfo(defaultValue = SOURCE_SMS) val source: String = SOURCE_SMS,
    /** Last digits of the account or card the message named, if any. */
    val accountDigits: String? = null,
    /** Money coming in ("credited", "received"), suggested as income rather than an expense. */
    @ColumnInfo(defaultValue = "0") val isIncome: Boolean = false,
    /** The account the message matched, by its last digits or its name (see [matchFor]). */
    val accountId: Long? = null,
    /** The currency the amount is in, when it isn't the app's ("USD 12.99 spent"): [amountMinor] is in it. */
    val currency: String? = null,
    /** Money between your own accounts ([com.leftovers.app.util.SmsParser.Move]'s name): offered as a transfer. */
    val move: String? = null,
    /** For a [move], the last digits of the account or card it went to. */
    val toDigits: String? = null,
) {
    companion object {
        const val SOURCE_SMS = "sms"
        const val SOURCE_EMAIL = "email"
        const val SOURCE_APP = "app"
    }
}

/**
 * A message that has already become a suggestion, kept after the suggestion is added or dismissed, so a later
 * email check never brings it back. Only the message's hash is kept, and only for [SmsRepository.SEEN_DAYS] days.
 */
@Entity(tableName = "seen_messages")
data class SeenMessage(
    @PrimaryKey val hash: String,
    val seenAt: Long,
)
