package bank.core

import korrekt.*

// Function values in objects, class invariants, properties and loops.

data class Money(val cents: Int) { init { require(cents in 0..1_000_000) } }

/** The rule itself has to satisfy the init check. */
data class Fee(val of: (Money) -> Money) { init { require(of(Money(0)) == Money(0)) } }

fun noFee(): Fee = Fee { it }
fun flatFee(m: Money): Fee = Fee { x -> if (x.cents == 0) x else m }
fun pay(f: Fee): Money {
    ensures { r: Money -> r == Money(0) }
    return f.of(Money(0))
}

enum class Kind { Small, Large }
sealed interface Step
data class Change(val by: (Int) -> Int) : Step
data class Skip(val reason: Int) : Step

fun run(s: Step, x: Int): Int {
    ensures { r: Int -> if (s is Change) r == s.by(x) else r == x }
    return when (s) { is Change -> s.by(x); is Skip -> x }
}
fun kinds(): Int {
    ensures { r: Int -> r == 1 }
    val classify = { x: Int -> if (x > 10) Kind.Large else Kind.Small }
    return if (use(classify) == Kind.Large) 1 else 0
}
fun use(f: (Int) -> Kind): Kind { ensures { r: Kind -> r == f(20) }; return f(20) }

/** A function value in a loop: nothing is known about it but that it returns. */
fun count(n: Int, ok: (Int) -> Boolean): Int {
    requires { n in 0..1000 }
    ensures { r: Int -> r in 0..n }
    var found = 0
    for (i in 0 until n) {
        invariant { found in 0..i }
        if (ok(i)) found++
    }
    return found
}
/** The first number for which [ok] is true. */
fun find(n: Int, ok: (Int) -> Boolean): Int? {
    requires { n >= 0 }
    ensures { r: Int? -> r == null || r in 0 until n && ok(r) }
    for (i in 0 until n) if (ok(i)) return i
    return null
}
fun even(): Int? {
    ensures { r: Int? -> r == null || r % 2 == 0 }
    return find(10) { it % 2 == 0 }
}
fun counted(limit: Int): Int = count(10) { it < limit }

/** A lambda that is chosen at run time. */
fun choose(up: Boolean): (Int) -> Boolean {
    ensures { f: (Int) -> Boolean -> f(5) == up }
    return if (up) { x -> x > 3 } else { x -> x < 3 }
}
class Counter(val step: (Int) -> Money, var last: Money) {
    val first = step(0)
    var other: () -> Money = { Money(3) }
}
@Exclusive fun Counter.next(n: Int) {
    ensures { last == step(n) }
    last = step(n)
}
fun counter(): Counter {
    ensures { c: Counter -> c.last == Money(1) && c.first == Money(7) }
    return Counter({ Money(7) }, Money(1))
}
fun Money.halved(): Money { ensures { r: Money -> r.cents == cents / 2 }; return Money(cents / 2) }
fun bound(m: Money): () -> Money {
    ensures { f: () -> Money -> f().cents == m.cents / 2 }
    return m::halved
}
fun unbound(): (Money) -> Money {
    ensures { f: (Money) -> Money -> f(Money(8)) == Money(4) }
    return Money::halved
}
fun constructor(): (Int) -> Kind = { if (it > 0) Kind.Large else Kind.Small }
fun nothing(done: () -> Unit) { done(); done() }
fun callsNothing() { nothing { }; nothing { val x = 3; x + 1 } }
/** In place and stored lambdas together. */
fun mixed(x: Int): Int {
    ensures { r: Int -> r == 6 }
    var sum = 0
    val add = { a: Int -> if (a in 0..10) a else 0 }
    repeat(3) { i -> invariant { sum == 2 * i && add(2) == 2 }; sum += add(2) }
    return sum
}
fun nestedLambdas(a: Int): (Int) -> (Int) -> Boolean {
    ensures { f: (Int) -> (Int) -> Boolean -> f(1)(2) == (a < 2) }
    return { b -> { c -> a < c && b < 2 || a < c } }
}
