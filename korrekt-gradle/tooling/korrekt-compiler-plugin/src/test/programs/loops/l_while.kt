package bank.core

import korrekt.*

/** A counter up to n: the exit fact and the invariant together say where it ends. */
fun countTo(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == n }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 1
    }
    return i
}

/** The same with a claim that is false after the first round: the loop must forget i. */
fun countToZero(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == 0 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 1
    }
    return i
}

/** A sum: two variables, and an invariant that ties them. */
fun sumTo(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 2 * n }
    var i = 0
    var s = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && s == 2 * i }
        decreases { n - i }
        s = s + 2
        i = i + 1
    }
    return s
}

/** A variable that the loop does not assign keeps what is known about it. */
fun keepsUnassigned(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == 5 }
    var k = 5
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 1
    }
    return k
}

/** The loop assigns k the value that it has: still forgotten, only the invariant is known. */
fun forgetsAssigned(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == 5 }
    var k = 5
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        k = 5
        i = i + 1
    }
    return k
}

/** The invariant does not hold on entry. */
fun wrongEntry(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    var i = -1
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 1
    }
    return i
}

/** The body does not keep the invariant. */
fun notKept(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 2
    }
    return i
}

/** No progress: the measure stays. */
fun spin(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        i = i + 0
    }
    return i
}

/** The overflow in the body is found with what the invariant says only. */
fun bodyOverflow(n: Int): Int {
    requires { n >= 0 }
    var i = 0
    var s = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        s = s + i
        i = i + 1
    }
    return s
}
