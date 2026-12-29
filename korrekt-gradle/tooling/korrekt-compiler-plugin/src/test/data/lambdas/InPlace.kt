package bank.core
import korrekt.*

data class Percent(val value: Int) { init { require(value in 0..100) { "bad $value" } } }

fun half(x: Int): Int { ensures { r: Int -> r == x / 2 }; return x / 2 }

fun viaLet(x: Int): Int {
    ensures { r: Int -> r == x / 2 - 3 }
    return half(x).let { it - 3 }
}
fun nested(x: Percent): Int {
    ensures { r: Int -> r == x.value * 2 + 1 }
    return x.let { p -> p.value.let { it * 2 }.let { it + 1 } }
}
fun safeCall(x: Percent?): Int {
    ensures { r: Int -> if (x == null) r == -1 else r == x.value }
    return x?.let { it.value } ?: -1
}
fun early(x: Int?): Int {
    ensures { r: Int -> r in 0..100 }
    val y = x?.let {
        if (it < 0) return@let 0
        if (it > 100) return 100
        it
    } ?: return 7
    return y
}
fun elvisInside(x: Int?): Int {
    ensures { r: Int -> r in 0..10 }
    return run {
        val y = x ?: return@run 0
        if (y !in 0..10) return@run 10
        y
    }
}
fun assigns(x: Int): Int {
    ensures { r: Int -> r == 30 }
    var n = 5
    return n + run { n = 10; n } + run { n += 5; n }
}
fun sum(n: Int): Int {
    requires { n in 0..1000 }
    ensures { r: Int -> r == n * 3 }
    var s = 0
    repeat(n) { i ->
        invariant { s == i * 3 }
        s += 3
    }
    return s
}
fun skipping(n: Int): Int {
    requires { n in 0..1000 }
    ensures { r: Int -> r in 0..n }
    var s = 0
    repeat(n) {
        invariant { s in 0..it }
        if (it % 3 == 0) return@repeat
        s++
    }
    return s
}
fun find(n: Int): Int? {
    ensures { r: Int? -> r == null || r * r > n && r in 0..99 }
    repeat(100) { if (it * it > n) return it }
    return null
}
fun taken(x: Int): Int? {
    ensures { r: Int? -> if (x > 3) r == x else r == null }
    return x.takeIf { it > 3 }
}
fun notTaken(x: Int): Int? {
    ensures { r: Int? -> if (x > 3) r == null else r == x }
    return x.takeUnless { it > 3 }
}
fun named(a: Int): Int {
    requires { a in 0..10 }
    ensures { r: Int -> r == 3 * a + 3 }
    var sum = 0
    val add = { n: Int -> sum += n }
    add(a); add(a + 1)
    add(a + 2)
    return sum
}
fun reference(a: Int): Int {
    ensures { r: Int -> r == a / 2 }
    return a.let(::half)
}
internal inline fun times(n: Int, body: (Int) -> Unit) {
    var i = 0
    while (i < n) {
        decreases { n - i }
        invariant { i >= 0 && (i <= n || i == 0) }
        body(i)
        i++
    }
}
fun useTimes(n: Int): Int {
    requires { n in 0..100 }
    ensures { r: Int -> r == 2 * n }
    var s = 0
    times(n) { k -> invariant { s == 2 * k }; s += 2 }
    return s
}
internal inline fun <T> choose(c: Boolean, a: () -> T, b: () -> T): T = if (c) a() else b()
fun chooses(c: Boolean, x: Int): Int {
    ensures { r: Int -> r == (if (c) x / 2 else 7) }
    return choose(c, { half(x) }, { 7 })
}
fun continues(n: Int): Int {
    requires { n in 0..100 }
    ensures { r: Int -> r in 0..n }
    var s = 0
    for (i in 0 until n) { invariant { s in 0..i }; if (i == 3) continue; s++ }
    return s
}

/** What a branch does must not get lost if another branch returns. */
fun branchesReturn(c: Boolean): Int {
    ensures { r: Int -> r == (if (c) 5 else 1) }
    var n = 0
    return 1.let { if (c) { n = 5 } else return@let 1; n }
}
fun lastBranch(x: Int): Int { ensures { r: Int -> r == (if (x > 1) 5 else 4) }; return x.let { return@let (if (it > 1) return@let 5 else 4) } }
fun whenReturns(x: Int): Int {
    ensures { r: Int -> r == (if (x > 9) 1 else if (x > 5) 12 else 2) }
    var n = 1
    return x.let {
        when { it > 9 -> return@let 1; it > 5 -> n = 11; else -> { } }
        n + 1
    }
}
fun outerReturn(x: Int): Int {
    ensures { r: Int -> r == (if (x > 5) 3 else if (x > 1) 7 else 8) }
    var n = 1
    val r = x.let outer@{ a -> val b = a.let { if (it > 5) { n = 3; return@outer 0 } else { n = 7 }; if (it > 1) 0 else 1 }; b }
    return n + r
}
