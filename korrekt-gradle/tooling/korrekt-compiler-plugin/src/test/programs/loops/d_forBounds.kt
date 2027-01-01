package bank.core

import korrekt.*

// A bound that reads a variable and changes it. On the JVM `x + (x++)` is n + n: 2 * n rounds (jvm/j_forBound.kt, boundReads).
// The Lean backend reads x behind the `x++` and counts 2 * n + 1 rounds: it rejects the first function and proves the second.

/** JVM: `x + (x++)` is n + n. */
fun forBoundReads(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 2 * n }
    var x = n
    var s = 0
    for (i in 0 until x + (x++)) {
        invariant { s == i }
        s = s + 1
    }
    return s
}

fun forBoundReadsWrong(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 2 * n + 1 }
    var x = n
    var s = 0
    for (i in 0 until x + (x++)) {
        invariant { s == i }
        s = s + 1
    }
    return s
}
