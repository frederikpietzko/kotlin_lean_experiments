package exchange

import exchange.core.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread
import kotlin.random.Random

class ExchangeTest {
    private class Waiting(val id: Int, val buying: Boolean, val price: Int, var open: Int)

    /** That the best order comes first, and among equal prices the oldest, is only proved for the lists. This compares the whole book with an obvious implementation. */
    @Test fun `behaves like a book made of lists`() {
        for (seed in 1..300) {
            val random = Random(seed); val book = OrderBook(); val waiting = mutableListOf<Waiting>(); var lastId = 0
            repeat(300) {
                if (random.nextInt(5) == 0) {
                    val id = random.nextInt(0, lastId + 2); val order = waiting.find { it.id == id }
                    assertEquals(order?.open ?: 0, book.cancel(id)); waiting.remove(order)
                } else {
                    val buying = random.nextBoolean(); val price = random.nextInt(0, 12); val quantity = random.nextInt(0, 30)
                    val expected = when {
                        price == 0 -> Refused(Reason.BAD_PRICE)
                        quantity == 0 -> Refused(Reason.BAD_QUANTITY)
                        else -> {
                            var open = quantity; val trades = mutableListOf<Trade>()
                            val partners = waiting.filter { it.buying != buying && if (buying) it.price <= price else it.price >= price }
                            for (p in partners.sortedWith(compareBy({ if (buying) it.price else -it.price }, { it.id }))) {
                                val n = minOf(open, p.open); if (n == 0) break
                                trades += Trade(p.id, p.price, n, null); open -= n; p.open -= n
                            }
                            waiting.removeAll { it.open == 0 }; lastId++
                            if (open > 0) waiting += Waiting(lastId, buying, price, open)
                            Accepted(lastId, trades.foldRight(null as Trade?) { t, rest -> t.copy(next = rest) }, open)
                        }
                    }
                    assertEquals(expected, book.submit(buying, price, quantity))
                }
                assertEquals(waiting.filter { it.buying }.maxOfOrNull { it.price }, book.bid())
                assertEquals(waiting.filter { !it.buying }.minOfOrNull { it.price }, book.ask())
                for (b in listOf(true, false)) assertEquals(waiting.filter { it.buying == b }.sumOf { it.open.toLong() }, book.wanted(b))
                for (id in 0..lastId + 1) assertEquals(waiting.find { it.id == id }?.open ?: 0, book.remaining(id))
            }
        }
    }

    /** The proof doesn't know that the stack ends somewhere. The functions are recursive, and this is as deep as they get. */
    @Test fun `a full book`() {
        val book = OrderBook()
        repeat(MAX_WAITING) { assertEquals(Accepted(it + 1, null, 2), book.submit(false, 1 + it, 2)) }
        assertEquals(Refused(Reason.BOOK_FULL), book.submit(false, 5, 1))
        val all = book.submit(true, MAX_PRICE, 2 * MAX_WAITING + 7) as Accepted
        assertEquals(MAX_WAITING, all.trades.toList().size); assertEquals(7, all.waiting)
        assertEquals(null, book.ask()); assertEquals(MAX_PRICE, book.bid())
    }

    /** One thread at a time uses a book: the build checks that. This test is about the exchange as a whole. */
    @Test fun `what is bought is also sold`() {
        val exchange = Exchange(listOf("tea", "coffee")); val accepted = ConcurrentLinkedQueue<Triple<String, Boolean, Accepted>>(); val problems = ConcurrentLinkedQueue<Any>()
        List(8) { n -> thread {
            try {
                val random = Random(n)
                repeat(3_000) {
                    val good = if (random.nextBoolean()) "tea" else "coffee"; val buying = random.nextBoolean()
                    val r = exchange.submit(good, buying, random.nextInt(95, 106), random.nextInt(1, 100))
                    if (r is Accepted) accepted += Triple(good, buying, r)
                    val q = exchange.quote(good); if (q.bid != null && q.ask != null && q.bid >= q.ask) problems += q
                }
            } catch (e: Throwable) { problems += e }
        } }.forEach { it.join() }
        assertTrue(problems.isEmpty()) { problems.first().toString() }
        for (good in listOf("tea", "coffee")) {
            val orders = accepted.filter { it.first == good }; val buying = orders.associate { it.third.id to it.second }
            fun wanted(b: Boolean) = orders.filter { it.second == b }.sumOf { traded(it.third.trades) + it.third.waiting }
            for ((_, b, r) in orders) for (t in r.trades.toList()) assertEquals(!b, buying[t.with])
            val traded = orders.sumOf { traded(it.third.trades) }; assertTrue(traded > 0)
            exchange.quote(good).let { assertEquals(wanted(true) - traded, it.wantedByBuyers); assertEquals(wanted(false) - traded, it.offeredBySellers) }
        }
    }
}
