package bank.core

import korrekt.*

/** A loop in a branch of an `if` that is a value: it changes a variable of the function. */
fun loopInValueIf(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 2 * n + 1 }
    var s = 0
    val t = if (n > 0) {
        var i = 0
        while (i < n) {
            invariant { 0 <= i && i <= n && s == 2 * i }
            decreases { n - i }
            s = s + 2
            i = i + 1
        }
        1
    } else 1
    return s + t
}

/** The same with a claim that is wrong: the loop is forgotten, s is not 0. */
fun loopInValueIfWrong(n: Int): Int {
    requires { n >= 1 && n <= 10 }
    ensures { r: Int -> r == 1 }
    var s = 0
    val t = if (n > 0) {
        var i = 0
        while (i < n) {
            invariant { 0 <= i && i <= n }
            decreases { n - i }
            s = s + 2
            i = i + 1
        }
        1
    } else 1
    return s + t
}

/** A loop in a branch of a `when` that is a value, in an argument of a call. */
fun idOf(x: Int): Int = x

fun loopInArgument(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    val t = idOf(when {
        n > 5 -> { for (i in 0 until n) { invariant { s == i }; s = s + 1 }; s }
        else -> { repeat(n) { invariant { s == it }; s = s + 1 }; s }
    })
    return t
}

fun loopInArgumentWrong(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 0 }
    var s = 0
    val t = idOf(when {
        n > 5 -> { for (i in 0 until n) { invariant { s >= 0 }; s = 1 }; s }
        else -> 0
    })
    return t
}

/** A variable that is read in front of the loop and in the same statement behind it. */
fun readAround(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 5 + (5 + n) }
    var s = 5
    val t = s + (if (n >= 0) { var i = 0; while (i < n) { invariant { 0 <= i && i <= n && s == 5 + i }; decreases { n - i }; s = s + 1; i = i + 1 }; s } else 0)
    return t
}

fun readAroundWrong(n: Int): Int {
    requires { n >= 1 && n <= 10 }
    ensures { r: Int -> r == (5 + n) + (5 + n) }
    var s = 5
    val t = s + (if (n >= 0) { var i = 0; while (i < n) { invariant { 0 <= i && i <= n && s == 5 + i }; decreases { n - i }; s = s + 1; i = i + 1 }; s } else 0)
    return t
}

/** The last value of the counter. */
fun lateValue(n: Int): Int {
    requires { n >= 1 && n <= 10 }
    ensures { r: Int -> r == n - 1 }
    var last = -1
    for (i in 0 until n) {
        invariant { last == i - 1 }
        last = i
    }
    return last
}

/** A Boolean and a Long that the loop changes. */
fun otherTypes(n: Int): Long {
    requires { n >= 0 && n <= 10 }
    ensures { r: Long -> r == 3L * n }
    var seen = false
    var total = 0L
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && total == 3L * i && (seen == (i > 0)) }
        decreases { n - i }
        total = total + 3L
        seen = true
        i = i + 1
    }
    return if (seen || n == 0) total else -1L
}

fun otherTypesWrong(n: Int): Long {
    requires { n >= 0 && n <= 10 }
    ensures { r: Long -> r == 3L * n }
    var seen = false
    var total = 0L
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && total == 3L * i }
        decreases { n - i }
        total = total + 3L
        seen = true
        i = i + 1
    }
    return if (!seen) total else -1L
}
