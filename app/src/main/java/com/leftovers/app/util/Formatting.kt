package com.leftovers.app.util

import androidx.compose.runtime.staticCompositionLocalOf
import com.leftovers.app.data.TxType
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

/**
 * Formats minor-unit amounts (amount × 100) in the user's chosen currency. [exact] (#88): every amount with its
 * cents (12.00, 1,607.40), and headline numbers too, instead of rounding them to whole units.
 */
class Money(currencyCode: String, val exact: Boolean = false) {
    val currency: Currency =
        runCatching { Currency.getInstance(currencyCode) }.getOrElse { Currency.getInstance("USD") }

    // Indian Rupee reads best with lakh/crore grouping (1,00,000).
    private val locale: Locale =
        if (currency.currencyCode == "INR") Locale.forLanguageTag("en-IN") else Locale.getDefault()

    private val formatter = NumberFormat.getCurrencyInstance(locale).also { it.currency = currency }

    val symbol: String = currency.getSymbol(locale)

    // How many decimals the currency has, for [exact]: 2 for euros and dollars, none for yen.
    private val cents = currency.defaultFractionDigits.coerceIn(0, 2)

    /** "₹ INR", or just "AED" when the currency has no symbol of its own. */
    val label: String = if (symbol.equals(currency.currencyCode, ignoreCase = true)) currency.currencyCode else "$symbol ${currency.currencyCode}"

    // A symbol made of letters ("AED", "CHF") needs a space before the number: "AED 250", not "AED250".
    private val wordSymbol = symbol.isNotEmpty() && symbol.last().isLetter()

    fun format(minor: Long): String = synchronized(formatter) {
        formatter.minimumFractionDigits = if (exact) cents else if (minor % 100 == 0L) 0 else 2
        formatter.maximumFractionDigits = 2
        val text = formatter.format(BigDecimal.valueOf(minor, 2))
        if (wordSymbol) text.replace(Regex("^(-?)" + Regex.escape(symbol) + "(?=\\d)"), "$1$symbol ") else text
    }

    /** Rounded to whole units, for headline numbers like a daily allowance. Halves round away from zero, so -12.50 and 12.50 both show 13. */
    fun formatWhole(minor: Long): String = if (exact) format(minor) else
        format(BigDecimal.valueOf(minor, 2).setScale(0, java.math.RoundingMode.HALF_UP).movePointRight(2).toLong())

    /** Short, for the labels along a chart's side: $480, $1.2k, $15k, $2.4M. */
    fun compact(minor: Long): String {
        val units = abs(minor) / 100.0
        val sign = if (minor < 0) "-" else ""
        val gap = if (wordSymbol) " " else ""
        fun short(v: Double, suffix: String) = (if (v < 10) String.format(locale, "%.1f", v).removeSuffix(".0").removeSuffix(",0") else Math.round(v).toString()) + suffix
        return when {
            units < 1000 -> sign + format(Math.round(units) * 100).removePrefix("-")
            units < 1_000_000 -> "$sign$symbol$gap" + short(units / 1000, "k")
            else -> "$sign$symbol$gap" + short(units / 1_000_000, "M")
        }
    }

    fun signed(minor: Long, type: TxType): String =
        (if (type == TxType.INCOME) "+" else "−") + format(abs(minor))

    private val grouping = NumberFormat.getIntegerInstance(locale)

    /** Adds digit grouping to raw keypad input ("12500.5" → "12,500.5") without touching the decimals. */
    fun groupInput(text: String): String {
        if (text.isEmpty()) return "0"
        val dot = text.indexOf('.')
        val whole = if (dot >= 0) text.substring(0, dot) else text
        val grouped = synchronized(grouping) { grouping.format(whole.toLongOrNull() ?: 0L) }
        return if (dot >= 0) grouped + text.substring(dot) else grouped
    }
}

val LocalMoney = staticCompositionLocalOf { Money("USD") }

/** True when times show as 24-hour ("18:30"), false for 12-hour ("6:30 PM"); set from Settings or the phone. */
val LocalUse24Hour = staticCompositionLocalOf { true }

private val time24 = DateTimeFormatter.ofPattern("HH:mm")
private val time12 = DateTimeFormatter.ofPattern("h:mm a")

fun timeFormatter(use24Hour: Boolean, locale: Locale = Locale.getDefault()): DateTimeFormatter =
    (if (use24Hour) time24 else time12).withLocale(locale)

object AmountInput {
    private val pattern = Regex("""\d{0,9}(\.\d{0,2})?""")

    /** Returns the cleaned text, or null if the edit should be rejected. */
    fun sanitize(raw: String): String? {
        val text = raw.replace(',', '.')
        return if (pattern.matches(text)) text else null
    }

    fun toMinor(text: String): Long? =
        text.toBigDecimalOrNull()?.movePointRight(2)?.setScale(0, RoundingMode.HALF_UP)?.toLong()

    fun fromMinor(minor: Long): String =
        BigDecimal.valueOf(minor, 2).stripTrailingZeros().toPlainString()
}

private val dayThisYear = DateTimeFormatter.ofPattern("EEE, d MMM")
private val dayOtherYear = DateTimeFormatter.ofPattern("d MMM yyyy")
// The month on its own (LLLL), not as in a date (MMMM): "Ноябрь 2026" in Russian, not "ноября 2026" (#44).
private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy")
private val shortDate = DateTimeFormatter.ofPattern("d MMM")

fun LocalDate.friendlyLabel(today: LocalDate = LocalDate.now(), locale: Locale = Locale.getDefault()): String {
    val isEs = locale.language.equals("es", ignoreCase = true)
    return when (this) {
        today -> if (isEs) "Hoy" else "Today"
        today.minusDays(1) -> if (isEs) "Ayer" else "Yesterday"
        else -> format((if (year == today.year) dayThisYear else dayOtherYear).withLocale(locale))
    }
}

fun LocalDate.shortLabel(locale: Locale = Locale.getDefault()): String = format(shortDate.withLocale(locale))

fun YearMonth.label(locale: java.util.Locale = java.util.Locale.getDefault()): String =
    format(monthFormat.withLocale(locale)).replaceFirstChar { it.titlecase(locale) }

data class CurrencyOption(val code: String, val name: String, val symbol: String)

private val popularCurrencyCodes = listOf(
    "INR", "USD", "EUR", "GBP", "AED", "SAR", "SGD", "AUD", "CAD", "JPY", "CNY", "CHF",
    "NZD", "HKD", "MYR", "THB", "IDR", "PHP", "VND", "KRW", "PKR", "BDT", "LKR", "NPR",
    "ZAR", "NGN", "KES", "EGP", "BRL", "MXN", "TRY", "RUB", "SEK", "NOK", "DKK", "PLN",
    "QAR", "KWD", "OMR", "BHD",
)

@Volatile
private var cachedCurrencies: Pair<Locale, List<CurrencyOption>>? = null

/** The popular currencies first, then every other one the phone knows (Ghana cedi, Kenyan shilling...), by name. */
val currencyOptions: List<CurrencyOption>
    get() {
        val locale = Locale.getDefault()
        cachedCurrencies?.takeIf { it.first == locale }?.let { return it.second }
        fun option(code: String) = runCatching {
            val c = Currency.getInstance(code)
            CurrencyOption(code, c.getDisplayName(locale), Money(code).symbol)
        }.getOrNull()
        // Old and fund codes (like XAU, gold) aren't money anyone spends; real currencies have a name that isn't the code.
        val rest = Currency.getAvailableCurrencies()
            .map { it.currencyCode }
            .filter { it !in popularCurrencyCodes && !it.startsWith("X") }
            .mapNotNull(::option)
            // Retired currencies are named with their years, like "Ghanaian Cedi (1979–2007)".
            .filter { it.name != it.code && !Regex("""\(\d{4}""").containsMatchIn(it.name) }
            .sortedBy { it.name }
        val built = popularCurrencyCodes.mapNotNull(::option) + rest
        cachedCurrencies = locale to built
        return built
    }
