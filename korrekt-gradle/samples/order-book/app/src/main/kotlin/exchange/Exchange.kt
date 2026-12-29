package exchange

import exchange.core.OrderBook
import exchange.core.Result
import exchange.core.Trade
import korrekt.Guarded

data class Quote(val bid: Int?, val ask: Int?, val wantedByBuyers: Long, val offeredBySellers: Long)

/**
 * One book for each good, and a lock for each book: trading in tea does not wait for trading in coffee.
 * The build makes sure that nobody uses a book without its lock.
 */
class Exchange(goods: List<String>) {
    private val books: Map<String, Guarded<OrderBook>> = goods.associateWith { Guarded(OrderBook()) }

    fun submit(good: String, buying: Boolean, price: Int, quantity: Int): Result = books.getValue(good).change { it.submit(buying, price, quantity) }
    fun cancel(good: String, id: Int): Int = books.getValue(good).change { it.cancel(id) }
    /** All four numbers belong to the same moment. Several threads can look at the same time. */
    fun quote(good: String): Quote = books.getValue(good).look { Quote(it.bid(), it.ask(), it.wanted(true), it.wanted(false)) }
}

fun Trade?.toList(): List<Trade> = generateSequence(this) { it.next }.toList()
