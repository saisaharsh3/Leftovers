package com.leftovers.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class TxType { EXPENSE, INCOME }

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    /** ARGB colour, e.g. 0xFFFF7043. */
    val color: Long,
    val type: TxType,
    /** Monthly budget in minor units (cents/paise); null when no budget is set. */
    val budgetMinor: Long? = null,
    /** Income only: money logged here is added on top of that month's budget (gifts, bonuses). */
    @ColumnInfo(defaultValue = "0") val addsToBudget: Boolean = false,
    /** Spending only: [Bucket] name for 50/30/20 (#39); null uses the usual one for its name. */
    val bucket: String? = null,
    /** Kept with its entries but left out when adding new ones, such as an old job's salary (#56). */
    @ColumnInfo(defaultValue = "0") val hidden: Boolean = false,
    /** Where it sits in the user's own order (#93); lower first. */
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    /** Offered first when adding, before the most used (#93). */
    @ColumnInfo(defaultValue = "0") val favourite: Boolean = false,
)

/** Amounts are stored in minor units (amount × 100) so money math never uses floating point. */
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("categoryId"), Index("epochDay"), Index("accountId")],
)
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMinor: Long,
    val type: TxType,
    val categoryId: Long,
    val epochDay: Long,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** Account the money came from or went to; null only for very old data. */
    val accountId: Long? = null,
    /** Photo of the receipt, stored in the app's private files. */
    val receiptPath: String? = null,
    /** Spent in another currency (travel): what was paid there, e.g. 4500 with [foreignCurrency] "AED". */
    val foreignMinor: Long? = null,
    val foreignCurrency: String? = null,
    /** A part of a split bill: the entry it was split from, which it's shown under (#36). */
    val splitOf: Long? = null,
    /**
     * More about it, kept out of lists (#62): the note is its name ("CPH Coffee Lab"), this is the rest ("dinner
     * for four", or an import's purpose line). Shown when the entry is opened, and found by search.
     */
    @androidx.room.ColumnInfo(defaultValue = "") val details: String = "",
    /** The bag it's in (#102), by name: entries that belong together, like a trip or a party, kept as one. */
    val bag: String? = null,
    /**
     * How many days it's bought to last (#106), like a week of groceries: Safe to spend takes an even share of it on
     * each of those days instead of all of it on the day. 1 for everything else. Totals still count it on its day.
     */
    @ColumnInfo(defaultValue = "1") val lastsDays: Int = 1,
)

/** A transaction joined with its category, ready to display. */
data class TransactionItem(
    val id: Long,
    val amountMinor: Long,
    val type: TxType,
    val categoryId: Long,
    val epochDay: Long,
    val note: String,
    val createdAt: Long,
    val categoryName: String,
    val categoryEmoji: String,
    val categoryColor: Long,
    val accountId: Long?,
    val receiptPath: String?,
    val addsToBudget: Boolean = false,
    val foreignMinor: Long? = null,
    val foreignCurrency: String? = null,
    /** Its account is left out of the budget (#33): it doesn't use up Safe to spend or the month's budget. */
    val outOfBudget: Boolean = false,
    val splitOf: Long? = null,
    val details: String = "",
    val bag: String? = null,
    val lastsDays: Int = 1,
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)

    fun toTransaction() = Transaction(id, amountMinor, type, categoryId, epochDay, note, createdAt, accountId, receiptPath, foreignMinor, foreignCurrency, splitOf, details, bag, lastsDays)
}

data class CategoryTotal(
    val categoryId: Long,
    val name: String,
    val emoji: String,
    val color: Long,
    val totalMinor: Long,
)

fun List<TransactionItem>.totalOf(type: TxType): Long =
    filter { it.type == type }.sumOf { it.amountMinor }

/** What's in a bag (#102): how many entries, what went out of it and what came in. */
data class BagTotals(val count: Int, val spent: Long, val received: Long)

fun List<TransactionItem>.bagTotals(bag: String): BagTotals =
    filter { it.bag == bag }.let { BagTotals(it.size, it.totalOf(TxType.EXPENSE), it.totalOf(TxType.INCOME)) }

/** The bags in use, the fullest first. */
fun List<TransactionItem>.allBags(): List<String> =
    mapNotNull { it.bag }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

/** A bag's name as typed: one already there by another spelling ("goa trip" for "Goa trip") is that bag; blank is none. */
fun bagName(typed: String, existing: List<String>): String? =
    typed.trim().replace(Regex("\\s+"), " ").takeIf { it.isNotEmpty() }
        ?.let { name -> existing.firstOrNull { it.equals(name, ignoreCase = true) } ?: name }

fun List<TransactionItem>.categoryTotals(type: TxType): List<CategoryTotal> =
    filter { it.type == type }
        .groupBy { it.categoryId }
        .map { (id, items) ->
            val first = items.first()
            CategoryTotal(id, first.categoryName, first.categoryEmoji, first.categoryColor, items.sumOf { it.amountMinor })
        }
        .sortedByDescending { it.totalMinor }
