package com.leftovers.app.data

/** Accounts or categories picked to show; none picked shows them all. */
fun Set<Long>.allows(id: Long?): Boolean = isEmpty() || id in this

/** [id] picked if it wasn't, let go if it was. */
fun Set<Long>.toggled(id: Long): Set<Long> = if (id in this) this - id else this + id

/**
 * A transfer seen from the accounts shown: -1 out of them, 1 into them, 0 when it's between two of them or every
 * account is shown, so it neither adds nor takes away.
 */
fun transferDirection(shown: Set<Long>, from: Long, to: Long): Int {
    if (shown.isEmpty()) return 0
    val out = from in shown
    val into = to in shown
    return when {
        out && !into -> -1
        into && !out -> 1
        else -> 0
    }
}
