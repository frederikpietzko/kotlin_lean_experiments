package metrics.core

import korrekt.*

/** Upper limits in ascending order. */
public data class Limits(val upTo: Int, val next: Limits?) {
    init { require(next == null || upTo < next.upTo) }
}

/** How many values are at most [upTo], and over the limit before. */
public data class Counts(val upTo: Int, val count: Long, val next: Counts?) {
    init { require(count in 0..MAX_VALUES && (next == null || upTo < next.upTo)) }
}

/** The content of one or more histograms. It never changes, so all threads can use it without a lock. */
public data class Snapshot(val counts: Counts?, val over: Long, val total: Long) {
    init { require(total in 0..MAX_VALUES && over in 0..total && sumOf(counts) == total - over) }

    /** All values of both, or null if the limits are different or it is too much. */
    public fun plus(other: Snapshot): Snapshot? {
        ensures { r: Snapshot? -> (r == null) == (!sameLimits(counts, other.counts) || other.total > MAX_VALUES - total) }
        ensures { r: Snapshot? -> r == null || r.total == total + other.total && r.over == over + other.over && sameLimits(r.counts, counts) }
        if (!sameLimits(counts, other.counts) || other.total > MAX_VALUES - total) return null
        return Snapshot(both(counts, other.counts), over + other.over, total + other.total)
    }

    /**
     * The lowest limit that covers [perMille] of 1,000 values, for example 990 for "99 % of all requests took at most …".
     * Null if there are no values, or if the limits are too low to say it.
     */
    public fun quantile(perMille: Int): Int? {
        ensures { r: Int? -> r == null || sumUpTo(counts, r) * 1000 >= total * perMille && (r == Int.MIN_VALUE || sumUpTo(counts, r - 1) * 1000 < total * perMille) }
        ensures { r: Int? -> r != null || perMille !in 1..1000 || total == 0L || (total - over) * 1000 < total * perMille }
        if (perMille !in 1..1000 || total == 0L) return null
        return find(counts, share(total, perMille))
    }
}

/** [perMille] of 1,000, rounded up. */
private fun share(total: Long, perMille: Int): Long {
    requires { total in 1..MAX_VALUES && perMille in 1..1000 }
    ensures { r: Long -> r in 1..total && r * 1000 >= total * perMille && (r - 1) * 1000 < total * perMille }
    return (total * perMille + 999) / 1000
}

/** All counted values. */
public fun sumOf(counts: Counts?): Long {
    decreases { counts }
    ensures { r: Long -> r >= 0 }
    if (counts == null) return 0
    val rest = sumOf(counts.next)
    return if (rest > Long.MAX_VALUE - counts.count) Long.MAX_VALUE else rest + counts.count
}

/** The values up to [limit], as far as the limits allow to say that. */
public fun sumUpTo(counts: Counts?, limit: Int): Long {
    decreases { counts }
    ensures { r: Long -> r in 0..sumOf(counts) }
    if (counts == null || counts.upTo > limit) return 0
    val rest = sumUpTo(counts.next, limit)
    return if (rest > Long.MAX_VALUE - counts.count) Long.MAX_VALUE else rest + counts.count
}

internal fun haveLimits(counts: Counts?, limits: Limits?): Boolean {
    decreases { counts }
    ensures { r: Boolean -> !r || (counts == null) == (limits == null) && (counts == null || counts.upTo == limits!!.upTo) }
    if (counts == null || limits == null) return counts == null && limits == null
    return counts.upTo == limits.upTo && haveLimits(counts.next, limits.next)
}

public fun sameLimits(a: Counts?, b: Counts?): Boolean {
    decreases { a }
    ensures { r: Boolean -> !r || (a == null) == (b == null) && (a == null || a.upTo == b!!.upTo) }
    if (a == null || b == null) return a == null && b == null
    return a.upTo == b.upTo && sameLimits(a.next, b.next)
}

private fun both(a: Counts?, b: Counts?): Counts? {
    decreases { a }
    requires { sameLimits(a, b) && sumOf(a) <= MAX_VALUES && sumOf(b) <= MAX_VALUES - sumOf(a) }
    ensures { r: Counts? -> sameLimits(r, a) && sumOf(r) == sumOf(a) + sumOf(b) }
    if (a == null || b == null) return null
    return Counts(a.upTo, a.count + b.count, both(a.next, b.next))
}

/** The first limit up to which there are [wanted] values, or null if there are not that many. */
private fun find(counts: Counts?, wanted: Long): Int? {
    decreases { counts }
    requires { sumOf(counts) <= MAX_VALUES && wanted > 0 }
    ensures { r: Int? -> r != null || sumOf(counts) < wanted }
    ensures { r: Int? -> r == null || counts != null && r >= counts.upTo }
    ensures { r: Int? -> r == null || sumUpTo(counts, r) >= wanted }
    ensures { r: Int? -> r == null || r == Int.MIN_VALUE || sumUpTo(counts, r - 1) < wanted }
    if (counts == null) return null
    if (counts.count >= wanted) return counts.upTo
    return find(counts.next, wanted - counts.count)
}
