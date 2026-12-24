package bank.core

import korrekt.*

// Init checks that call functions, for mutable and immutable classes.

class Node internal constructor(val value: Int, internal var next: Node?)

fun length(@Borrow n: Node?): Int {
    decreases { n }
    ensures { r: Int -> r >= 0 && (r == 0) == (n == null) }
    if (n == null) return 0
    val d = length(@Borrow n.next)
    return if (d == Int.MAX_VALUE) d else d + 1
}

class Stack {
    private var top: Node? = null
    var size: Int = 0
        private set
    init { require(length(top) == size && size <= 1000) }

    @Exclusive fun push(x: Int): Boolean {
        ensures { r: Boolean -> r == (old(size) < 1000) && size == old(size) + (if (r) 1 else 0) }
        if (size == 1000) return false
        size++ // for a moment, the check does not hold
        top = Node(x, top)
        return true
    }
    @Exclusive fun pop(): Int? {
        ensures { r: Int? -> (r == null) == (old(size) == 0) && size == old(size) - (if (r == null) 0 else 1) }
        val first = top ?: return null
        top = first.next
        size--
        return first.value
    }
}

/** Contains a checked object, so proofs about it need the check as well. */
class Desk internal constructor(internal val inbox: Stack, done: Int) {
    var done: Int = done
        internal set
    init { require(this.done >= 0) }
}
internal fun work(@Exclusive d: Desk): Boolean {
    ensures { r: Boolean -> r == (old(d.inbox.size) > 0) && (!r || d.inbox.size == old(d.inbox.size) - 1) }
    val x = d.inbox.pop() ?: return false
    if (d.done < 1_000_000) d.done++
    return x == x
}
internal fun empty(): Desk {
    ensures { r: Desk -> r.inbox.size == 0 }
    return Desk(Stack(), 0)
}

sealed interface Items
data object Nothing : Items
data class Item(val cents: Int, val rest: Items) : Items { init { require(cents in 0..1000) } }

fun sum(i: Items): Long {
    decreases { i }
    ensures { r: Long -> r >= 0 }
    return when (i) {
        is Nothing -> 0
        is Item -> { val s = sum(i.rest); if (s > 1_000_000_000) s else s + i.cents }
    }
}
/** The total can never be wrong, no matter who creates a cart. */
data class Cart(val items: Items, val total: Long) {
    init { require(sum(items) == total) }
}
fun add(c: Cart, cents: Int): Cart {
    ensures { r: Cart -> cents !in 0..1000 || c.total > 1_000_000_000 || r.total == c.total + cents }
    if (cents !in 0..1000 || c.total > 1_000_000_000) return c
    return Cart(Item(cents, c.items), c.total + cents)
}
