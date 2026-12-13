package com.leftovers.app.data

import java.time.LocalDate

/** The order categories are offered in when adding (#93). */
object CategoryOrder {
    /**
     * Categories of [type], hidden ones left out unless [current] is one: favourites first, in the user's own order,
     * then the rest, the most used in the last 120 days first and, among equals, in the user's order. [first], a
     * category the app chose for this entry, comes before all of them, so it's in view.
     */
    fun forAdding(all: List<Category>, items: List<TransactionItem>, type: TxType, current: Long?, today: LocalDate, first: Long? = null): List<Category> {
        val since = today.minusDays(120).toEpochDay()
        val usage = items.filter { it.epochDay >= since }.groupingBy { it.categoryId }.eachCount()
        val offered = all.filter { it.type == type && (!it.hidden || it.id == current) }
        val byOrder = compareBy<Category>({ it.position }, { it.id })
        val (favourites, rest) = offered.partition { it.favourite }
        val ordered = favourites.sortedWith(byOrder) + rest.sortedWith(compareByDescending<Category> { usage[it.id] ?: 0 }.then(byOrder))
        val pinned = ordered.firstOrNull { it.id == first } ?: return ordered
        return listOf(pinned) + (ordered - pinned)
    }
}
