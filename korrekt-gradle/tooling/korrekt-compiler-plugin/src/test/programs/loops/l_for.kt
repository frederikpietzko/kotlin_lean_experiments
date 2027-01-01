package bank.core

import korrekt.*

/** The counter runs from 0 to n: behind the loop i == max(0, n) is known, which the invariant turns into the sum. */
fun forSum(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 3 * n }
    var s = 0
    for (i in 0 until n) {
        invariant { s == 3 * i }
        s = s + 3
    }
    return s
}

/** The same, wrong by one. */
fun forSumWrong(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 3 * n + 3 }
    var s = 0
    for (i in 0 until n) {
        invariant { s == 3 * i }
        s = s + 3
    }
    return s
}

/** An empty range: the loop does nothing, and the counter ends at the larger bound. */
fun forEmpty(a: Int, b: Int): Int {
    requires { a >= 0 && a <= 100 && b >= 0 && b <= 100 }
    ensures { r: Int -> if (a <= b) r == b - a else r == 0 }
    var s = 0
    for (i in a until b) {
        invariant { s == i - a }
        s = s + 1
    }
    return s
}

/** `..<` is `until`. */
fun forOpen(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in 0..<n) {
        invariant { s == i }
        s = s + 1
    }
    return s
}

/** The bound is computed once: the body changes the variable that it was read from. */
fun forBoundOnce(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var m = n
    var s = 0
    for (i in 0 until m) {
        invariant { s == i }
        m = 0
        s = s + 1
    }
    return s
}

/** `continue`: the counter goes on before the checks. */
fun forContinue(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> 0 <= r && r <= n }
    var s = 0
    for (i in 0 until n) {
        invariant { 0 <= s && s <= i }
        if (i == 3) continue
        s = s + 1
    }
    return s
}

/** The way of the `continue` breaks the invariant. */
fun forContinueWrong(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    var s = 0
    for (i in 0 until n) {
        invariant { 0 <= s && s <= i }
        if (i == 3) { s = 100; continue }
        s = s + 1
    }
    return s
}

/** With `break` only the invariant and the bounds of the counter are known behind the loop. */
fun forBreak(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in 0 until n) {
        invariant { s == i }
        if (i == 50) break
        s = s + 1
    }
    return s
}

fun forBreakOk(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> 0 <= r && r <= n }
    var s = 0
    for (i in 0 until n) {
        invariant { s == i }
        if (i == 50) break
        s = s + 1
    }
    return s
}

/** `return` inside a `for` loop. */
fun forReturn(n: Int, k: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == -1 || r == k }
    for (i in 0 until n) {
        if (i == k) return i
    }
    return -1
}

fun forReturnWrong(n: Int, k: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == -1 || r == k }
    for (i in 0 until n) {
        if (i == k) return i + 1
    }
    return -1
}

/** A measure of the user's own in a `for` loop, which does not get smaller. */
fun forOwnMeasure(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    var s = 0
    for (i in 0 until n) {
        invariant { s == i }
        decreases { n + i }
        s = s + 1
    }
    return s
}

/** `repeat(n)` is a counting loop. */
fun repeated(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 2 * n }
    var s = 0
    repeat(n) {
        invariant { s == 2 * it }
        s = s + 2
    }
    return s
}

fun repeatedWrong(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var s = 0
    repeat(n) {
        invariant { s == 2 * it }
        s = s + 2
    }
    return s
}

/** A negative count: no round. */
fun repeatedNever(n: Int): Int {
    requires { n < 0 }
    ensures { r: Int -> r == 0 }
    var s = 0
    repeat(n) { s = s + 1 }
    return s
}
