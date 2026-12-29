package exchange.core

import korrekt.*

/**
 * An order that waits for a partner. It is in exactly one list at any time.
 * The best order has the lowest [rank]: the price for sales, and the negative price for purchases.
 */
internal class Order(val id: Int, val rank: Int, var open: Int) {
    var next: Order? = null
    init { require(rank in -MAX_PRICE..MAX_PRICE && rank != 0 && open in 1..MAX_QUANTITY) }
}

// ---- What the contracts say about lists

@Borrow internal fun Order.price(): Int {
    ensures { r: Int -> r in 1..MAX_PRICE && rank == (if (rank < 0) -r else r) }
    return if (rank < 0) -rank else rank
}

internal fun size(@Borrow list: Order?): Int {
    decreases { list }
    ensures { r: Int -> r >= 0 && (r == 0) == (list == null) }
    if (list == null) return 0
    val rest = size(@Borrow list.next)
    return if (rest == Int.MAX_VALUE) rest else rest + 1
}

/** What all orders together still want to trade. */
internal fun volume(@Borrow list: Order?): Long {
    decreases { list }
    requires { size(list) <= MAX_WAITING }
    ensures { r: Long -> r in 0..size(list) * 1_000_000L }
    return if (list == null) 0 else list.open + volume(@Borrow list.next)
}

/** Only orders of one side, the best price first, and among equal prices the oldest order. */
internal fun sorted(@Borrow list: Order?, buying: Boolean): Boolean {
    decreases { list }
    if (list == null) return true
    if ((list.rank < 0) != buying) return false
    @Borrow val next = list.next
    if (next == null) return true
    return (list.rank < next.rank || list.rank == next.rank && list.id < next.id) && sorted(@Borrow next, buying)
}

/** The highest id, or 0. */
internal fun newest(@Borrow list: Order?): Int {
    decreases { list }
    ensures { r: Int -> r >= 0 }
    if (list == null) return 0
    val rest = newest(@Borrow list.next)
    return if (rest > list.id) rest else list.id
}

/** The id of the best order, or one that is newer than all others if nobody waits. */
internal fun first(@Borrow list: Order?): Int {
    ensures { r: Int -> r == (if (list == null) Int.MAX_VALUE else list.id) }
    return if (list == null) Int.MAX_VALUE else list.id
}

/** The best rank, or one that is worse than all others if nobody waits. */
internal fun rank(@Borrow list: Order?): Int {
    ensures { r: Int -> if (list == null) r == Int.MAX_VALUE else r == list.rank && r in -MAX_PRICE..MAX_PRICE }
    return if (list == null) Int.MAX_VALUE else list.rank
}

// ---- What the book does with lists

/** Puts [new] behind all orders with the same or a better price. */
internal fun insert(@Unique list: Order?, @Unique new: Order): Order {
    decreases { list }
    requires { new.next == null && size(list) < MAX_WAITING && sorted(list, new.rank < 0) && newest(list) < new.id }
    ensures { r: Order -> size(r) == old(size(list)) + 1 && volume(r) == old(volume(list)) + old(new.open) }
    ensures { r: Order -> sorted(r, old(new.rank) < 0) && newest(r) == old(new.id) }
    ensures { r: Order -> if (old(new.rank) < old(rank(list))) r.rank == old(new.rank) && r.id == old(new.id) else r.rank == old(rank(list)) && r.id == old(first(list)) }
    if (list == null || new.rank < list.rank) {
        new.next = list
        return new
    }
    val rest = list.next
    list.next = insert(rest, new)
    return list
}

/** What is left after taking out an order, and how much it still wanted, or 0 if it wasn't there. */
internal class Taken(val rest: Order?, val open: Int)

internal fun take(@Unique list: Order?, id: Int, buying: Boolean): Taken {
    decreases { list }
    requires { size(list) <= MAX_WAITING && sorted(list, buying) }
    ensures { r: Taken -> r.open == old(waiting(list, id)) && volume(r.rest) == old(volume(list)) - r.open }
    ensures { r: Taken -> size(r.rest) == old(size(list)) - (if (r.open > 0) 1 else 0) }
    ensures { r: Taken -> sorted(r.rest, buying) && newest(r.rest) <= old(newest(list)) }
    ensures { r: Taken -> rank(r.rest) > old(rank(list)) || rank(r.rest) == old(rank(list)) && first(r.rest) >= old(first(list)) }
    if (list == null) return Taken(null, 0)
    if (list.id == id) return Taken(list.next, list.open)
    val taken = take(list.next, id, buying)
    list.next = taken.rest
    return Taken(list, taken.open)
}

/** How much the order [id] still wants, or 0 if it is not in the list. */
internal fun waiting(@Borrow list: Order?, id: Int): Int {
    decreases { list }
    ensures { r: Int -> r in 0..MAX_QUANTITY }
    if (list == null) return 0
    return if (list.id == id) list.open else waiting(@Borrow list.next, id)
}
