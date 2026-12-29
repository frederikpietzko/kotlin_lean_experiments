package logs.core

import korrekt.*

/** An entry is in exactly one list at any time. Sorting moves entries around and creates none. */
internal class Entry(val line: Line) {
    var next: Entry? = null
}

/** From this length on, sorting in two threads is worth it. */
internal const val LONG: Int = 5_000

// ---- What the contracts say about lists. These functions are recursive, so nothing else calls them: lists can be longer than the stack.

internal fun size(@Borrow list: Entry?): Long {
    decreases { list }
    ensures { r: Long -> r >= 0 && (r == 0L) == (list == null) }
    if (list == null) return 0
    val rest = size(@Borrow list.next)
    return if (rest == Long.MAX_VALUE) rest else rest + 1
}

/** How often [line] is in the list. */
internal fun count(@Borrow list: Entry?, line: Line): Long {
    decreases { list }
    ensures { r: Long -> r in 0..size(list) }
    if (list == null) return 0
    val rest = count(@Borrow list.next, line)
    return if (list.line != line || rest == Long.MAX_VALUE) rest else rest + 1
}

/** May [a] come directly before [b]? With [up], the earlier line comes first, otherwise the later one. */
internal fun fits(@Borrow a: Entry?, @Borrow b: Entry?, up: Boolean): Boolean {
    if (a == null) return true
    if (b == null) return true
    return if (up) !b.line.isBefore(a.line) else !a.line.isBefore(b.line)
}

/** A law for the prover, which does not see it by itself: one of two entries can always come first. It does nothing at run time. */
internal fun oneFits(@Borrow a: Entry?, @Borrow b: Entry?, up: Boolean) {
    ensures { fits(a, b, up) || fits(b, a, up) }
}

internal fun ordered(@Borrow list: Entry?, up: Boolean): Boolean {
    decreases { list }
    ensures { r: Boolean -> r || size(list) > 1 }
    if (list == null) return true
    return fits(@Borrow list, @Borrow list.next, up) && ordered(@Borrow list.next, up)
}

// ---- Merge sort

internal class Halves(var a: Entry?, var b: Entry?)

internal fun split(@Unique list: Entry?, any: Line): Halves {
    requires { size(list) <= MAX_LINES }
    ensures { r: Halves -> size(r.a) == old(size(list)) / 2 && size(r.b) == old(size(list)) - size(r.a) }
    ensures { r: Halves -> count(r.a, any) + count(r.b, any) == old(count(list, any)) }
    var rest = list
    var a: Entry? = null
    var b: Entry? = null
    while (rest != null) {
        decreases { rest }
        invariant { size(a) + size(b) + size(rest) == old(size(list)) && size(b) - size(a) in 0..1 }
        invariant { count(a, any) + count(b, any) + count(rest, any) == old(count(list, any)) }
        val entry = rest
        rest = entry.next
        entry.next = a
        a = b
        b = entry
    }
    return Halves(a, b)
}

/** Merges two lists with [size] entries that are ordered in the same way. Every entry goes to the front of the result, so that is ordered the other way round. */
internal fun merge(@Unique a: Entry?, @Unique b: Entry?, size: Int, up: Boolean, any: Line): Entry? {
    requires { ordered(a, up) && ordered(b, up) && size(a) + size(b) == size.toLong() }
    ensures { r: Entry? -> ordered(r, !up) && size(r) == size.toLong() }
    ensures { r: Entry? -> count(r, any) == old(count(a, any)) + old(count(b, any)) }
    var x = a
    var y = b
    var done: Entry? = null
    var open = size
    while (x != null || y != null) {
        decreases { open }
        invariant { ordered(x, up) && ordered(y, up) && ordered(done, !up) && fits(done, x, up) && fits(done, y, up) }
        invariant { size(x) + size(y) == open.toLong() && size(done) == 0L + size - open }
        invariant { count(done, any) + count(x, any) + count(y, any) == old(count(a, any)) + old(count(b, any)) }
        if (y == null || x != null && fits(@Borrow x, @Borrow y, up)) {
            val entry = x!!
            x = entry.next
            entry.next = done
            done = entry
        } else {
            oneFits(@Borrow x, @Borrow y, up)
            val entry = y
            y = entry.next
            entry.next = done
            done = entry
        }
        open--
    }
    return done
}

/** Sorts [size] entries. Long lists are sorted by several threads. The contract holds for [any] line, so no line gets lost, and none is there twice. */
internal fun sort(@Unique list: Entry?, size: Int, up: Boolean, any: Line): Entry? {
    decreases { size }
    requires { size(list) == size.toLong() && size <= MAX_LINES }
    ensures { r: Entry? -> ordered(r, up) && size(r) == size.toLong() && count(r, any) == old(count(list, any)) }
    if (size < 2) return list
    val halves = split(list, any)
    var a = halves.a
    var b = halves.b
    if (size < LONG) {
        a = sort(a, size / 2, !up, any)
        b = sort(b, size - size / 2, !up, any)
    } else {
        parallel({ a = sort(a, size / 2, !up, any) }, { b = sort(b, size - size / 2, !up, any) })
    }
    return merge(a, b, size, !up, any)
}
