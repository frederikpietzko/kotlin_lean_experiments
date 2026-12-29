package exchange.core

import korrekt.*

/** One side of the book: all purchases, or all sales. */
internal class Side(val buying: Boolean) {
    var best: Order? = null
    var size: Int = 0
    init { require(sorted(this.best, buying) && size(this.best) == this.size && this.size in 0..MAX_WAITING) }
}

/** Trades with the best orders until [quantity] is reached or nobody accepts [price] any more. */
@Exclusive internal fun Side.trade(price: Int, quantity: Int): Trade? {
    decreases { size }
    requires { quantity in 0..MAX_QUANTITY && price in 1..MAX_PRICE }
    ensures { r: Trade? -> traded(r) <= quantity && volume(best) == old(volume(best)) - traded(r) }
    ensures { r: Trade? -> fair(r, !buying, price) }
    // The best order comes first, and it is the one that names the price.
    ensures { r: Trade? -> r == null || r.with == old(first(best)) && r.price == (if (buying) -old(rank(best)) else old(rank(best))) }
    ensures { r: Trade? -> traded(r) == quantity.toLong() || !accepts(price) }
    ensures { rank(best) >= old(rank(best)) && size <= old(size) && newest(best) <= old(newest(best)) }
    if (quantity == 0 || !accepts(price)) return null
    val order = best ?: return null
    val trade = Trade(order.id, order.price(), if (order.open > quantity) quantity else order.open, null)
    if (order.open > quantity) {
        order.open -= quantity
        best = order
        return trade
    }
    best = order.next
    size--
    return trade.copy(next = trade(price, quantity - trade.quantity))
}

/** Takes an order out, and returns how much it still wanted, or 0 if it isn't here. */
@Exclusive internal fun Side.cancel(id: Int): Int {
    ensures { r: Int -> r == old(waiting(best, id)) && volume(best) == old(volume(best)) - r }
    ensures { rank(best) >= old(rank(best)) && newest(best) <= old(newest(best)) }
    ensures { r: Int -> r > 0 || size == old(size) }
    val taken = take(best, id, buying)
    best = taken.rest
    if (taken.open > 0) size--
    return taken.open
}

/** The rank of an order for this side. */
@Borrow internal fun Side.rankOf(price: Int): Int {
    requires { price in 1..MAX_PRICE }
    ensures { r: Int -> r == (if (buying) -price else price) }
    return if (buying) -price else price
}

/** Does anybody on this side trade for [price]? */
@Borrow internal fun Side.accepts(price: Int): Boolean {
    @Borrow val order = best
    if (order == null) return false
    return if (buying) order.price() >= price else order.price() <= price
}

/** Is there nobody on one side who could trade with somebody on the other side? */
internal fun apart(@Borrow a: Side, @Borrow b: Side): Boolean = 0L + rank(@Borrow a.best) + rank(@Borrow b.best) > 0

/** Trades with [other], and what is left waits in [own]. The compiler makes sure that these are two different sides. */
internal fun match(@Exclusive own: Side, @Exclusive other: Side, id: Int, price: Int, quantity: Int): Accepted {
    requires { own.buying != other.buying && own.size < MAX_WAITING && newest(own.best) < id && apart(own, other) }
    requires { price in 1..MAX_PRICE && quantity in 1..MAX_QUANTITY }
    ensures { r: Accepted -> r.id == id && r.waiting in 0..quantity && traded(r.trades) == 0L + quantity - r.waiting }
    ensures { r: Accepted -> fair(r.trades, own.buying, price) }
    ensures { r: Accepted -> volume(own.best) == old(volume(own.best)) + r.waiting && volume(other.best) == old(volume(other.best)) - traded(r.trades) }
    ensures { apart(own, other) && newest(own.best) <= id && newest(other.best) <= old(newest(other.best)) }
    val trades = other.trade(price, quantity)
    val waiting = quantity - traded(trades).toInt()
    if (waiting > 0) {
        val order = Order(id, own.rankOf(price), waiting)
        own.best = insert(own.best, order)
        own.size++
    }
    return Accepted(id, trades, waiting)
}
