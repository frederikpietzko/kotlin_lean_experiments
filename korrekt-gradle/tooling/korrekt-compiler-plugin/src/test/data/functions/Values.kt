package bank.core

import korrekt.*

// Functions as values: passed to functions that are not inline, returned, and stored.

data class Percent(val value: Int) { init { require(value in 0..100) } }

fun half(x: Int): Int { ensures { r: Int -> r == x / 2 }; return x / 2 }

/** The contract can talk about what the function does. */
fun twice(x: Int, f: (Int) -> Int): Int {
    ensures { r: Int -> r == f(f(x)) }
    return f(f(x))
}
fun callsTwice(x: Int): Int {
    ensures { r: Int -> r == x / 4 }
    return twice(x) { it / 2 }
}
fun withReference(x: Int): Int {
    ensures { r: Int -> r == x / 2 / 2 }
    return twice(x, ::half)
}
fun captures(x: Int, y: Int): Int {
    requires { y in 1..100 }
    ensures { r: Int -> r == x / y / y }
    return twice(x) { requires { y != 0 && y != -1 }; it / y }
}
fun divider(n: Int): (Int) -> Int {
    requires { n > 0 }
    ensures { f: (Int) -> Int -> f(100) == 100 / n }
    return { x: Int -> requires { n > 0 }; x / n }
}
fun useDivider(): Int {
    ensures { r: Int -> r == 25 }
    val f = divider(4)
    return f(100)
}
/** What a function value gets has passed its init check, so 200 cannot overflow. */
data class Discount(val rule: (Percent) -> Percent, val times: Int)

fun applyTwice(d: Discount, p: Percent): Int {
    ensures { r: Int -> r in 0..200 }
    return d.rule(p).value + d.rule(d.rule(p)).value
}
fun build(limit: Percent): Discount {
    ensures { d: Discount -> d.times == 3 && d.rule(Percent(0)).value == 0 }
    return Discount({ p -> if (p.value > limit.value) limit else p }, 3)
}
fun optional(x: Int, f: ((Int) -> Int)?): Int {
    ensures { r: Int -> if (f == null) r == x else r == f(x) }
    return f?.invoke(x) ?: x
}
fun optionalCheck(x: Int, f: ((Int) -> Int)?): Int = if (f != null) f(x) else 0
fun later(): () -> Int = { 7 }
fun compute(): Int {
    ensures { r: Int -> r == 7 }
    return later()()
}
fun pairwise(a: Int, b: Int, less: (Int, Int) -> Boolean): Int {
    ensures { r: Int -> if (less(a, b)) r == a else r == b }
    return if (less(a, b)) a else b
}
fun minimum(a: Int, b: Int): Int {
    ensures { r: Int -> r <= a && r <= b && (r == a || r == b) }
    return pairwise(a, b) { x, y -> x <= y }
}
fun contract(x: Int): Int {
    ensures { r: Int -> r in 0..100 }
    val clamp = { n: Int -> ensures { r: Int -> r in 0..100 }; if (n < 0) 0 else if (n > 100) 100 else n }
    return clamp(clamp(x))
}
fun compose(f: (Int) -> Int, g: (Int) -> Int): (Int) -> Int {
    ensures { h: (Int) -> Int -> h(5) == f(g(5)) }
    return { f(g(it)) }
}
class Meter(val id: Int, var count: Int, var onTick: (Int) -> Int)
@Exclusive fun Meter.tick(): Int {
    requires { count < 1000 }
    ensures { r: Int -> count == old(count) + 1 && r == onTick(count) }
    count++
    return onTick(count)
}
fun meter(k: Int): Meter {
    ensures { m: Meter -> m.count == 0 && m.onTick(4) == 0 }
    return Meter(k, 0) { 0 }
}
/** `id` never changes, so a function value can use it. */
@Borrow fun Meter.named(): () -> Int {
    ensures { f: () -> Int -> f() == id }
    return { id }
}
@Exclusive fun Meter.replace(n: Int) {
    ensures { onTick(2) == n && count == old(count) }
    onTick = { n }
}
