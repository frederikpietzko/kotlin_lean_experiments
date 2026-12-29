package bank.core

import korrekt.*

// Lambdas that run in place, and what they do to mutable objects around them.

class Acc(var n: Int) { init { require(n >= 0) } }
class Job(val id: Int, var tries: Int)
class Box(var item: Job?, var count: Int)

@Exclusive internal fun Acc.add(k: Int) {
    requires { k in 0..1000 && n <= 1_000_000 }
    ensures { n == old(n) + k }
    n += k
}
fun create(k: Int): Acc {
    requires { k in 0..1000 }
    ensures { r: Acc -> r.n == k + 1 }
    return Acc(1).apply { add(k) }
}
fun createAlso(k: Int): Acc {
    requires { k in 0..1000 }
    ensures { r: Acc -> r.n == k + 2 }
    val a = Acc(2).also { it.add(k) }
    return a
}
fun change(@Exclusive a: Acc) {
    ensures { a.n == 7 }
    a.run { n = 3; n += 4 }
}
fun inside(@Exclusive b: Box): Int {
    ensures { r: Int -> b.count == old(b.count) && if (old(b.item) == null) r == 0 else r == old(b.item)!!.id && b.item!!.tries == 1 }
    return b.item?.let { it.tries = 1; it.id } ?: 0
}
fun handOver(@Unique j: Job): Box {
    ensures { r: Box -> r.item!!.id == old(j.id) && r.count == 1 }
    return j.let { Box(it, 1) }
}
fun with(@Borrow b: Box): Int {
    ensures { r: Int -> if (b.count > 0) r == b.count else r == 0 }
    return with(b) { if (count > 0) count else 0 }
}
internal inline fun whileFull(@Exclusive b: Box, f: (Job) -> Unit) {
    val j = b.item
    b.item = null
    if (j != null) f(j)
}
fun moves(@Exclusive from: Box, @Exclusive to: Box) {
    ensures { from.item == null && if (old(from.item) == null) to.count == old(to.count) else to.item!!.id == old(from.item)!!.id }
    whileFull(@Exclusive from) { to.item = it }
}
fun total(@Borrow a: Acc, times: Int): Int {
    requires { times in 0..100 && a.n <= 1000 }
    ensures { r: Int -> r == a.n * times }
    var sum = 0
    repeat(times) { invariant { sum == a.n * it }; sum += a.n }
    return sum
}
fun counts(@Exclusive a: Acc, times: Int) {
    requires { times in 0..100 && a.n <= 1000 }
    ensures { a.n == old(a.n) + 2 * times }
    repeat(times) { i -> invariant { a.n == old(a.n) + 2 * i }; a.add(2) }
}
@Exclusive internal inline fun Acc.twice(f: (Acc) -> Unit) { f(this); f(this) }
@Exclusive fun Acc.four() {
    requires { n <= 1000 }
    ensures { n == old(n) + 4 }
    twice { it.add(2) }
}
