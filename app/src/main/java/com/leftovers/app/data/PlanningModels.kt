package com.leftovers.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.YearMonth

/**
 * A subscription, bill or recurring income that is logged automatically on [dayOfMonth] (clamped to
 * the month's length, so 31 means "last day") every [everyMonths] months: 1 = monthly, 12 = yearly,
 * counted from [startMonth]. Or, with [everyDays] set (#89, #91), every so many days from its first charge, that
 * day of that month: 28 for a 28-day plan, 7 weekly, 14 fortnightly, whatever month they fall in.
 */
@Entity(
    tableName = "recurring",
    foreignKeys = [
        ForeignKey(entity = Category::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("categoryId")],
)
data class Recurring(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val type: TxType,
    val categoryId: Long,
    val dayOfMonth: Int,
    /** First month to charge, as "yyyy-MM". */
    val startMonth: String,
    /** Last month a transaction was created for, as "yyyy-MM"; null if never. */
    val lastPostedMonth: String? = null,
    val active: Boolean = true,
    @ColumnInfo(defaultValue = "1") val everyMonths: Int = 1,
    /** The account it's paid from or into; null uses the default account. */
    val accountId: Long? = null,
    /**
     * Interest (#32): the yearly rate in percent ("3.5"). Each time it's logged, the amount is that rate on the
     * account's balance for the months it covers; [amountMinor] then holds an estimate at the latest balance.
     */
    val ratePercent: String? = null,
    /**
     * Marked paid by the user (#64) instead of logged by itself on its day: until then it waits on Home as due, and
     * the amount and date can be what was really paid.
     */
    @ColumnInfo(defaultValue = "0") val manual: Boolean = false,
    /**
     * Charged every so many days rather than by the month (#89, #91); 0 when by the month. Then [lastPostedMonth]
     * holds the last charge's date ("yyyy-MM-dd") instead of its month.
     */
    @ColumnInfo(defaultValue = "0") val everyDays: Int = 0,
    /**
     * The last day it can be charged, as "yyyy-MM-dd" (#97: a recurring deposit, its interest, a loan's EMIs); null
     * when it goes on until stopped. Past it, it's switched off, its entries kept.
     */
    val endsOn: String? = null,
) {
    /** The last day it can be charged; null when it doesn't end. */
    val endDate: LocalDate? get() = endsOn?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    val yearly: Boolean get() = everyMonths == 12 && !byDays

    /** Every so many days, not by the month. */
    val byDays: Boolean get() = everyDays > 0 && !once

    /** The first charge: [dayOfMonth] of [startMonth]. */
    val firstCharge: LocalDate get() = chargeDate(YearMonth.parse(startMonth))

    /** What marks the charge on [date] as logged in [lastPostedMonth]: its month, or for [byDays] its date. */
    fun marker(date: LocalDate): String = if (byDays) date.toString() else YearMonth.from(date).toString()

    /** Whether the charge on [date] has been logged, paid or skipped. */
    fun settled(date: LocalDate): Boolean = lastPostedMonth != null && lastPostedMonth >= marker(date)

    /** Every charge on the schedule from [from] to [to], both included, logged or not. */
    fun chargesBetween(from: LocalDate, until: LocalDate): List<LocalDate> {
        // Nothing after its last day.
        val to = endDate?.let { minOf(it, until) } ?: until
        if (to < from) return emptyList()
        if (byDays) {
            val first = firstCharge
            val n = everyDays.toLong()
            val gap = from.toEpochDay() - first.toEpochDay()
            var k = if (gap <= 0) 0L else (gap + n - 1) / n
            val out = mutableListOf<LocalDate>()
            while (true) {
                val date = first.plusDays(k * n)
                if (date > to) break
                out += date
                k++
            }
            return out
        }
        return generateSequence(YearMonth.from(from)) { it.plusMonths(1) }.takeWhile { it <= YearMonth.from(to) }
            .filter { isDueIn(it) }.map { chargeDate(it) }.filter { it in from..to }.toList()
    }

    /** The charges from [from] to [to] still to be logged, while it's on. */
    fun pendingBetween(from: LocalDate, to: LocalDate): List<LocalDate> =
        if (!active) emptyList() else chargesBetween(from, to).filterNot(::settled)

    /** How many charges fall in [month], logged or not. */
    fun chargesIn(month: YearMonth): List<LocalDate> = chargesBetween(month.atDay(1), month.atEndOfMonth())

    /** How many of [month]'s charges are still to be logged. */
    fun pendingIn(month: YearMonth): Int = pendingBetween(month.atDay(1), month.atEndOfMonth()).size

    /** Where the charges not logged yet begin: after the last one logged, or at the start. */
    private val unloggedFrom: LocalDate
        get() = lastPostedMonth?.let { last ->
            runCatching { if (byDays) LocalDate.parse(last).plusDays(1) else YearMonth.parse(last).plusMonths(1).atDay(1) }.getOrNull()
        }?.let { maxOf(it, YearMonth.parse(startMonth).atDay(1)) } ?: YearMonth.parse(startMonth).atDay(1)

    /** The charges due by [today] and not logged yet, earliest first. */
    fun unloggedUntil(today: LocalDate): List<LocalDate> = pendingBetween(unloggedFrom, today)

    /** The earliest charge due by [today] and not paid yet; null when nothing is due. */
    fun dueDate(today: LocalDate = LocalDate.now()): LocalDate? = unloggedUntil(today).firstOrNull()

    /** The month of [dueDate]. */
    fun dueMonth(today: LocalDate = LocalDate.now()): YearMonth? = dueDate(today)?.let(YearMonth::from)

    /**
     * A one-off entry scheduled for a later day (#68), not a subscription: [everyMonths] 0, charged once on
     * [dayOfMonth] of [startMonth]. It's added on its day, set aside from the budget until then, and then it's gone.
     */
    val once: Boolean get() = everyMonths == 0

    /** What [balanceMinor] earns for one payment at [ratePercent], or null when this isn't interest. */
    fun interestOn(balanceMinor: Long): Long? {
        val rate = ratePercent?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return null
        if (balanceMinor <= 0) return 0
        // For the months a payment covers, or for so many days, that share of a year.
        val (part, whole) = if (byDays) everyDays.toLong() to 36_500L else everyMonths.toLong() to 1_200L
        return java.math.BigDecimal.valueOf(balanceMinor).multiply(rate).multiply(java.math.BigDecimal.valueOf(part))
            .divide(java.math.BigDecimal.valueOf(whole), 0, java.math.RoundingMode.HALF_UP).toLong()
    }

    fun chargeDate(month: YearMonth): LocalDate = month.atDay(dayOfMonth.coerceAtMost(month.lengthOfMonth()))

    /** True when [month] has a charge: on or after the start, on the right cycle (for [byDays], one falls in it). */
    fun isDueIn(month: YearMonth): Boolean {
        if (byDays) return chargesIn(month).isNotEmpty()
        val start = YearMonth.parse(startMonth)
        if (month < start) return false
        if (once) return month == start
        endDate?.let { if (chargeDate(month) > it) return false }
        val months = (month.year - start.year) * 12 + (month.monthValue - start.monthValue)
        return months % everyMonths.coerceAtLeast(1) == 0
    }

    /** It has an end, and every charge up to it is logged, paid or skipped: nothing more will come. */
    val isOver: Boolean get() = endDate?.let { end -> chargesBetween(unloggedFrom, end).none { !settled(it) } } ?: false

    /** True when [month] has a charge that hasn't been logged yet. */
    fun isPendingIn(month: YearMonth): Boolean =
        if (byDays) pendingIn(month) > 0
        else active && isDueIn(month) && (lastPostedMonth == null || lastPostedMonth < month.toString())

    /**
     * The next date this will be charged, from [today] on: by the month, this month's charge if it's still to be logged
     * (even if its day has passed), or the next; every so many days, likewise the one in the last cycle if it's still
     * to be logged, or the next.
     */
    fun nextChargeDate(today: LocalDate = LocalDate.now()): LocalDate {
        if (byDays) {
            val from = maxOf(unloggedFrom, today.minusDays(everyDays - 1L), firstCharge)
            val ahead = chargesBetween(from, from.plusDays(everyDays * 2L))
            return ahead.firstOrNull { !settled(it) } ?: ahead.firstOrNull() ?: from
        }
        // From the month after the last one logged: one paid early, maybe several times over (#85), is done.
        val afterLogged = lastPostedMonth?.let { runCatching { YearMonth.parse(it).plusMonths(1) }.getOrNull() }
        var month = listOfNotNull(YearMonth.from(today), YearMonth.parse(startMonth), afterLogged).max()
        // At most one cycle ahead (12 months for yearly) plus the current month.
        repeat(everyMonths.coerceAtLeast(1) + 1) {
            if (isPendingIn(month)) return chargeDate(month)
            month = month.plusMonths(1)
        }
        return chargeDate(month)
    }

    /**
     * What this costs per month on average: a yearly bill spread over 12 months, or every so many days over the
     * average month of 365.2425 / 12 days (₹299 every 28 days is about ₹325 a month).
     */
    val monthlyShareMinor: Long get() = if (byDays) {
        java.math.BigDecimal.valueOf(amountMinor).multiply(java.math.BigDecimal.valueOf(146_097))
            .divide(java.math.BigDecimal.valueOf(4_800L * everyDays), 0, java.math.RoundingMode.HALF_UP).toLong()
    } else amountMinor / everyMonths.coerceAtLeast(1)
}

data class RecurringItem(
    val id: Long,
    val name: String,
    val amountMinor: Long,
    val type: TxType,
    val categoryId: Long,
    val dayOfMonth: Int,
    val startMonth: String,
    val lastPostedMonth: String?,
    val active: Boolean,
    val everyMonths: Int,
    val accountId: Long?,
    val categoryName: String,
    val categoryEmoji: String,
    val categoryColor: Long,
    val ratePercent: String? = null,
    val manual: Boolean = false,
    val everyDays: Int = 0,
    val endsOn: String? = null,
) {
    fun toRecurring() = Recurring(id, name, amountMinor, type, categoryId, dayOfMonth, startMonth, lastPostedMonth, active, everyMonths, accountId, ratePercent, manual, everyDays, endsOn)

    /** Scheduled once for a later day (#68), not a subscription. */
    val once: Boolean get() = everyMonths == 0

    /**
     * True when an entry looks like one this subscription logged: same type and category, and the same name.
     * An entry with no note counts as named after its category (that's how a nameless repeat is saved).
     */
    fun logged(type: TxType, categoryId: Long, note: String, categoryName: String): Boolean =
        this.type == type && this.categoryId == categoryId && name.equals(note.trim().ifBlank { categoryName }, ignoreCase = true)
}

@Entity(tableName = "goals")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val color: Long,
    val targetMinor: Long,
    /** Month by which the goal should be reached, as "yyyy-MM". */
    val targetMonth: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** A shop's page for what's being saved for, and the price last found there and when. */
    val link: String? = null,
    val linkPriceMinor: Long? = null,
    val linkCheckedAt: Long? = null,
    /** More shops selling the same thing (Flipkart as well as Amazon), as [ShopLink.encode]d JSON. */
    val moreLinks: String? = null,
    /**
     * The currency the target and the shops' prices are in, when it isn't the app's (#101): a laptop priced in
     * dollars stays in dollars. What's saved is in the app's currency, and is held up against the target at the rate.
     */
    val currency: String? = null,
)

/** One shop's page for a goal, and the price last found there and when. */
data class ShopLink(val url: String, val priceMinor: Long? = null, val checkedAt: Long? = null) {
    val shop: String get() = runCatching { java.net.URI(url).host.orEmpty().removePrefix("www.").removePrefix("m.") }.getOrDefault("").ifBlank { "Product page" }

    companion object {
        fun encode(links: List<ShopLink>): String? = links.takeIf { it.isNotEmpty() }?.let { list ->
            org.json.JSONArray(list.map { org.json.JSONObject().put("url", it.url).put("price", it.priceMinor ?: org.json.JSONObject.NULL).put("at", it.checkedAt ?: org.json.JSONObject.NULL) }).toString()
        }

        fun decode(json: String?): List<ShopLink> = runCatching {
            val a = org.json.JSONArray(json ?: return emptyList())
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                ShopLink(o.getString("url"), if (o.isNull("price")) null else o.getLong("price"), if (o.isNull("at")) null else o.getLong("at"))
            }
        }.getOrDefault(emptyList())
    }
}

/** Money put into (positive) or taken out of (negative) a goal. */
@Entity(
    tableName = "goal_deposits",
    foreignKeys = [
        ForeignKey(entity = Goal::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("goalId")],
)
data class GoalDeposit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val amountMinor: Long,
    val epochDay: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

data class GoalWithSaved(
    val id: Long,
    val name: String,
    val emoji: String,
    val color: Long,
    val targetMinor: Long,
    val targetMonth: String,
    val createdAt: Long,
    val savedMinor: Long,
    val link: String? = null,
    val linkPriceMinor: Long? = null,
    val linkCheckedAt: Long? = null,
    val moreLinks: String? = null,
    val currency: String? = null,
    /** With [currency]: one unit of it in the app's currency ("83.2"), from the rates kept in settings; not stored with the goal. */
    val rate: String? = null,
) {
    fun toGoal() = Goal(id, name, emoji, color, targetMinor, targetMonth, createdAt, link, linkPriceMinor, linkCheckedAt, moreLinks, currency)

    /** No rate for the goal's currency yet, so the target is counted as it is until one's set. */
    val needsRate: Boolean get() = currency != null && homeTargetMinor == null

    /** The target in the app's currency, which is what's saved: at [rate] for a goal in another currency; null without one. */
    val homeTargetMinor: Long? get() = if (currency == null) targetMinor else toAppCurrency(targetMinor, rate).takeIf { it > 0 }

    /** What the savings maths uses: the target in the app's currency (as it is, until there's a rate). */
    private val goalMinor: Long get() = homeTargetMinor ?: targetMinor

    /** Every shop's page for this goal: the first link, then the others. */
    val links: List<ShopLink> get() = listOfNotNull(link?.let { ShopLink(it, linkPriceMinor, linkCheckedAt) }) + ShopLink.decode(moreLinks)

    val remainingMinor: Long get() = (goalMinor - savedMinor).coerceAtLeast(0)
    val fraction: Float get() = if (goalMinor > 0) (savedMinor.toFloat() / goalMinor).coerceIn(0f, 1f) else 0f
    val reached: Boolean get() = savedMinor >= goalMinor

    /** Months left including the current one (at least 1). */
    fun monthsLeft(today: LocalDate = LocalDate.now()): Int {
        val now = YearMonth.from(today)
        val target = YearMonth.parse(targetMonth)
        return (now.until(target, java.time.temporal.ChronoUnit.MONTHS).toInt() + 1).coerceAtLeast(1)
    }

    /** How much to put aside each month from now on to hit the target in time. */
    fun monthlyNeeded(today: LocalDate = LocalDate.now()): Long = ceilDiv(remainingMinor, monthsLeft(today).toLong())

    /** What should have been saved by now if saving evenly from creation to the target month. */
    fun expectedByNow(today: LocalDate = LocalDate.now()): Long {
        val start = YearMonth.from(java.time.Instant.ofEpochMilli(createdAt).atZone(java.time.ZoneId.systemDefault()))
        val target = YearMonth.parse(targetMonth)
        val total = (start.until(target, java.time.temporal.ChronoUnit.MONTHS) + 1).coerceAtLeast(1)
        val elapsed = (start.until(YearMonth.from(today), java.time.temporal.ChronoUnit.MONTHS) + 1).coerceIn(0, total)
        return goalMinor * elapsed / total
    }
}

fun ceilDiv(a: Long, b: Long): Long = if (b <= 0) a else (a + b - 1) / b
