package bank.core

import korrekt.*

/** Three failures: on entry, in the round, behind the loop. */
fun threeFail(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 7 }
    var i = 0
    var s = 1
    while (i < n) {
        invariant { i >= 5 }
        decreases { n - i }
        s = s * 2
        i = i + 1
    }
    return s
}

/** The measure, an invariant at the end of the round and one at a `continue`. */
fun roundFails(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    var i = 0
    var s = 0
    while (i < n) {
        invariant { 0 <= i && s <= 10 }
        decreases { n - s }
        i = i + 1
        if (i == 7) { s = 50; continue }
        s = s + 1
    }
    return s
}

/** Two loops, each with a failure, and one behind both. */
fun twoLoopsFail(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 2 * n + 1 }
    var s = 0
    for (i in 0 until n) {
        invariant { s == i + 1 }
        s = s + 1
    }
    for (i in 0 until n) {
        invariant { s == n + i + 1 }
        s = s + 1
    }
    return s
}

/** A loop in a loop, each with an invariant that the round does not keep. */
fun nestedFail(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    var s = 0
    for (i in 0 until n) {
        invariant { s == 0 }
        for (j in 0 until 3) {
            invariant { s <= 1 }
            s = s + 1
        }
    }
    return s
}

/** A measure with branches is its last branch. */
fun wrongKind(n: Int, b: Boolean): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        // Here stood `requires { i > 1000 }` and `ensures { r: Int -> r == 7 }`: clauses of another kind, which said nothing. The
        // translator refuses them now (e_clauses.kt). These two lines keep the places of the failed checks of this file.
        decreases { if (b) 0 else n - i }
        i = i + 1
    }
    return i
}

/** An invariant with an `if` in it, and a second one. */
fun clauseForms(n: Int, up: Boolean): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> if (up) r == n else r == -n }
    var i = 0
    var s = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && s == (if (up) i else -i) }
        invariant { !up || s >= 0 }
        decreases { n - i }
        if (up) s = s + 1 else s = s - 1
        i = i + 1
    }
    return s
}
