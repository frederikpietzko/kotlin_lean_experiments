package bank.core

import korrekt.*

/** A `while` loop where a value is asked for. */
fun whileAsValue(n: Int, c: Boolean): Int {
    requires { n >= 0 && n <= 10 }
    var s = 0
    val u: Unit = if (c) { while (s < n) { invariant { 0 <= s && s <= n }; decreases { n - s }; s = s + 1 } } else { }
    return s
}
