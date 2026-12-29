package bank.core

import korrekt.*

// False claims about lambdas that run in place: each one ignores something that a lambda does.

class Counter(var n: Int)

/** Was once proved: the branch that does not return got lost. */
fun branchEffect(c: Boolean): Int {
    ensures { r: Int -> r == (if (c) 0 else 1) }
    var n = 0
    return 1.let { if (c) { n = 5 } else return@let 1; n }
}
fun whenEffect(x: Int): Int {
    ensures { r: Int -> r == (if (x > 9) 1 else 0) }
    var n = 0
    return x.let { when { it > 9 -> return@let 1; it > 5 -> n = 11 }; n }
}
fun afterReturn(x: Int): Int {
    ensures { r: Int -> r == 3 }
    var n = 0
    run { if (x > 1) return@run; n = 3 }
    return n
}
fun outer(x: Int): Int {
    ensures { r: Int -> r == 2 }
    var n = 0
    x.let outer@{ a -> a.let { if (it > 5) return@outer; n++ }; n++ }
    return n
}
fun changesObject(@Exclusive c: Counter) {
    ensures { c.n == old(c.n) }
    c.also { if (it.n < 10) it.n++ }
}
fun repeated(): Int { ensures { r: Int -> r == 1 }; var n = 0; repeat(2) { invariant { n == it }; n++ }; return n }
fun safeCall(x: Int?): Int { ensures { r: Int -> r == 0 }; var n = 0; x?.let { n = 1 }; return n }
internal inline fun twice(f: () -> Unit) { f(); f() }
fun once(): Int { ensures { r: Int -> r == 1 }; var n = 0; twice { n++ }; return n }
fun named(): Int { ensures { r: Int -> r == 1 }; var n = 0; val f = { n++; Unit }; f(); f(); return n }
/** Both halves of `parallel` count. */
fun halves(): Int { ensures { r: Int -> r == 1 }; var a = 0; var b = 0; parallel({ a++; Unit }, { b++; Unit }); return a + b }
fun combined(): Int { ensures { r: Int -> r == 1 }; return parallel({ 1 }, { 2 }) { x, y -> y - x + x } }
