package com.leftovers.app.data

import java.time.LocalDate

/** The order categories are offered in when adding (#93). */
object CategoryOrder {
    /**
     * Categories of [type], hidden ones left out unless [current] is one: favourites first, in the user's own order,
     * then the rest, the most used in the last 120 days first and, among equals, in the user's order.
     */
    fun forAdding(all: List<Category>, items: List<TransactionItem>, type: TxType, current: Long?, today: LocalDate): List<Category> {
        val since = today.minusDays(120).toEpochDay()
        val usage = items.filter { it.epochDay >= since }.groupingBy { it.categoryId }.eachCount()
        val offered = all.filter { it.type == type && (!it.hidden || it.id == current) }
        val byOrder = compareBy<Category>({ it.position }, { it.id })
        val (favourites, rest) = offered.partition { it.favourite }
        return favourites.sortedWith(byOrder) + rest.sortedWith(compareByDescending<Category> { usage[it.id] ?: 0 }.then(byOrder))
    }
}
