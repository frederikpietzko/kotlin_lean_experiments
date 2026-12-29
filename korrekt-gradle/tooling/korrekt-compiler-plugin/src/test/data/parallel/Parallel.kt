package bank.core

import korrekt.*

// Two threads in the core. The proofs treat the halves like code that runs one after the other.

class Counter(val id: Int, var count: Int)
@Exclusive fun Counter.add(n: Int) {
    requires { n in 0..1000 && count in 0..1000 }
    ensures { count == old(count) + n }
    count += n
}
fun fresh(id: Int): Counter { ensures { c: Counter -> c.id == id && c.count == 0 }; return Counter(id, 0) }
class Pair2(val left: Counter, val right: Counter, var extra: Int)
class Tree(var value: Int, var left: Tree?, var right: Tree?)

fun work(x: Int): Int { ensures { r: Int -> r == x / 2 }; return x / 2 }

fun results(x: Int, y: Int): Int {
    requires { x in 0..100 && y in 0..100 }
    ensures { r: Int -> r == x / 2 + y / 2 }
    return parallel({ work(x) }, { work(y) }) { a, b -> a + b }
}
@Exclusive fun Pair2.both() {
    requires { left.count in 0..1000 && right.count in 0..1000 }
    ensures { left.count == old(left.count) + 1 && right.count == old(right.count) + 2 && extra == old(extra) }
    parallel({ left.add(1) }, { right.add(2) })
}
fun two(@Exclusive a: Counter, @Exclusive b: Counter) {
    requires { a.count in 0..1000 && b.count in 0..1000 }
    ensures { a.count == old(a.count) + 5 && b.count == old(b.count) + a.id % 7 + 7 }
    parallel({ a.add(5) }, { b.add(a.id % 7 + 7) }) // `id` never changes, so both can read it
}
/** Variables from around the call, as long as only one half uses them. */
fun variables(n: Int): Int {
    requires { n in 0..100 }
    ensures { r: Int -> r == 2 * n + 3 }
    var a = 0; var b = 0; val c = n + 1
    parallel({ a = c; if (n > 50) a++ else a++ }, { b = c; repeat(3) { i -> invariant { b == c + i }; b++ }; b -= 3 })
    return a + b
}
fun reads(@Borrow a: Counter): Int {
    requires { a.count in 0..100 }
    ensures { r: Int -> r == a.count * 2 }
    return parallel({ a.count }, { a.count }) { x, y -> x + y }
}
fun create(): Pair2 {
    ensures { p: Pair2 -> p.left.id == 1 && p.right.id == 2 && p.left.count == 3 }
    return parallel({ val c = fresh(1); c.add(3); c }, { fresh(2) }) { a, b -> Pair2(a, b, 0) }
}
/** Two halves of a tree have nothing in common. */
@Exclusive fun Tree.increment(depth: Int) {
    decreases { depth }
    if (depth <= 0) return
    if (value < 1000) value++
    val l = left; val r = right
    left = null; right = null
    parallel({ if (l != null) l.increment(depth - 1) }, { if (r != null) r.increment(depth - 1) })
    left = l; right = r
}
fun nested(@Exclusive a: Counter, @Exclusive b: Counter, @Exclusive c: Counter) {
    requires { a.count in 0..9 && b.count in 0..9 && c.count in 0..9 }
    ensures { a.count + b.count + c.count == old(a.count + b.count + c.count) + 6 }
    parallel({ parallel({ a.add(1) }, { b.add(2) }) }, { c.add(3) })
}
fun borrowed(@Exclusive p: Pair2) {
    requires { p.left.count in 0..9 && p.right.count in 0..9 }
    ensures { p.right.count == old(p.right.count) + 1 }
    @Exclusive val r = p.right
    parallel({ r.add(1) }, { p.left.add(1); p.extra = 3 })
}
internal fun withFunctions(x: Int, f: @Portable (Int) -> Int, g: @Portable (Int) -> Int): Int {
    ensures { r: Int -> r == (if (f(x) > g(x)) f(x) else g(x)) }
    return parallel({ f(x) }, { g(x) }) { a, b -> if (a > b) a else b }
}
