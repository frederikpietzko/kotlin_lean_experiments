package bank.core

import korrekt.*

/** `return` in a loop of a function without a result. */
fun noResultReturn(n: Int, k: Int) {
    requires { n >= 0 && n <= 10 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i == k) return
        i = i + 1
    }
}

/** A labelled loop that its own `break` leaves. */
fun ownLabel(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> 0 <= r && r <= n }
    var i = 0
    here@ while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i == 5) break@here
        i = i + 1
        if (i == 3) continue@here
    }
    return i
}

/** A loop in a branch of a `when` that is a statement. */
fun loopInWhen(n: Int, k: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 0 || r == n }
    var s = 0
    when (k) {
        1 -> for (i in 0 until n) { invariant { s == i }; s = s + 1 }
        2 -> { var j = 0; while (j < n) { invariant { 0 <= j && j <= n && s == j }; decreases { n - j }; s = s + 1; j = j + 1 } }
        else -> {}
    }
    return s
}

fun dbl(x: Int): Int {
    requires { x >= -1000 && x <= 1000 }
    ensures { r: Int -> r == 2 * x }
    return x + x
}

fun sign(x: Int): Int = if (x > 0) 1 else 0

/** Calls in an invariant: of a function with a contract and of one that is its code. */
fun invCalls(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == dbl(n) }
    var s = 0
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && s == dbl(i) && sign(i + 1) == 1 }
        decreases { n - i }
        s = s + 2
        i = i + 1
    }
    return s
}

/** The call in the invariant is outside of what the function asks for. */
fun invCallsOutside(n: Int): Int {
    requires { n >= 0 && n <= 5000 }
    var s = 0
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && s == dbl(i) }
        decreases { n - i }
        s = s + 2
        i = i + 1
    }
    return s
}

/** A measure that calls nothing but reads a variable of the loop and a parameter. */
fun twoCounters(n: Int, m: Int): Int {
    requires { n >= 0 && n <= 100 && m >= 0 && m <= 100 }
    ensures { r: Int -> r == 0 }
    var i = n
    var j = m
    while (i > 0 || j > 0) {
        invariant { 0 <= i && i <= n && 0 <= j && j <= m }
        decreases { i + j }
        if (i > 0) i = i - 1 else j = j - 1
    }
    return i + j
}
