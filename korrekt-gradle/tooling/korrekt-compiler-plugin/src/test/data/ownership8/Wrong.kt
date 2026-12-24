package bank.core

import korrekt.*

// Accepted by the ownership check, but the contracts are wrong.

class Box(var n: Int, val id: Int) { init { require(n >= 0) } }
class Node(val value: Int, var next: Node?)

fun addsTwo(@Exclusive a: Box) {
    requires { a.n in 0..5 }
    ensures { a.n == old(a.n) + 1 }
    a.n += 2
}
fun breaksInvariant(@Exclusive a: Box) { a.n = -1 }
fun swapped(@Exclusive a: Box, @Exclusive b: Box) {
    ensures { a.n == old(b.n) && b.n == old(a.n) }
    a.n = b.n
    b.n = a.n
}
fun forgets(@Exclusive n: Node) {
    ensures { n.next != null || old(n.next == null) }
    n.next = null
}
fun returnsOld(@Exclusive a: Box): Int {
    ensures { r: Int -> r == a.n }
    val n = a.n
    if (n < 100) a.n = n + 1
    return n
}
