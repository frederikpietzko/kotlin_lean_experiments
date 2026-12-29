package bank.core

import korrekt.*

// Found later, when the code is translated.

fun outer(n: Int): Int {
    var i = 0
    all@ while (i < n) { decreases { n - i }; i++; for (k in 0 until 3) { if (k == i) break@all } } // ! leaving an outer loop
    return i
}
fun outerFromLambda(n: Int): Int {
    for (i in 0 until 5) repeat(3) { if (it == n) continue } // ! leaving an outer loop
    return 1
}
fun unknown(n: Int): Int = n.coerceAtLeast(3) // ! call to kotlin.ranges.coerceAtLeast
fun list(n: Int): Int = listOf(n).map { it + 1 }.first() // ! call to kotlin.collections.first
