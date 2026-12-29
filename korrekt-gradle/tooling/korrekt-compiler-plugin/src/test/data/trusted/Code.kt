package bank.core

import korrekt.*

// Functions from code that is not verified, where the core says that it relies on them.

data class Rule(val limit: Int, @Trusted val test: (Int) -> Boolean)
class Price internal constructor(val base: Int, internal val change: (Int) -> Int) { internal var last: (Int) -> Int = change }
class Meter(@Trusted val onTick: @Portable () -> Int) { var after: () -> Int = { 1 }; internal set }

fun applies(r: Rule, n: Int): Boolean { ensures { b: Boolean -> b == (n < r.limit && r.test(n)) }; return n < r.limit && r.test(n) }
fun first(n: Int, @Trusted ok: (Int) -> Boolean): Int {
    ensures { r: Int -> r == -1 || r in 0..<n && ok(r) }
    for (i in 0 until n) if (ok(i)) return i
    return -1
}
internal fun inner(f: () -> Int): Int = f()
fun returns(k: Int): (Int) -> Boolean = { it > k }
private fun hidden(f: (Int) -> Int): Int = f(1)
fun usesHidden(): Int { ensures { r: Int -> r == 5 }; return hidden { if (it == 1) 5 else 6 } }
@ConsistentCopyVisibility data class Folds internal constructor(internal val f: ((Int) -> Int) -> Int)
fun higher(@Trusted f: ((Int) -> Int) -> Int): Int = f { it }
fun returnsFunction(k: Int): (Int) -> (Int) -> Int = { a -> { b -> if (a > b) k else a } }
