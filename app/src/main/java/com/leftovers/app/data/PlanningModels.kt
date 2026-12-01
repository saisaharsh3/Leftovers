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
 * counted from [startMonth].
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
) {
    val yearly: Boolean get() = everyMonths == 12

    /**
     * A one-off entry scheduled for a later day (#68), not a subscription: [everyMonths] 0, charged once on
     * [dayOfMonth] of [startMonth]. It's added on its day, set aside from the budget until then, and then it's gone.
     */
    val once: Boolean get() = everyMonths == 0

    /** The earliest month whose charge is due by [today] and not paid yet; null when nothing is due. */
    fun dueMonth(today: LocalDate = LocalDate.now()): YearMonth? {
        var month = lastPostedMonth?.let { YearMonth.parse(it).plusMonths(1) } ?: YearMonth.parse(startMonth)
        while (month <= YearMonth.from(today)) {
            if (isPendingIn(month) && chargeDate(month) <= today) return month
            month = month.plusMonths(1)
        }
        return null
    }

    /** What [balanceMinor] earns for one payment at [ratePercent], or null when this isn't interest. */
    fun interestOn(balanceMinor: Long): Long? {
        val rate = ratePercent?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return null
        if (balanceMinor <= 0) return 0
        return java.math.BigDecimal.valueOf(balanceMinor).multiply(rate).multiply(java.math.BigDecimal.valueOf(everyMonths.toLong()))
            .divide(java.math.BigDecimal.valueOf(1200), 0, java.math.RoundingMode.HALF_UP).toLong()
    }

    fun chargeDate(month: YearMonth): LocalDate = month.atDay(dayOfMonth.coerceAtMost(month.lengthOfMonth()))

    /** True when [month] is a billing month: on or after the start, on the right cycle. */
    fun isDueIn(month: YearMonth): Boolean {
        val start = YearMonth.parse(startMonth)
        if (month < start) return false
        if (once) return month == start
        val months = (month.year - start.year) * 12 + (month.monthValue - start.monthValue)
        return months % everyMonths.coerceAtLeast(1) == 0
    }

    /** True when [month] is a billing month whose charge hasn't been logged yet. */
    fun isPendingIn(month: YearMonth): Boolean =
        active && isDueIn(month) && (lastPostedMonth == null || lastPostedMonth < month.toString())

    /** The next date this will be charged, from [today] on. */
    fun nextChargeDate(today: LocalDate = LocalDate.now()): LocalDate {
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

    /** What this costs per month on average (a yearly bill spread over 12 months). */
    val monthlyShareMinor: Long get() = amountMinor / everyMonths.coerceAtLeast(1)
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
) {
    fun toRecurring() = Recurring(id, name, amountMinor, type, categoryId, dayOfMonth, startMonth, lastPostedMonth, active, everyMonths, accountId, ratePercent, manual)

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
) {
    fun toGoal() = Goal(id, name, emoji, color, targetMinor, targetMonth, createdAt, link, linkPriceMinor, linkCheckedAt, moreLinks)

    /** Every shop's page for this goal: the first link, then the others. */
    val links: List<ShopLink> get() = listOfNotNull(link?.let { ShopLink(it, linkPriceMinor, linkCheckedAt) }) + ShopLink.decode(moreLinks)

    val remainingMinor: Long get() = (targetMinor - savedMinor).coerceAtLeast(0)
    val fraction: Float get() = if (targetMinor > 0) (savedMinor.toFloat() / targetMinor).coerceIn(0f, 1f) else 0f
    val reached: Boolean get() = savedMinor >= targetMinor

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
        return targetMinor * elapsed / total
    }
}

fun ceilDiv(a: Long, b: Long): Long = if (b <= 0) a else (a + b - 1) / b
