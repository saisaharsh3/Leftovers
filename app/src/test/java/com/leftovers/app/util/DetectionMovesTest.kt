package com.leftovers.app.util

import com.leftovers.app.data.AccountKind
import com.leftovers.app.data.AccountWithBalance
import com.leftovers.app.data.SmsSuggestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Foreign amounts, money between your own accounts, reversals and payer names in detected payments. */
class DetectionMovesTest {
    private fun sms(text: String, home: String? = "INR") = SmsParser.check(text, home = home).parsed

    // 1. Foreign currency

    @Test fun cardUsedAbroadKeepsItsCurrency() {
        val p = sms("USD 12.99 spent on your HDFC Bank Credit Card XX4321 at NETFLIX.COM on 05-12-26")!!
        assertEquals(1299L, p.amountMinor)
        assertEquals("USD", p.currency)
        assertFalse(p.isIncome)
        assertNull(p.move)
    }

    @Test fun euroSymbolIsEuros() {
        val p = sms("Your card XX4321 was charged €45.00 at BOOKING.COM")!!
        assertEquals(4500L, p.amountMinor)
        assertEquals("EUR", p.currency)
    }

    @Test fun appCurrencyAmountWinsWhenBothAreNamed() {
        val p = sms("Rs.1,085.20 spent on Card XX4321 at NETFLIX.COM for USD 12.99")!!
        assertEquals(108520L, p.amountMinor)
        // "Rs" names no single currency: taken as the app's.
        assertNull(p.currency)
        val q = sms("USD 12.99 spent on Card XX4321 at NETFLIX.COM. INR 1,085.20 charged")!!
        assertEquals(108520L, q.amountMinor)
        assertEquals("INR", q.currency)
    }

    @Test fun ambiguousSymbolsNameNoCurrency() {
        assertNull(sms("Rs.250.00 debited from A/c XX1234 to VPA swiggy@icici on 05-10-26")!!.currency)
        assertNull(sms("You spent $12.50 at STARBUCKS with card 1234", home = "USD")!!.currency)
        assertEquals("INR", sms("₹250 debited from A/c XX1234 to VPA swiggy@icici")!!.currency)
    }

    @Test fun emailKeepsItsCurrency() {
        val p = EmailParser.parse("Transaction alert", "HDFC Bank", "USD 20.00 spent on your card XX4321 at APPLE.COM/BILL on 05-12-26", home = "INR")!!
        assertEquals(2000L, p.amountMinor)
        assertEquals("USD", p.currency)
    }

    @Test fun convertsAtTheSavedRate() {
        val s = SmsSuggestion(amountMinor = 1299, merchant = "Netflix", sender = "", epochDay = 0, body = "", currency = "USD")
        assertEquals(109116L, DetectedMoves.inAppCurrency(s, mapOf("USD" to "84")))
        assertEquals(108544L, DetectedMoves.inAppCurrency(s, mapOf("USD" to "83.56"))) // 1,085.4444 → 1,085.44
        assertNull(DetectedMoves.inAppCurrency(s, emptyMap()))
        assertNull(DetectedMoves.inAppCurrency(s, mapOf("USD" to "0")))
        assertNull(DetectedMoves.inAppCurrency(s, mapOf("USD" to "abc")))
        assertEquals(500L, DetectedMoves.inAppCurrency(s.copy(amountMinor = 500, currency = null), emptyMap()))
    }

    // 2. Money between your own accounts

    @Test fun atmWithdrawalIsCash() {
        val p = sms("Rs.2000 withdrawn at ATM S1AW000123 from A/c XX1234 on 05-12-26")!!
        assertEquals(SmsParser.Move.CASH, p.move)
        assertEquals("1234", p.fromDigits)
        assertEquals("Cash withdrawal", p.merchant)
        assertEquals(200000L, p.amountMinor)
        assertFalse(p.isIncome)
        val q = sms("Cash withdrawal of Rs 3000 at ATM from A/c XX1234")!!
        assertEquals(SmsParser.Move.CASH, q.move)
    }

    @Test fun cardBillPaymentIsAMoveNotIncome() {
        val received = sms("Payment of Rs 15,000 received towards your Credit Card XX4321. Thank you.")!!
        assertEquals(SmsParser.Move.CARD, received.move)
        assertEquals("4321", received.toDigits)
        assertNull(received.fromDigits)
        assertFalse(received.isIncome)
        assertEquals(1500000L, received.amountMinor)
        val paid = sms("You have paid Rs.2,500 to your SBI Card XX4321 from A/c XX1234")!!
        assertEquals(SmsParser.Move.CARD, paid.move)
        assertEquals("4321", paid.toDigits)
        assertEquals("1234", paid.fromDigits)
        val email = EmailParser.parse("Payment received", "SBI Card", "We have received payment of Rs.15,000 towards your SBI Card XX4321")!!
        assertEquals(SmsParser.Move.CARD, email.move)
        assertFalse(email.isIncome)
    }

    @Test fun ownAccountTransfer() {
        val p = sms("Rs.5,000 debited from A/c XX1234 to A/c XX5678 on 05-12-26. IMPS Ref 123456")!!
        assertEquals(SmsParser.Move.OWN, p.move)
        assertEquals("1234", p.fromDigits)
        assertEquals("5678", p.toDigits)
    }

    @Test fun purchasesAndRefundsAreNotMoves() {
        assertNull(sms("Rs.500 spent on your Credit Card XX4321 at AMAZON on 05-12-26")!!.move)
        assertNull(sms("Thank you for using your credit card XX4321 for Rs 500 at AMAZON")!!.move)
        val refund = sms("Refund of Rs.499 credited to your card XX4321 from AMAZON")!!
        assertNull(refund.move)
        assertTrue(refund.isIncome)
        assertNull(sms("Rs.250.00 debited from A/c XX1234 to VPA swiggy@icici on 05-10-26")!!.move)
    }

    private fun account(id: Long, name: String, digits: String? = null, kind: String = AccountKind.CASH, currency: String? = null) =
        AccountWithBalance(id, name, "", 0, 0, 0, digits, 0, currency = currency, kind = kind)

    private val accounts = listOf(
        account(1, "HDFC Savings", "1234"),
        account(2, "Cash"),
        account(3, "SBI Card", "4321", AccountKind.CARD),
        account(4, "ICICI", "5678"),
    )

    private fun suggestion(move: String, from: String? = null, to: String? = null, accountId: Long? = null) =
        SmsSuggestion(amountMinor = 100, merchant = "", sender = "", epochDay = 0, body = "", accountDigits = from, accountId = accountId, move = move, toDigits = to)

    @Test fun resolvesTheAccountsOfAMove() {
        val cash = DetectedMoves.between(suggestion("CASH", from = "1234"), accounts, defaultId = 4)!!
        assertEquals(1L to 2L, cash.from.id to cash.to.id)
        val bill = DetectedMoves.between(suggestion("CARD", from = "1234", to = "4321"), accounts, defaultId = 4)!!
        assertEquals(1L to 3L, bill.from.id to bill.to.id)
        // The card's own message names only the card: it's paid from the default account.
        val cardOnly = DetectedMoves.between(suggestion("CARD", to = "4321"), accounts, defaultId = 4)!!
        assertEquals(4L to 3L, cardOnly.from.id to cardOnly.to.id)
        // The card's message matched the card by name: paid from the default account.
        val named = DetectedMoves.between(suggestion("CARD", to = "4321", accountId = 3), accounts, defaultId = 1)!!
        assertEquals(1L to 3L, named.from.id to named.to.id)
        // No digits for the card: your only card.
        assertEquals(3L, DetectedMoves.between(suggestion("CARD", from = "1234"), accounts, 4)!!.to.id)
        // Digits named, but your only card has none saved: that card.
        val noDigits = accounts.map { if (it.id == 3L) it.copy(smsDigits = null) else it }
        assertEquals(3L, DetectedMoves.between(suggestion("CARD", from = "1234", to = "8888"), noDigits, 4)!!.to.id)
        val own = DetectedMoves.between(suggestion("OWN", from = "1234", to = "5678"), accounts, defaultId = 2)!!
        assertEquals(1L to 4L, own.from.id to own.to.id)
    }

    @Test fun unresolvedMovesAreAddedAsTheyRead() {
        // Someone else's account.
        assertNull(DetectedMoves.between(suggestion("OWN", from = "1234", to = "9999"), accounts, 4))
        // A card the app doesn't know, when your only card has other digits.
        assertNull(DetectedMoves.between(suggestion("CARD", from = "1234", to = "8888"), accounts, 4))
        // Two cards, neither named.
        assertNull(DetectedMoves.between(suggestion("CARD", from = "1234"), accounts + account(6, "Amex", kind = AccountKind.CARD), 4))
        // No Cash account.
        assertNull(DetectedMoves.between(suggestion("CASH", from = "1234"), accounts.filterNot { it.id == 2L }, 4))
        // From and to the same account.
        assertNull(DetectedMoves.between(suggestion("OWN", from = "5678", to = "5678"), accounts, 4))
        // An account in its own currency.
        val usd = accounts + account(5, "Wise USD", "7777", currency = "USD")
        assertNull(DetectedMoves.between(suggestion("OWN", from = "1234", to = "7777"), usd, 4))
        // Not a move at all.
        assertNull(DetectedMoves.between(suggestion("OWN").copy(move = null), accounts, 4))
    }

    // 3. Reversals

    @Test fun reversalIsMoneyBack() {
        val p = sms("Rs.250 debited for failed UPI txn on 05-12-26 has been reversed to your A/c XX1234")!!
        assertTrue(p.isIncome)
        assertEquals(25000L, p.amountMinor)
        assertNull(sms("UPI txn of Rs.250 failed. Amount debited will be reversed within 48 hours"))
        assertNull(sms("Your payment of Rs.250 failed"))
        val email = EmailParser.parse("Transaction reversed", "HDFC Bank", "Rs.250 for your failed payment to SWIGGY has been reversed")!!
        assertTrue(email.isIncome)
        assertEquals(25000L, email.amountMinor)
    }

    // 4. Names

    @Test fun payerNames() {
        assertEquals("Acme Corp", sms("INR 75,000.00 credited to your A/c XX1234 by ACME CORP on 01-12-26")!!.merchant)
        assertEquals("Amazon", sms("Refund of Rs.499.00 from AMAZON credited to your A/c XX1234")!!.merchant)
        // "by NEFT" and "by Rs" aren't payers.
        assertEquals("", sms("Rs.500 credited to your A/c XX1234 by NEFT on 01-12-26")!!.merchant)
        assertEquals("", sms("Your A/c XX1234 is credited by Rs.500.00 on 01-12-26")!!.merchant)
    }
}
