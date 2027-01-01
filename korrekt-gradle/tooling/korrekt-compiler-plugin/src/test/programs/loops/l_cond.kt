package bank.core

import korrekt.*

fun half(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> 2 * r <= x && x <= 2 * r + 1 }
    return x / 2
}

/** The condition has a check of its own (the overflow of i + 1), which is made in every round with what the invariant says. */
fun condCheck(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == n }
    var i = 0
    while (i + 1 <= n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 1
    }
    return i
}

/** The check of the condition fails: nothing bounds i from above. */
fun condCheckFails(n: Int): Int {
    var i = 0
    while (i + 1 <= n) {
        invariant { 0 <= i }
        decreases { n - i }
        i = i + 1
    }
    return i
}

/** A call in the condition: its `requires` is checked in every round, and its `ensures` is known in the body. */
fun condCall(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r >= 0 && r <= n }
    var i = 0
    while (half(n) > i) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 1
    }
    return i
}

/** The `requires` of the call in the condition fails. */
fun condCallFails(n: Int): Int {
    requires { n <= 1000 }
    var i = 0
    while (half(n) > i) {
        invariant { 0 <= i }
        decreases { n - i }
        i = i + 1
    }
    return i
}

/** The condition assigns (only when i < n). JVM: the result is n. */
fun condAssignFalse(n: Int): Int {
    requires { n in 1..10 }
    ensures { r: Int -> r == 0 }
    var i = 0
    while (i < n && i++ >= 0) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i > 100) break
    }
    return i
}

fun condAssignTrue(n: Int): Int {
    requires { n in 1..10 }
    ensures { r: Int -> 0 <= r && r <= n }
    var i = 0
    while (i < n && i++ >= 0) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i > 100) break
    }
    return i
}

/** The condition counts i up to n + 1: the invariant has to hold with the value that the condition leaves, and a round that starts with 11 leaves 12. Rejected. */
fun condCounts(n: Int): Int {
    requires { n in 1..10 }
    ensures { r: Int -> r in 0..11 }
    var i = 0
    while (i++ < n) {
        invariant { i in 0..11 }
        decreases { 20 - i }
        if (i > 100) break
    }
    return i
}

/** The same with `i in 0..n`, which is false where the condition ends the loop: it leaves n + 1 (JVM: condCountsOk(1) is 2). Rejected. */
fun condCountsOk(n: Int): Int {
    requires { n in 1..10 }
    ensures { r: Int -> r in 0..11 }
    var i = 0
    while (i++ < n) {
        invariant { i in 0..n }
        decreases { 20 - i }
        if (i > 100) break
    }
    return i
}

/** A jump in the condition: nothing can be said about how the loop ends, and that is the claim `false` at its exit. */
fun condJump(n: Int, stop: Int): Int {
    requires { n >= 0 && n <= 1000 }
    var i = 0
    while (if (i == stop) return 7 else i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 1
    }
    return i
}

/** `&&` in the condition, nothing changes: the exit fact has both ways. */
fun condAnd(n: Int, m: Int): Int {
    requires { n >= 0 && n <= 1000 && m >= 0 && m <= 1000 }
    ensures { r: Int -> r == n || r == m }
    var i = 0
    while (i < n && i < m) {
        invariant { 0 <= i && i <= n && i <= m }
        decreases { n - i }
        i = i + 1
    }
    return i
}
