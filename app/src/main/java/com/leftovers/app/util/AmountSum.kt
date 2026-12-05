package com.leftovers.app.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Sums typed on the add keypad: "120+45×2" is ₹210, worked out the way a calculator does (× and ÷ before + and −),
 * to the paisa. A sum that ends in an operator ("120+") uses what's there; one that can't be worked out (÷ 0) or
 * comes to less than nothing has no amount.
 */
object AmountSum {
    const val OPERATORS = "+−×÷"

    /** The total of [expression] in minor units, or null when there isn't one. */
    fun evaluate(expression: String): Long? = signed(expression)?.takeIf { it >= 0 }

    /**
     * Like [evaluate], but a sum that comes to less than nothing gives its value below zero (-30_000 for "100−400"),
     * so it can be shown as that rather than as nothing. Still null for ÷ 0, a gap, or past the most an amount can be.
     */
    fun signed(expression: String): Long? = (work(expression) as? Worked.Value)?.minor

    /** Why a sum has no total, to say so: a number not typed yet, ÷ 0, or more than an amount can be. */
    enum class Problem { GAP, DIVIDE_BY_ZERO, TOO_BIG }

    /** What's in the way of [expression]'s total, or null when it has one (or is empty). */
    fun problem(expression: String): Problem? = (work(expression) as? Worked.Stuck)?.problem

    private sealed interface Worked {
        data class Value(val minor: Long) : Worked
        data class Stuck(val problem: Problem) : Worked
    }

    private fun work(expression: String): Worked? {
        val e = expression.trimEnd { it in OPERATORS }
        if (e.isEmpty()) return null
        val numbers = ArrayList<BigDecimal>()
        val ops = ArrayList<Char>()
        val current = StringBuilder()
        for (ch in e) {
            if (ch in OPERATORS) {
                numbers += current.toString().toBigDecimalOrNull() ?: return Worked.Stuck(Problem.GAP)
                ops += ch
                current.clear()
            } else {
                current.append(ch)
            }
        }
        numbers += current.toString().toBigDecimalOrNull() ?: return Worked.Stuck(Problem.GAP)
        // × and ÷ first, then + and − from left to right.
        val terms = arrayListOf(numbers[0])
        val signs = ArrayList<Char>()
        ops.forEachIndexed { i, op ->
            val n = numbers[i + 1]
            when (op) {
                '×' -> terms[terms.lastIndex] = terms.last().multiply(n)
                '÷' -> {
                    if (n.signum() == 0) return Worked.Stuck(Problem.DIVIDE_BY_ZERO)
                    terms[terms.lastIndex] = terms.last().divide(n, 10, RoundingMode.HALF_UP)
                }
                else -> {
                    terms += n
                    signs += op
                }
            }
        }
        var total = terms[0]
        signs.forEachIndexed { i, op -> total = if (op == '+') total.add(terms[i + 1]) else total.subtract(terms[i + 1]) }
        val minor = total.movePointRight(2).setScale(0, RoundingMode.HALF_UP)
        if (minor.abs() > MAX) return Worked.Stuck(Problem.TOO_BIG)
        return Worked.Value(minor.toLong())
    }

    /** "120+45×3" as its numbers and operators: ["120", "+", "45", "×", "3"]. */
    fun tokens(expression: String): List<String> {
        val out = mutableListOf<String>()
        val number = StringBuilder()
        for (ch in expression) {
            if (ch in OPERATORS) {
                if (number.isNotEmpty()) out += number.toString()
                number.clear()
                out += ch.toString()
            } else {
                number.append(ch)
            }
        }
        if (number.isNotEmpty()) out += number.toString()
        return out
    }

    /**
     * A sum split around the number being typed: what's before it (ending in an operator, or empty), the number
     * itself, and what's after it (starting with an operator, or empty).
     */
    data class Parts(val before: String, val current: String, val after: String) {
        val whole: String get() = before + current + after
    }

    /**
     * The same sum with its [index]th number (from 0) as the one being typed, to change a number part way along.
     * The one being typed now can be empty (just after an operator); an index past the end changes nothing.
     */
    fun select(parts: Parts, index: Int): Parts {
        // The sum as alternating numbers and operators, empty numbers kept in their places: a mark stands in for the
        // one being typed, as it may be empty too.
        val whole = parts.before + HERE + parts.after
        val ops = whole.filter { it in OPERATORS }.toList()
        val numbers = whole.split(*OPERATORS.toCharArray()).map { if (it == HERE.toString()) parts.current else it }
        if (index !in numbers.indices || numbers.count { HERE in it } > 0) return parts
        val before = StringBuilder()
        val after = StringBuilder()
        for (i in 0 until index) before.append(numbers[i]).append(ops[i])
        for (i in index + 1 until numbers.size) after.append(ops[i - 1]).append(numbers[i])
        return Parts(before.toString(), numbers[index], after.toString())
    }

    /** The sum's numbers in order, empty ones kept, the operators between them, and which number is being typed. */
    data class Layout(val numbers: List<String>, val ops: List<Char>, val active: Int)

    fun layout(parts: Parts): Layout {
        val whole = parts.before + HERE + parts.after
        val raw = whole.split(*OPERATORS.toCharArray())
        return Layout(
            raw.map { if (it == HERE.toString()) parts.current else it },
            whole.filter { it in OPERATORS }.toList(),
            raw.indexOf(HERE.toString()),
        )
    }

    /** The [index]th operator of the sum (from 0) turned into the next one: + − × ÷ and round again. */
    fun turnOperator(parts: Parts, index: Int): Parts {
        var seen = 0
        fun turn(s: String): String = buildString {
            for (ch in s) {
                if (ch in OPERATORS) {
                    append(if (seen == index) OPERATORS[(OPERATORS.indexOf(ch) + 1) % OPERATORS.length] else ch)
                    seen++
                } else {
                    append(ch)
                }
            }
        }
        val before = turn(parts.before)
        return Parts(before, parts.current, turn(parts.after))
    }

    /** [expression] spaced out for reading, each number put through [number] ("1,200 + 45 ×"). */
    fun pretty(expression: String, number: (String) -> String): String = buildString {
        val current = StringBuilder()
        for (ch in expression) {
            if (ch in OPERATORS) {
                append(number(current.toString())).append(' ').append(ch).append(' ')
                current.clear()
            } else {
                current.append(ch)
            }
        }
        if (current.isNotEmpty()) append(number(current.toString()))
    }.trimEnd()

    private const val HERE = ''

    /** The most the amount field takes: 999,999,999.99. */
    private val MAX = BigDecimal("99999999999")
}
