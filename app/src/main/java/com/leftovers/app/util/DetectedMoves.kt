package com.leftovers.app.util

import com.leftovers.app.data.AccountKind
import com.leftovers.app.data.AccountWithBalance
import com.leftovers.app.data.SmsSuggestion
import java.math.BigDecimal
import java.math.RoundingMode

/** What Home does with a detected payment that isn't plain spending: money between your accounts, or in another currency. */
object DetectedMoves {
    /** The two accounts a detected move is between. */
    data class Between(val from: AccountWithBalance, val to: AccountWithBalance)

    private val cashName = Regex("""\b(cash|wallet)\b""", RegexOption.IGNORE_CASE)

    /**
     * The accounts [s] moves money between, when it's a move and both are known and different: cash goes to an
     * account called Cash or Wallet, a card bill to the card it names (or your only card, when its digits aren't saved), a transfer to the account
     * whose digits it names. It leaves the account the message matched, else the one its digits name, else
     * [defaultId]. Null otherwise, and for accounts in their own currency, so it's added as it reads.
     */
    fun between(s: SmsSuggestion, accounts: List<AccountWithBalance>, defaultId: Long?): Between? {
        val move = s.move ?: return null
        if (s.currency != null) return null
        fun byDigits(d: String?) = d?.let { digits -> accounts.firstOrNull { it.matchesDigits(digits) } }
        val to = when (move) {
            SmsParser.Move.CASH.name -> accounts.firstOrNull { it.kind == AccountKind.CASH && it.smsDigits.isNullOrBlank() && cashName.containsMatchIn(it.name) }
            // The card it names; else your only card, if the app doesn't know its digits (so it isn't another card).
            SmsParser.Move.CARD.name -> byDigits(s.toDigits) ?: accounts.filter { it.kind == AccountKind.CARD }.singleOrNull()
                ?.takeIf { s.toDigits == null || it.smsDigits.isNullOrBlank() }
            else -> byDigits(s.toDigits)
        } ?: return null
        // A card's own "payment received" names the card, so the account it matched may be the one paid: skipped.
        val from = sequenceOf(s.accountId?.let { id -> accounts.firstOrNull { it.id == id } }, byDigits(s.accountDigits), accounts.firstOrNull { it.id == defaultId })
            .firstOrNull { it != null && it.id != to.id } ?: return null
        if (from.currency != null || to.currency != null) return null
        return Between(from, to)
    }

    /**
     * [s]'s amount in the app's currency, at the rate last used for its currency in [rates] (one unit's worth,
     * "84"); its own amount when it's in the app's currency, null when there's no rate yet.
     */
    fun inAppCurrency(s: SmsSuggestion, rates: Map<String, String>): Long? {
        val code = s.currency ?: return s.amountMinor
        val rate = rates[code]?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return null
        return BigDecimal.valueOf(s.amountMinor).multiply(rate).setScale(0, RoundingMode.HALF_UP).toLong()
    }
}
