package com.leftovers.app.data

import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A financial health score out of 100 (#73), from five things the app can see, each with a plain reason. A part
 * without enough to go on (no income yet, under three months of it) is left out, and the others count for more.
 */
object FinancialHealth {
    /**
     * One measure: its [weight] in the score, how well it's doing from 0 to 1 ([score], null when it can't tell), and
     * why; a [short] name for small spaces and the one thing that would lift it ([tip]).
     */
    data class Part(val name: String, val weight: Int, val score: Float?, val detail: String, val short: String = name, val tip: String = "")

    data class Health(val score: Int, val parts: List<Part>) {
        val label: String get() = when {
            score >= 80 -> "Great"
            score >= 60 -> "Good"
            score >= 40 -> "Fair"
            else -> "Needs attention"
        }

        /** The part pulling the score down the most, to say what to look at. */
        val weakest: Part? get() = parts.filter { it.score != null }.minByOrNull { (it.score ?: 1f) * it.weight }?.takeIf { (it.score ?: 1f) < 0.7f }

        /** What to do next: the weakest part's tip, or a word that all's well. */
        val summary: String get() = weakest?.tip?.takeIf { it.isNotEmpty() } ?: when {
            score >= 80 -> "You're in good shape. Keep it up."
            else -> "Steady. A little more saved each month would lift it."
        }
    }

    /**
     * The score for a period: what came in ([income]) and went out ([spent]) over [months] months, the budget for it
     * if there is one, what's owed to others now, the balance across the accounts, and each recent month's income.
     *
     * [projected]: for a month still going, what it's on course to spend by its end. Saving, spending and the cushion
     * are judged by that, not by what's gone so far: half the budget gone in the first days isn't "within budget".
     *
     * [putBy]: what was moved into investment accounts in the period ([putBy] of the transfers), said with Saving so
     * it's clear it counts as kept. It isn't added on: a transfer was never spending, so it's kept already.
     */
    fun of(
        income: Long,
        spent: Long,
        months: Double,
        budget: Long?,
        owe: Long,
        balance: Long,
        monthlyIncomes: List<Long>,
        format: (Long) -> String,
        projected: Long? = null,
        putBy: Long = 0,
    ): Health? {
        if (income <= 0 && spent <= 0) return null
        val m = months.coerceAtLeast(1.0)
        val ahead = projected != null && projected > spent
        // What the month comes to: by its end, if it's still going.
        val out = if (ahead) projected!! else spent
        val perMonthIncome = income / m
        val perMonthSpend = out / m
        val parts = ArrayList<Part>()

        // Saving: 20% kept or more is full marks.
        val moved = if (putBy > 0) ", and moved ${format(putBy)} to investments" else ""
        parts += if (income > 0) {
            val rate = (income - out).toDouble() / income
            Part("Saving", 25, scale(rate, 0.0, 0.2),
                when {
                    ahead && rate >= 0 -> "On course to keep ${pct(rate)} of what came in"
                    ahead -> "On course to spend ${pct(-rate)} more than came in"
                    rate >= 0 -> "You kept ${pct(rate)} of what came in"
                    else -> "You spent ${pct(-rate)} more than came in"
                } + moved,
                tip = "Try to keep a fifth of what comes in.")
        } else Part("Saving", 25, null, "No income in this period yet")

        // Spending: within the budget is full marks, 30% over is none. Without a budget, against income: 80% or less.
        parts += when {
            budget != null && budget > 0 -> {
                val used = out.toDouble() / budget
                Part("Spending", 25, 1f - scale(used, 1.0, 1.3),
                    if (ahead) "${pct(spent.toDouble() / budget)} of your budget gone so far, on course for ${pct(used)} by the end of the month" else "You spent ${pct(used)} of your budget",
                    tip = if (ahead) "Slowing down for the rest of the month lifts this most." else "Bringing spending back within budget lifts this most.")
            }
            income > 0 -> {
                val used = out.toDouble() / income
                Part("Spending", 25, 1f - scale(used, 0.8, 1.1),
                    if (ahead) "On course to spend ${pct(used)} of what came in" else "You spent ${pct(used)} of what came in",
                    tip = "Spending under 80% of what comes in lifts this most.")
            }
            else -> Part("Spending", 25, null, "Set a budget or log income to see this")
        }

        // Money you owe: none is full marks, a month's income or more is none.
        parts += when {
            owe <= 0 -> Part("Money you owe", 20, 1f, "You don't owe anyone", "Owing")
            perMonthIncome > 0 -> {
                val share = owe / perMonthIncome
                Part("Money you owe", 20, 1f - scale(share, 0.0, 1.0), "You owe ${format(owe)}, ${pct(share)} of a month's income", "Owing", "Paying back the ${format(owe)} you owe lifts this most.")
            }
            else -> Part("Money you owe", 20, 0.5f, "You owe ${format(owe)}", "Owing", "Paying back the ${format(owe)} you owe lifts this most.")
        }

        // Cushion: six months of spending in the accounts is full marks.
        parts += if (perMonthSpend > 0) {
            val cover = balance / perMonthSpend
            Part("Cushion", 20, scale(cover, 0.0, 6.0), if (cover <= 0) "Nothing put by for a rainy day yet" else "Your balance would cover ${months(cover)} of spending",
                tip = if (cover <= 0) "Start a cushion: six months of spending put by is the aim." else "Your cushion covers ${months(cover)}. Six months is the aim.")
        } else Part("Cushion", 20, null, "No spending to measure against yet")

        // Steady income: how much it moves month to month, over the months that had any.
        val earning = monthlyIncomes.filter { it > 0 }
        parts += if (earning.size >= 3) {
            val mean = earning.average()
            val sd = sqrt(earning.sumOf { (it - mean) * (it - mean) } / earning.size)
            val cv = sd / mean
            Part("Steady income", 10, 1f - scale(cv, 0.1, 0.6),
                if (cv <= 0.15) "Your income is steady month to month" else "Your income changes by about ${pct(cv)} month to month",
                "Income", "Your income moves a lot. A bigger cushion helps in lean months.")
        } else Part("Steady income", 10, null, "Needs three months with income", "Income")

        val counted = parts.filter { it.score != null }
        if (counted.isEmpty()) return null
        val total = counted.sumOf { it.weight }
        val score = (counted.sumOf { (it.score!! * it.weight).toDouble() } / total * 100).roundToInt().coerceIn(0, 100)
        return Health(score, parts)
    }

    /**
     * The balance the cushion is judged by: the accounts in Home's total, and investment accounts even when they're
     * left out of it (#112). Money moved to savings is still put by, so a transfer there mustn't lower the score.
     */
    fun cushion(accounts: List<AccountWithBalance>): Long =
        accounts.filter { !it.outOfTotal || it.kind == AccountKind.INVEST }.sumOf { it.balanceMinor }

    /**
     * What [transfers] moved into investment accounts from the others, less what came back out of them: money put
     * by. Transfers between two investment accounts don't count. Nothing when more came out than went in.
     */
    fun putBy(transfers: List<Transfer>, accounts: List<AccountWithBalance>): Long {
        val invest = accounts.filter { it.kind == AccountKind.INVEST }.map { it.id }.toSet()
        val net = transfers.sumOf { t ->
            val into = t.toAccountId in invest
            val outOf = t.fromAccountId in invest
            when {
                into && !outOf -> t.amountMinor
                outOf && !into -> -t.amountMinor
                else -> 0L
            }
        }
        return net.coerceAtLeast(0)
    }

    /** How far [v] is from [low] (0) to [high] (1). */
    private fun scale(v: Double, low: Double, high: Double): Float = ((v - low) / (high - low)).coerceIn(0.0, 1.0).toFloat()

    private fun pct(v: Double) = "${(v * 100).roundToInt()}%"

    private fun months(v: Double) = when {
        v >= 12 -> "over a year"
        v >= 1.95 -> "${v.roundToInt()} months"
        v >= 0.95 -> "a month"
        else -> "${(v * 4.3).roundToInt().coerceAtLeast(1)} weeks"
    }
}
