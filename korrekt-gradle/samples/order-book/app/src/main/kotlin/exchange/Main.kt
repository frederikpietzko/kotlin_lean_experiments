package exchange

import exchange.core.Accepted
import exchange.core.Refused
import kotlin.concurrent.thread
import kotlin.random.Random

fun main() {
    val exchange = Exchange(listOf("tea", "coffee"))
    fun submit(who: String, good: String, buying: Boolean, price: Int, quantity: Int) {
        val order = "$who ${if (buying) "buys" else "sells"} $quantity $good at $price"
        println(when (val r = exchange.submit(good, buying, price, quantity)) {
            is Accepted -> "$order -> order ${r.id}, trades ${r.trades.toList().map { "${it.quantity} at ${it.price} with order ${it.with}" }}, ${r.waiting} waiting"
            is Refused -> "$order -> ${r.reason}"
        })
    }
    submit("Ada", "tea", false, 105, 10)
    submit("Ben", "tea", false, 103, 5)
    submit("Cem", "tea", false, 103, 5)
    submit("Dana", "tea", true, 104, 7)   // Ben was first, so all of Ben's tea is sold before Cem's
    submit("Eva", "tea", true, 0, 7)
    println("tea: ${exchange.quote("tea")}")

    val traders = List(8) { n ->
        thread {
            val random = Random(n)
            repeat(5_000) { exchange.submit("coffee", random.nextBoolean(), random.nextInt(90, 111), random.nextInt(1, 50)) }
        }
    }
    traders.forEach { it.join() }
    println("coffee, after 40,000 orders from 8 threads: ${exchange.quote("coffee")}")
}
