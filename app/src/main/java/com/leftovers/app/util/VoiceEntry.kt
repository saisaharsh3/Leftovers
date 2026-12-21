package com.leftovers.app.util

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Reads an entry said out loud (#98): "spent 250 on coffee at Starbucks yesterday", "got 50,000 salary",
 * "Uber 180". Only what's said is used, on the phone; the add screen opens filled in to check before saving.
 */
object VoiceEntry {
    /**
     * [amountMinor] is null when no amount was heard. [category] is one of the names given to [read] that was said,
     * [note] what's left once the amount, the day and words like "spent" are taken out.
     */
    data class Heard(
        val amountMinor: Long?,
        val isIncome: Boolean,
        val category: String?,
        val note: String,
        val date: LocalDate?,
    )

    private val incomeWords = Regex("""\b(received|receive|got paid|got|earned|salary|income|credited|refund(ed)?|cashback|bonus)\b""", RegexOption.IGNORE_CASE)
    /** A bare number, as speech gives it: "250", "1,250", "99.50". */
    private val number = Regex("""(?<![\w.])\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?(?![\w])|(?<![\w.])\d+(?:\.\d{1,2})?(?![\w])""")
    private val currencyWords = Regex("""\b(rupees?|rs\.?|inr|bucks|dollars?|euros?|pounds?|dirhams?)\b|[₹$€£]""", RegexOption.IGNORE_CASE)
    /** Words that say what happened, not what it was for: trimmed from the start and end of the note. */
    private val filler = setOf(
        "i", "i've", "ive", "have", "has", "just", "spent", "spend", "paid", "pay", "bought", "buy", "add", "added", "log",
        "expense", "income", "an", "a", "the", "of", "for", "on", "at", "to", "from", "in", "with", "and", "my", "me",
        "received", "receive", "got", "earned", "credited", "was", "it", "please",
    )
    private val weekdays = DayOfWeek.entries.associateBy { it.name.lowercase() }

    fun read(text: String, categories: List<String>, today: LocalDate): Heard {
        var rest = " ${text.trim()} "
        // The day: "day before yesterday", "yesterday", "today", or "last Monday" / "on Monday" (the latest one before today).
        var date: LocalDate? = null
        fun take(r: Regex, day: () -> LocalDate) {
            r.find(rest)?.let { m -> if (date == null) { date = day(); rest = rest.removeRange(m.range).let { " $it " } } }
        }
        take(Regex("""\bday before yesterday\b""", RegexOption.IGNORE_CASE)) { today.minusDays(2) }
        take(Regex("""\byesterday\b""", RegexOption.IGNORE_CASE)) { today.minusDays(1) }
        take(Regex("""\btoday\b""", RegexOption.IGNORE_CASE)) { today }
        Regex("""\b(?:last |on )?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""", RegexOption.IGNORE_CASE).find(rest)?.let { m ->
            if (date == null) {
                val dow = weekdays.getValue(m.groupValues[1].lowercase())
                var d = today.minusDays(1)
                while (d.dayOfWeek != dow) d = d.minusDays(1)
                date = d
                rest = " " + rest.removeRange(m.range) + " "
            }
        }

        // The amount: with a currency ("₹250", "250 rupees") first, else the first bare number.
        val money = MoneyText.paidAmount(rest)?.minor
        val bare = number.find(rest)
        val amount = money ?: bare?.value?.let(MoneyText::toMinor)
        if (amount != null) {
            // Take the number (and a currency next to it) out of what's left.
            rest = rest.replace(number, " ")
        }
        rest = rest.replace(currencyWords, " ")

        val income = incomeWords.containsMatchIn(text)
        // A category said by name, the longest one that fits ("Food & Dining" over "Food").
        val said = categories.filter { name ->
            val words = name.lowercase().split(Regex("""[^a-z0-9]+""")).filter { it.length > 1 }
            words.isNotEmpty() && Regex("""\b${Regex.escape(name.lowercase())}\b""").containsMatchIn(rest.lowercase()) ||
                (words.size > 1 && words.all { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(rest.lowercase()) })
        }.maxByOrNull { it.length }

        val words = rest.replace(Regex("""[^\p{L}\p{N}&'.-]+"""), " ").split(' ').map { it.trim('.', '-') }.filter { it.isNotBlank() }.toMutableList()
        while (words.isNotEmpty() && words.first().lowercase() in filler) words.removeAt(0)
        while (words.isNotEmpty() && words.last().lowercase() in filler) words.removeAt(words.lastIndex)
        val note = words.joinToString(" ").replaceFirstChar { it.uppercase() }
        return Heard(amount, income, said, note, date)
    }
}
