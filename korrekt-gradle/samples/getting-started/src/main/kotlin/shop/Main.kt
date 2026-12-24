package shop

import shop.order.*

/** Ordinary Kotlin around the verified package: parsing, loops, output. */
fun main(args: Array<String>) {
    val commands = args.toList().ifEmpty { listOf("place:4999", "ship", "pay:2000", "pay:3000", "pay:2999", "ship", "cancel") }
    var order: Order = Draft
    for (text in commands) {
        val command = parse(text) ?: run { println("$text: unknown command"); continue }
        when (val decision = decide(order, command)) {
            is Accepted -> { order = decision.order; println("${text.padEnd(11)} -> $order") }
            is Rejected -> println("${text.padEnd(11)} -> rejected: ${decision.reason}")
        }
    }
}

fun parse(text: String): Command? {
    val (name, amount) = text.split(':', limit = 2).let { it[0] to it.getOrNull(1)?.toLongOrNull() }
    return when (name) {
        "place" -> amount?.let(::Place)
        "pay" -> amount?.let(::Pay)
        "ship" -> Ship
        "cancel" -> Cancel
        else -> null
    }
}
