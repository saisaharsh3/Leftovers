package com.leftovers.app.util

/**
 * Recognises "money left your account" bank/UPI messages, e.g.
 * "Rs.250.00 debited from A/c XX1234 to VPA swiggy@icici on 05-10-26".
 */
object SmsParser {
    private val debitWords = Regex(
        // "Dr. from A/C" is Bank of Baroda's "debited".
        // "Transaction of", "payment of", "charged", "transferred" and "UPI txn" are how cards, billers and some banks say it.
        """\b(debited|spent|paid|sent|withdrawn|withdrawal|wdl|purchase|txn of|transaction of|payment of|debit|charged|transferred|upi txn|send money|cash ?out|thank you for using|used at|used for)\b|\bdr\.?\s+(from|to)\b|""" +
            // Other languages banks write in: Italian, Spanish, French, German, Portuguese, and Russian in Latin letters (#77).
            """\b(acquisto|addebito|bonifico|pagamento|prelievo|compra|pago|cargo|retiro|paiement|achat|retrait|pr[ée]l[èe]vement|""" +
            """zahlung|kartenzahlung|abbuchung|lastschrift|[üu]berweisung|abhebung|levantamento|transfer[êe]ncia|oplata|spisanie|pokupka|snyatie)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val creditOnly = Regex(
        """\b(credited|received|refund|cashback|versamento|accredito|abono|ingreso|cr[ée]dit[ée]|gutschrift|eingang|dep[óo]sito|zachislenie|popolnenie)\b""",
        RegexOption.IGNORE_CASE,
    )
    /**
     * Messages that aren't a completed payment. Banks add "never share your OTP" and "if you have not requested
     * this" to real alerts, so only an actual OTP, a collect request or a reminder counts here.
     */
    private val ignore = Regex(
        """(\bis your (otp|one time password)\b|\b(otp|one time password) (is|for)\b|\bverification code\b|""" +
            """\bhas requested\b|\brequested money\b|\bcollect request\b|\bwill be debited\b|\b(payment|amount|minimum) due\b|""" +
            """\bdue (date|on)\b|\b(declined|failed|unsuccessful)\b)""",
        RegexOption.IGNORE_CASE,
    )
    /** Offers mention amounts too ("get Rs 100 cashback"): skipped unless the money actually moved. */
    private val promo = Regex("""(\d+\s?% off|\boffers?\b|\bsale\b|\bcoupon|\bvoucher|\bwin\b|\bup ?to\b|\bapply now\b|\bpre-?approved\b|\beligible\b)""", RegexOption.IGNORE_CASE)
    private val moved = Regex("""\b(debited|credited|spent|paid|sent|received|withdrawn|charged|transferred|eseguito|effettuato|oplata)\b""", RegexOption.IGNORE_CASE)
    /** "debited by 500.0" (SBI and others write the amount with no currency); Union Bank writes "Rs:200.00". */
    private val bareAmount = Regex(
        """\b(?:debited|spent|paid|sent|withdrawn|credited|received)\s+(?:by|with|for|of)?\s*(?:rs[.:]?|inr[.:]?|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b""",
        RegexOption.IGNORE_CASE,
    )
    /** The account or card digits a message names, e.g. "A/C *1234", "Acct XX234", "Card ending 1234". */
    private val accountRef = Regex(
        """\b(?:a/c|ac|acct|account|card)(?:\s*(?:no\.?|number))?(?:\s+ending(?:\s+in|\s+with)?)?[\s:.-]*[xX*]*\s*(\d{3,18})\b""",
        RegexOption.IGNORE_CASE,
    )

    /** The last digits of the account or card in [body], if it names one. */
    fun accountDigits(body: String): String? = accountRef.find(body)?.groupValues?.get(1)?.takeLast(4)

    /** Money moved between your own accounts, which is neither spending nor income. */
    enum class Move {
        /** Cash taken out at an ATM or a counter: into your Cash account. */
        CASH,
        /** A credit card's bill paid: into the card's account. */
        CARD,
        /** Sent to another account by its number; yours, if the app knows it. */
        OWN,
    }

    /** A failed payment's money coming back: money in, even though the message says "failed". */
    private val reversal = Regex("""\b(reversed|reversal|refunded)\b""", RegexOption.IGNORE_CASE)
    /** "will be reversed within 48 hours": not back yet. */
    private val notYet = Regex("""\bwill be (reversed|refunded|credited)\b""", RegexOption.IGNORE_CASE)
    private val cash = Regex("""\b(atm|cash withdrawal|cash wdl|atm wdl|withdrawn at)\b""", RegexOption.IGNORE_CASE)
    /** "towards your Credit Card XX4321", "to your SBI Card", "credit card bill": a card's bill being paid. */
    private val cardBill = Regex(
        """\b(?:towards|to)\s+your\s+(?:[A-Za-z]+\s+){0,3}?(?:credit\s+)?card\b|\b(?:towards|to|for)\s+(?:the\s+)?credit\s+card\b|""" +
            """\bcredit\s*card\s+(?:bill|dues)\b|\bcard\s+(?:bill|dues)\s+payment\b""",
        RegexOption.IGNORE_CASE,
    )
    private val refundLike = Regex("""\b(refund\w*|cashback|reversed|reversal)\b""", RegexOption.IGNORE_CASE)
    /** "to A/c XX5678", "to your account 5678", "transferred to a/c **5678": the account it went to. */
    private val toAccount = Regex(
        """\bto\s+(?:your\s+)?(?:a/c|ac|acct|account)(?:\s*(?:no\.?|number))?[\s:.-]*[xX*]*\s*(\d{3,18})\b""",
        RegexOption.IGNORE_CASE,
    )
    /** A card named with its digits: "Credit Card XX4321", "card ending 4321". */
    private val cardRef = Regex("""\bcard(?:\s+ending(?:\s+in|\s+with)?)?[\s:.-]*[xX*]*\s*(\d{3,18})\b""", RegexOption.IGNORE_CASE)
    /** An account (not a card) named with its digits: "from A/c XX1234". */
    private val accountOnlyRef = Regex("""\b(?:a/c|ac|acct|account)(?:\s*(?:no\.?|number))?[\s:.-]*[xX*]*\s*(\d{3,18})\b""", RegexOption.IGNORE_CASE)
    /** "to X", "at X", or the shop after the date, as ICICI cards write it: "on 07-Oct-26 on MYNTRA". */
    private val merchant = Regex(
        """(?:\b(?:at|to|towards|vpa|info:?)|(?<=\d{2}[-/ ][A-Za-z0-9]{2,3}[-/ ]\d{2,4}\s)on)\s+([A-Za-z0-9@._&' -]{2,40}?)(?=\s+(?:on|via|ref\w*|upi|txn|avl|avail|from|using)\b|\s*[(\[]|[.,;]|$)""",
        RegexOption.IGNORE_CASE,
    )
    /** The payee in a UPI narration: "UPI/P2A/971133155005/DHULIPALA S N V S K" or "UPI/DR/123456/SWIGGY/YESB". */
    private val upiNarration = Regex("""\bUPI/(?:[A-Z0-9]{1,6}/)*\d{6,}/([A-Za-z][A-Za-z0-9 .&'-]{1,40}?)\s*(?=/|\n|$|\s{2}|\s+(?:on|via|ref\w*|avl|avail)\b|[,;]|\.\s)""", RegexOption.IGNORE_CASE)
    /** An autopay names who it's for: "auto-debited ... for NETFLIX mandate". */
    private val mandate = Regex("""\bfor\s+([A-Za-z][A-Za-z0-9 .&'-]{1,30}?)\s+(?:mandate|autopay|auto-?pay|subscription|standing instruction)\b""", RegexOption.IGNORE_CASE)
    /** "to block UPI", "to report", "at your branch": footer phrases, not a payee. */
    private val notPayee = Regex(
        """^(block|report|avoid|know|view|check|call|contact|dial|sms|visit|reach|login|log|unsubscribe|update|change|help|keep|protect|ensure|receive|stop|your|you|us|our|the|this|be|any|all|bank|branch|upi|card|wallet|credit|debit|neft|imps|rtgs|transfer|cheque|chq|clearing|cash|mobile|net ?banking|rs|inr)\b|^\+?\d{6,}""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Who was paid, from bank message or email [text]: the UPI narration first, then "to X" / "at X",
     * skipping footer phrases. Empty when nobody is named.
     */
    fun payee(text: String, words: Regex = merchant): String {
        val candidates = sequenceOf(upiNarration.find(text), mandate.find(text)) + words.findAll(text)
        return candidates.filterNotNull().map { m ->
            m.groupValues[1].trim()
                .substringBefore('@')
                // bKash: "to 01XXXXXXXXX successful", "to Merchant is successful".
                .replace(Regex("""\s+(is\s+)?successful\w*$""", RegexOption.IGNORE_CASE), "")
                // "from AMAZON credited to your A/c": the name, not what happened to the money.
                .replace(Regex("""\s+(?:has been |have been |is |was )?(?:credited|debited|received|refunded|reversed|processed|transferred)\b.*$""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""^(vpa|upi|merchant)\s+""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s+"""), " ")
        }.firstOrNull {
            it.length >= 2 && !it.contains("a/c", true) && !it.matches(Regex("""[xX*\d ]+""")) && !notPayee.containsMatchIn(it)
        }?.let(::tidyName).orEmpty()
    }

    /** "ZOMATO" → "Zomato", "DHULIPALA S N V S K" → "Dhulipala S N V S K"; mixed case stays as written. */
    private fun tidyName(name: String): String {
        val shouted = name.any { it.isLetter() } && name == name.uppercase()
        val words = if (shouted) name.lowercase().split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } } else name
        return words.replaceFirstChar { it.uppercase() }
    }

    /**
     * [merchant] is who was paid, or for [isIncome] who the money came from. [currency] is the ISO code the amount
     * was written in, when the message says. A [move] is money between your own accounts, from the one ending
     * [fromDigits] to the one ending [toDigits], where the message names them.
     */
    data class Parsed(
        val amountMinor: Long,
        val merchant: String,
        val isIncome: Boolean = false,
        val currency: String? = null,
        val move: Move? = null,
        val fromDigits: String? = null,
        val toDigits: String? = null,
    )

    /** Who money came from: "received from AL RAJHI B MCB in your A/C", "credited from VPA x@y on", "credited by ACME CORP". */
    private val creditFrom = Regex(
        """\b(?:from|sender:?|by)\s+([A-Za-z0-9@._&' -]{2,40}?)(?=\s+(?:on|in|into|via|ref\w*|upi|txn|to|at|for|a/c|ac|acct)\b|\s*[(\[]|[.,;]|$)""",
        RegexOption.IGNORE_CASE,
    )

    /** Who money coming in was from, in a bank message or email; empty when it doesn't say. */
    fun payer(text: String): String = payee(text, creditFrom)

    /** What the parser made of a message, with a plain reason; used by the "Test a message" box. */
    data class Check(val parsed: Parsed?, val reason: String)

    /** [extraWords] are the user's own keywords that also mark a message as a payment. */
    fun parse(body: String, extraWords: Collection<String> = emptyList()): Parsed? = check(body, extraWords).parsed

    /**
     * What a message is: a payment, money in, or money moved between your own accounts. [home] is the app's
     * currency, to pick the amount in it when a message names two.
     */
    fun check(message: String, extraWords: Collection<String> = emptyList(), home: String? = null): Check {
        // bKash writes "Tk. 100to Merchant": the amount runs into the next word.
        val body = message.replace(Regex("""(\d)(to|from)\b""", RegexOption.IGNORE_CASE), "$1 $2")
        // A failed payment's money coming back is money in (unless it's only promised), "failed" or not.
        if (reversal.containsMatchIn(body) && !notYet.containsMatchIn(body) && !otpOnly.containsMatchIn(body)) {
            val amount = MoneyText.paidAmount(body, home)
                ?: bareAmount.find(body)?.groupValues?.get(1)?.let(MoneyText::toMinor)?.let { MoneyText.Amount(it, null) }
                ?: return Check(null, "No amount found. It needs a currency next to the number, like Rs 250, $12.50 or 45 AED.")
            val who = payer(body).ifEmpty { payee(body) }.ifEmpty { "Refund" }
            return Check(Parsed(amount.minor, who, isIncome = true, currency = amount.currency), "Money back")
        }
        ignore.find(body)?.let { return Check(null, "Skipped: it says \"${it.value}\", like an OTP, a reminder or a failed payment.") }
        // "credited" or "received" without "debited" is money coming in, suggested as income.
        val income = creditOnly.containsMatchIn(body) && !Regex("debited|addebito", RegexOption.IGNORE_CASE).containsMatchIn(body)
        val custom = extraWords.firstOrNull { it.isNotBlank() && body.contains(it.trim(), ignoreCase = true) }
        if (promo.containsMatchIn(body) && !moved.containsMatchIn(body)) {
            return Check(null, "Skipped: it reads like an offer, not money that moved.")
        }
        if (!income && !debitWords.containsMatchIn(body) && custom == null) {
            return Check(null, "Not a payment: no word like \"debited\", \"spent\", \"paid\" or \"credited\". If your bank uses another word, add it as a keyword.")
        }
        // Any currency, symbol or code, before or after the number (see MoneyText).
        // Not the balance or the card's limit: "Avl Bal Rs.12,000 after debit of Rs.500" is 500.
        val amount = MoneyText.paidAmount(body, home)
            ?: bareAmount.find(body)?.groupValues?.get(1)?.let(MoneyText::toMinor)?.let { MoneyText.Amount(it, null) }
            ?: return Check(null, "No amount found. It needs a currency next to the number, like Rs 250, $12.50 or 45 AED.")
        val minor = amount.minor
        moveIn(body, income)?.let { return Check(it.copy(amountMinor = minor, currency = amount.currency), "Between your accounts: ${it.merchant.lowercase()}") }
        if (income) return Check(Parsed(minor, payer(body), isIncome = true, currency = amount.currency), "Money in")
        val who = payee(body)
        val via = if (custom != null && !debitWords.containsMatchIn(body)) " (found by your keyword \"${custom.trim()}\")" else ""
        return Check(Parsed(minor, who, currency = amount.currency), "Payment$via")
    }

    private val otpOnly = Regex("""\bis your (otp|one time password)\b|\b(otp|one time password) (is|for)\b|\bverification code\b""", RegexOption.IGNORE_CASE)

    /**
     * Money moved between your own accounts, read from [body]: a card bill paid (the card's own "payment received"
     * too), cash taken out, or money sent to an account by its number. Not refunds, which are money in. The amount
     * is filled in by the caller.
     */
    internal fun moveIn(body: String, income: Boolean): Parsed? {
        if (refundLike.containsMatchIn(body)) return null
        if (cardBill.containsMatchIn(body)) {
            val card = cardRef.find(body)?.groupValues?.get(1)?.takeLast(4)
            val from = accountOnlyRef.findAll(body).map { it.groupValues[1].takeLast(4) }.firstOrNull { it != card }
            return Parsed(0, "Card bill", move = Move.CARD, fromDigits = from, toDigits = card)
        }
        if (income) return null
        if (cash.containsMatchIn(body)) return Parsed(0, "Cash withdrawal", move = Move.CASH, fromDigits = accountDigits(body))
        toAccount.find(body)?.let { m ->
            val to = m.groupValues[1].takeLast(4)
            val from = accountRef.findAll(body).map { it.groupValues[1].takeLast(4) }.firstOrNull { it != to }
            return Parsed(0, payee(body).ifEmpty { "Transfer" }, move = Move.OWN, fromDigits = from, toDigits = to)
        }
        return null
    }
}
