package shelf.core

import korrekt.*

// 4. A list that changes in place. Every item has one owner: the shelf, or the item before it.

internal class Item(val id: Int, val grams: Int) {
    var next: Item? = null
    init { require(this.grams in 1..MAX_WEIGHT) }
}

/** Only contracts call it, so the recursion costs nothing. It stops at the largest number instead of overflowing. */
internal fun total(@Borrow list: Item?): Long {
    decreases { list }
    ensures { r: Long -> r >= 0 && (list != null || r == 0L) }
    if (list == null) return 0
    val rest = total(@Borrow list.next)
    return if (rest > Long.MAX_VALUE - list.grams) Long.MAX_VALUE else rest + list.grams
}

/** How many items have this id. */
internal fun count(@Borrow list: Item?, id: Int): Long {
    decreases { list }
    ensures { r: Long -> r in 0..total(list) } // every item weighs something, so there cannot be more items than grams
    if (list == null) return 0
    val rest = count(@Borrow list.next, id)
    return if (list.id != id || rest == Long.MAX_VALUE) rest else rest + 1
}

internal class Removed(val grams: Int, var rest: Item?) // `rest` is a `var`, so that the caller can take it out

/**
 * Takes the list over and always gives it back. With 0 grams, nothing was found.
 * The contract holds for [any] id, so nothing else gets lost. Nobody looks at this parameter, it only makes the claim general.
 */
internal fun remove(@Unique list: Item?, id: Int, any: Int): Removed {
    decreases { list }
    requires { total(list) < Long.MAX_VALUE }
    ensures { r: Removed -> r.grams in 0..MAX_WEIGHT && total(r.rest) == old(total(list)) - r.grams }
    ensures { r: Removed -> (r.grams == 0) == (old(count(list, id)) == 0L) }
    ensures { r: Removed -> count(r.rest, any) == old(count(list, any)) - (if (any == id && r.grams > 0) 1 else 0) }
    if (list == null) return Removed(0, null)
    val rest = list.next
    list.next = null
    if (list.id == id) return Removed(list.grams, rest)
    val removed = remove(rest, id, any)
    list.next = removed.rest
    removed.rest = list
    return removed
}

// 5. The class that other code sees. `init` holds whenever nobody is inside of one of its functions.

public class Shelf(public val capacity: Int) {
    private var items: Item? = null
    public var weight: Int = 0
        private set

    init {
        require(capacity in 1..MAX_WEIGHT)
        require(weight in 0..capacity && total(items) == weight.toLong())
    }

    @Borrow public fun fits(w: Weight): Boolean = w.grams <= capacity - weight

    @Exclusive public fun put(id: Int, w: Weight): Boolean {
        ensures { r: Boolean -> r == (w.grams <= capacity - old(weight)) && weight == old(weight) + (if (r) w.grams else 0) }
        ensures { r: Boolean -> !r || count(items, id) > 0 }
        if (!fits(w)) return false
        val item = Item(id, w.grams)
        item.next = items
        items = item
        weight += w.grams
        return true
    }

    /** Returns the weight of the item, or 0 if there is none with this id. */
    @Exclusive public fun take(id: Int): Int {
        ensures { r: Int -> weight == old(weight) - r && (r == 0) == (old(count(items, id)) == 0L) }
        ensures { r: Int -> r == 0 || count(items, id) == old(count(items, id)) - 1 }
        val removed = remove(items, id, id) // `items` is gone now, and has to come back before the function ends
        items = removed.rest
        weight -= removed.grams
        return removed.grams
    }
}

// 6. Two objects at once. The rule that they cannot be the same one makes the contract true.

internal class Counter(var n: Int)

internal fun move(@Exclusive from: Counter, @Exclusive to: Counter, k: Int): Boolean {
    ensures { r: Boolean -> r == (k in 0..1000 && old(from.n) >= k && old(to.n) <= 1000) }
    ensures { r: Boolean -> from.n == old(from.n) - (if (r) k else 0) && to.n == old(to.n) + (if (r) k else 0) }
    if (k !in 0..1000 || from.n < k || to.n > 1000) return false
    from.n -= k
    to.n += k
    return true
}

internal fun both(@Exclusive a: Counter, @Exclusive b: Counter): Unit {
    requires { a.n in 0..1000 && b.n in 0..1000 }
    ensures { a.n == old(a.n) + 1 && b.n == old(b.n) + 2 }
    parallel({ a.n += 1 }, { b.n += 2 }) // different objects, so two threads may do it at the same time
}

// 7. Functions as values: from outside only with @Trusted, and with @Portable if every thread may call them.

public data class Filter(@Trusted val allowed: @Portable (Int) -> Boolean) {
    public fun firstAllowed(a: Int, b: Int): Int? {
        ensures { r: Int? -> r == null || allowed(r) }
        ensures { r: Int? -> r != null || !allowed(a) && !allowed(b) }
        return if (allowed(a)) a else if (allowed(b)) b else null
    }
}
