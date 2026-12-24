package bank.app

import bank.core.*

fun main() {
    val a = Acc(1); val p = Pair(a, a); val c = Checked(1); c.n = -1
    println(used(a) + half(0) + harmless(a) + listOf(a).map(::harmless).sum())
}
