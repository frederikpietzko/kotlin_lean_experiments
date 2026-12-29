package metrics.core

import korrekt.*

/** Counts the values that are at most [upTo] and belong to no bucket before. */
internal class Bucket(val upTo: Int, var next: Bucket?) {
    var count: Long = 0
    init { require(this.count in 0..MAX_VALUES) }
}

internal fun buckets(limits: Limits?): Bucket? {
    decreases { limits }
    ensures { r: Bucket? -> has(r, limits) && sum(r) == 0L }
    return if (limits == null) null else Bucket(limits.upTo, buckets(limits.next))
}

// ---- What the contracts say about lists of buckets

/** Do the buckets have these limits? */
internal fun has(@Borrow list: Bucket?, limits: Limits?): Boolean {
    decreases { limits }
    if (list == null) return limits == null
    if (limits == null) return false
    return list.upTo == limits.upTo && has(@Borrow list.next, limits.next)
}

/** All values in these buckets. */
internal fun sum(@Borrow list: Bucket?): Long {
    decreases { list }
    ensures { r: Long -> r >= 0 }
    if (list == null) return 0
    val rest = sum(@Borrow list.next)
    return if (rest > Long.MAX_VALUE - list.count) Long.MAX_VALUE else rest + list.count
}

/** The values in all buckets up to [limit]. */
internal fun sumTo(@Borrow list: Bucket?, limit: Int): Long {
    decreases { list }
    ensures { r: Long -> r in 0..sum(list) }
    if (list == null || list.upTo > limit) return 0
    val rest = sumTo(@Borrow list.next, limit)
    return if (rest > Long.MAX_VALUE - list.count) Long.MAX_VALUE else rest + list.count
}

internal fun isLimit(limits: Limits?, limit: Int): Boolean {
    decreases { limits }
    ensures { r: Boolean -> !r || limits != null && limit >= limits.upTo }
    if (limits == null) return false
    return limits.upTo == limit || isLimit(limits.next, limit)
}

// ---- What a histogram does with its buckets. Nobody hands them over: they are borrowed, and change in place.

/** Counts [value] in its bucket, or returns false if it is over all limits. The contract holds for [any] limit, so it is the right bucket. */
internal fun count(@Exclusive list: Bucket?, value: Int, limits: Limits?, any: Int): Boolean {
    decreases { limits }
    requires { has(list, limits) && sum(list) < MAX_VALUES }
    ensures { r: Boolean -> has(list, limits) && sum(list) == old(sum(list)) + (if (r) 1 else 0) }
    ensures { value <= any || sumTo(list, any) == old(sumTo(list, any)) }
    ensures { value > any || !isLimit(limits, any) || sumTo(list, any) == old(sumTo(list, any)) + 1 }
    if (list == null) return false
    if (value <= list.upTo) {
        list.count++
        return true
    }
    return count(@Exclusive list.next, value, limits?.next, any)
}

/** What the buckets contain, for others to read. It is the same up to [any] limit. */
internal fun copy(@Borrow list: Bucket?, limits: Limits?, any: Int): Counts? {
    decreases { limits }
    requires { has(list, limits) }
    ensures { r: Counts? -> sumOf(r) == sum(list) && haveLimits(r, limits) }
    ensures { r: Counts? -> sumUpTo(r, any) == sumTo(list, any) }
    return if (list == null) null else Counts(list.upTo, list.count, copy(@Borrow list.next, limits?.next, any))
}

internal fun clear(@Exclusive list: Bucket?, limits: Limits?) {
    decreases { limits }
    requires { has(list, limits) }
    ensures { has(list, limits) && sum(list) == 0L }
    if (list == null) return
    list.count = 0
    clear(@Exclusive list.next, limits?.next)
}
