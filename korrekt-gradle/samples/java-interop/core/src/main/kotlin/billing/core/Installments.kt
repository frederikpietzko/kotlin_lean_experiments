@file:JvmName("Installments")

package billing.core

import korrekt.*

/** [count] payments; the first [larger] of them are one cent higher, so that no cent is lost to rounding. */
public data class Plan(val total: Long, val count: Int, val base: Long, val larger: Int) {
    init {
        require(total in 1..MAX_GROSS && count in 1..60)
        require(larger in 0 until count && base in 0..total)
        require(base * count + larger == total)
    }
}

/** Null if there is nothing to pay, or not between 1 and 60 payments. */
public fun plan(total: Long, count: Int): Plan? {
    ensures { r: Plan? -> (r == null) == (total !in 1..MAX_GROSS || count !in 1..60) }
    ensures { r: Plan? -> r == null || (r.total == total && r.count == count) }
    if (total !in 1..MAX_GROSS || count !in 1..60) return null
    return Plan(total, count, total / count, (total % count).toInt())
}

/** Payment number [index], counted from 0; nothing outside of the plan. */
public fun payment(plan: Plan, index: Int): Long =
    if (index !in 0 until plan.count) 0 else if (index < plan.larger) plan.base + 1 else plan.base

/**
 * All payments together are the total: what a unit test can only sample holds for every plan.
 * `internal` alone would leave the function visible to Java, `@JvmSynthetic` hides it from javac.
 */
@JvmSynthetic
internal fun sumOfPayments(plan: Plan): Long {
    ensures { r: Long -> r == plan.total }
    var sum = 0L
    for (i in 0 until plan.count) {
        invariant { sum == plan.base * i + (if (i < plan.larger) i else plan.larger) }
        sum += payment(plan, i)
    }
    return sum
}
