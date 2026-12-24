package bank.core

import korrekt.*

class Node(val value: Int, var next: Node?)

fun length(@Borrow n: Node?): Int {
    decreases { n }
    ensures { r: Int -> r >= 0 }
    if (n == null) return 0
    val d = length(@Borrow n.next)
    return if (d == Int.MAX_VALUE) d else d + 1
}
class Stack {
    var top: Node? = null
    var size: Int = 0
    init { require(length(top) == size) }
}
fun forgetsToCount(@Exclusive s: Stack) { s.top = Node(1, s.top) }
fun losesTheRest(@Exclusive s: Stack) {
    if (s.size > 5) { s.top = null; s.size-- }
}
