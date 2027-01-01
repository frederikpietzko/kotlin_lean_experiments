package bank.core

import korrekt.*

/** A Long counter and a Long sum. */
fun longSum(n: Long): Long {
    requires { n >= 0L && n <= 1000L }
    ensures { r: Long -> r == 2L * n }
    var i = 0L
    var s = 0L
    while (i < n) {
        invariant { 0L <= i && i <= n && s == 2L * i }
        decreases { n - i }
        s = s + 2L
        i = i + 1L
    }
    return s
}

/** `while (true)` with `break`: behind the loop only the invariant is known, not why the loop was left. */
fun untilBreak(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == n }
    var i = 0
    while (true) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i >= n) break
        i = i + 1
    }
    return i
}

fun untilBreakOk(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> 0 <= r && r <= n }
    var i = 0
    while (true) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i >= n) break
        i = i + 1
    }
    return i
}

/** A loop in a function without a result. */
fun noResult(n: Int) {
    requires { n >= 0 && n <= 10 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 1
    }
}

/** A variable of the body is new in every round, and a val too. */
fun bodyLocals(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 2 * n }
    var s = 0
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && s == 2 * i }
        decreases { n - i }
        var t = 1
        val u = t + 1
        t = t + u
        s = s + t - 1
        i = i + 1
    }
    return s
}

/** A measure that is negative at the end counts as zero there: it did not get smaller in the last round. */
fun measureToNegative(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i - 1 }
        i = i + 1
    }
    return i
}

/** A measure below zero never gets smaller. */
fun measureBelowZero(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { -i }
        i = i + 1
    }
    return i
}

/** A measure with a division. */
fun measureDivides(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { (2 * n - 2 * i) / 2 }
        i = i + 1
    }
    return i
}

/** A measure that does not get smaller in a round that changes nothing. */
fun measureStays(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i != 5) i = i + 1
    }
    return i
}

fun clampTo(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> r >= 0 && r <= 10 }
    return if (x > 10) 10 else x
}

/** A call in the body: its requires is checked in every round, and its ensures is known. */
fun callsInBody(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r >= 0 && r <= 1000 }
    var s = 0
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && s >= 0 && s <= 10 * i }
        decreases { n - i }
        s = s + clampTo(i)
        i = i + 1
    }
    return s
}

fun callFailsInBody(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    var s = 0
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && s >= 0 && s <= 10 * i }
        decreases { n - i }
        s = s + clampTo(i - 1)
        i = i + 1
    }
    return s
}

/** A caller knows the contract of a function with a loop, and nothing else about it. */
fun countUp(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 1
    }
    return i
}

fun usesLoop(n: Int): Int {
    requires { n >= 0 && n <= 50 }
    ensures { r: Int -> r == 2 * n }
    return countUp(n) + countUp(n)
}

fun countQuiet(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 1
    }
    return i
}

fun usesQuiet(n: Int): Int {
    requires { n >= 0 && n <= 50 }
    ensures { r: Int -> r == n }
    return countQuiet(n)
}

/** A loop without an invariant of its own. */
fun lastOf(n: Int): Int {
    requires { n >= 0 && n <= 3 }
    var s = 0
    for (i in 0 until n) { s = i }
    return s
}

fun usesLastOf(): Int {
    ensures { r: Int -> r == 1 }
    return lastOf(2)
}

/** The claim of a recursive function with a loop in it. */
fun sumDown(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r >= 0 && r <= 100 }
    decreases { n }
    if (n == 0) return 0
    var s = 0
    for (i in 0 until n) {
        invariant { 0 <= s && s <= i }
        s = s + 1
    }
    val rest = sumDown(n - 1)
    return if (s + rest > 100) 100 else s + rest
}
