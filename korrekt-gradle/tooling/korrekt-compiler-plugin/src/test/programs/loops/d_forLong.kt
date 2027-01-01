package bank.core

import korrekt.*

// A bound that is a Long: the Lean translator lets it pass and writes a model that does not check (an internal error);
// here it is the message about `for` loops.

fun longUpper(n: Long): Long {
    requires { n >= 0L && n <= 10L }
    var s = 0L
    for (i in 0 until n) { s = s + 1L }
    return s
}

fun longUpperLit(): Int {
    var s = 0
    for (i in 0 until 5L) { s = s + 1 }
    return s
}
