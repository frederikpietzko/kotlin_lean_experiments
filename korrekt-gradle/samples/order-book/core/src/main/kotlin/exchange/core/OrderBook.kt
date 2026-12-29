package exchange.core

import korrekt.*

public const val MAX_PRICE: Int = 1_000_000
public const val MAX_QUANTITY: Int = 1_000_000

/** How many orders can wait on each side. */
public const val MAX_WAITING: Int = 1_000

/** What was traded. It never changes, so it can leave the book. */
public data class Trade(val with: Int, val price: Int, val quantity: Int, val next: Trade?) {
    init { require(price in 1..MAX_PRICE && quantity in 1..MAX_QUANTITY) }
}

public sealed interface Result
public data class Accepted(val id: Int, val trades: Trade?, val waiting: Int) : Result
public data class Refused(val reason: Reason) : Result
public enum class Reason { BAD_PRICE, BAD_QUANTITY, BOOK_FULL, NO_MORE_IDS }

public fun traded(trades: Trade?): Long {
    decreases { trades }
    ensures { r: Long -> r >= 0 }
    if (trades == null) return 0
    val rest = traded(trades.next)
    return if (rest > Long.MAX_VALUE - trades.quantity) rest else rest + trades.quantity
}

/** Nobody pays more or gets less than they wanted. */
public fun fair(trades: Trade?, buying: Boolean, limit: Int): Boolean {
    decreases { trades }
    if (trades == null) return true
    return (if (buying) trades.price <= limit else trades.price >= limit) && fair(trades.next, buying, limit)
}

/**
 * Buyers and sellers of one good. An order trades at once with the best orders of the other side, at their prices. What is left of it waits.
 * The book changes in place, so only one thread at a time may use it. The build only accepts callers that make sure of that, usually with a `Guarded`.
 */
public class OrderBook {
    private val purchases: Side = Side(true)
    private val sales: Side = Side(false)
    private var lastId: Int = 0

    init {
        require(purchases.buying && !sales.buying && lastId >= 0)
        require(newest(purchases.best) <= lastId && newest(sales.best) <= lastId)
        // Nobody waits although there is a partner.
        require(apart(purchases, sales))
    }

    @Exclusive public fun submit(buying: Boolean, price: Int, quantity: Int): Result {
        ensures { r: Result -> r !is Accepted || price in 1..MAX_PRICE && r.waiting in 0..quantity && traded(r.trades) == 0L + quantity - r.waiting }
        ensures { r: Result -> r !is Accepted || fair(r.trades, buying, price) }
        // Nothing appears and nothing gets lost.
        ensures { r: Result -> r !is Accepted || wanted(buying) == old(wanted(buying)) + r.waiting && wanted(!buying) == old(wanted(!buying)) - traded(r.trades) }
        ensures { r: Result -> r !is Refused || wanted(true) == old(wanted(true)) && wanted(false) == old(wanted(false)) }
        if (price !in 1..MAX_PRICE) return Refused(Reason.BAD_PRICE)
        if (quantity !in 1..MAX_QUANTITY) return Refused(Reason.BAD_QUANTITY)
        if ((if (buying) purchases.size else sales.size) == MAX_WAITING) return Refused(Reason.BOOK_FULL)
        if (lastId == Int.MAX_VALUE) return Refused(Reason.NO_MORE_IDS)
        lastId++
        return if (buying) match(@Exclusive purchases, @Exclusive sales, lastId, price, quantity)
        else match(@Exclusive sales, @Exclusive purchases, lastId, price, quantity)
    }

    /** Takes back an order, and returns how much it still wanted, or 0 if it isn't waiting. */
    @Exclusive public fun cancel(id: Int): Int {
        ensures { r: Int -> r == old(remaining(id)) }
        ensures { r: Int -> wanted(true) + wanted(false) == old(wanted(true)) + old(wanted(false)) - r }
        val open = purchases.cancel(id)
        return if (open > 0) open else sales.cancel(id)
    }

    /** How much all waiting purchases or sales want together. */
    @Borrow public fun wanted(buying: Boolean): Long {
        ensures { r: Long -> r in 0..1_000_000_000L }
        return if (buying) volume(@Borrow purchases.best) else volume(@Borrow sales.best)
    }

    /** How much the order still wants, or 0 if it isn't waiting. */
    @Borrow public fun remaining(id: Int): Int {
        ensures { r: Int -> r in 0..MAX_QUANTITY }
        val purchase = waiting(@Borrow purchases.best, id)
        return if (purchase > 0) purchase else waiting(@Borrow sales.best, id)
    }

    /** The highest price that somebody wants to pay. */
    @Borrow public fun bid(): Int? {
        ensures { r: Int? -> r == null || r in 1..MAX_PRICE }
        @Borrow val best = purchases.best
        return if (best == null) null else -best.rank
    }

    /** The lowest price that somebody wants to get. It is always higher than [bid]. */
    @Borrow public fun ask(): Int? {
        ensures { r: Int? -> r == null || r in 1..MAX_PRICE }
        ensures { r: Int? -> r == null || bid() == null || bid()!! < r }
        @Borrow val best = sales.best
        return if (best == null) null else best.rank
    }
}
