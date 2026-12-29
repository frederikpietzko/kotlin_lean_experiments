package app

import bank.core.*
import korrekt.*
import kotlin.concurrent.thread

/** Ordinary Kotlin around the core. */
class Till {
    private val account = Guarded(Account(1))

    fun deposit(cents: Long): Boolean = account.change { it.deposit(cents) }          // one thread at a time
    fun covers(cents: Long): Boolean = account.look { it.covers(cents) }              // several can look at once
}
fun main() {
    val till = Till()
    List(4) { thread { till.deposit(10) } }.forEach { it.join() }
    println(price(Discount(10, atLeast(500)), 1000))
}
