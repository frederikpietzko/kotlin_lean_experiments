package bank.core

import korrekt.*

// The examples of the README, so that they stay correct.

class Account(val id: Int) {
    var balance: Long = 0
        internal set
    init { require(this.balance in 0..1_000_000) }
    @Exclusive fun deposit(cents: Long): Boolean { if (cents !in 0..1_000_000 - balance) return false; balance += cents; return true }
    @Borrow fun covers(cents: Long): Boolean = cents <= balance
}

/** A function of your own for lambdas that run in place. */
internal inline fun <T> booking(@Exclusive a: Account, fee: Long, action: (Account) -> T): T? {
    if (a.balance < fee || fee < 0) return null
    a.balance -= fee
    return action(a)
}
fun withdraw(@Exclusive a: Account, cents: Long): Boolean {
    ensures { r: Boolean -> a.balance == old(a.balance) - (if (r) cents + 5 else 0) }
    if (cents < 0 || a.balance - 5 < cents) return false
    return booking(@Exclusive a, fee = 5) { it.balance -= cents; true } ?: false
}
internal fun interest(years: Int): Int {
    requires { years in 0..100 }
    ensures { r: Int -> r == 100 + 3 * years }
    var total = 100
    repeat(years) { i -> invariant { total == 100 + 3 * i }; total += 3 }
    return total
}

/** Functions as values. */
data class Discount(val percent: Int, @Trusted val applies: (Long) -> Boolean) { init { require(percent in 0..100) } }

fun price(d: Discount, cents: Long): Long {
    ensures { r: Long -> cents !in 0..1_000_000 || r in 0..cents && (d.applies(cents) || r == cents) }
    return if (cents in 0..1_000_000 && d.applies(cents)) cents - cents * d.percent / 100 else cents
}
fun atLeast(limit: Long): (Long) -> Boolean {
    ensures { f: (Long) -> Boolean -> f(limit) }
    return { it >= limit }
}

/** Two threads in the core. */
internal fun depositBoth(@Exclusive a: Account, @Exclusive b: Account, cents: Long) {
    requires { cents in 0..1000 && a.balance <= 1000 && b.balance <= 1000 }
    parallel({ a.deposit(cents) }, { b.deposit(cents) })
}
