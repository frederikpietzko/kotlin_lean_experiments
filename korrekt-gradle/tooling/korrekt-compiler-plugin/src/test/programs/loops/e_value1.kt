package bank.core

import korrekt.*

/** A `for` loop where a value is asked for. */
fun forAsValue(n: Int, c: Boolean): Int {
    requires { n >= 0 && n <= 10 }
    var s = 0
    val u: Unit = if (c) { for (i in 0 until n) { invariant { s == i }; s = s + 1 } } else { }
    return s
}
