package bank.core

import korrekt.*

/** A loop in a loop: the loop outside forgets what the loop inside assigns. */
fun grid(n: Int, m: Int): Int {
    requires { n >= 0 && n <= 10 && m >= 0 && m <= 10 }
    ensures { r: Int -> 0 <= r && r <= 100 }
    var total = 0
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && 0 <= total && total <= 10 * i }
        decreases { n - i }
        var j = 0
        while (j < m) {
            invariant { 0 <= j && j <= m && 0 <= total && total <= 10 * i + j }
            decreases { m - j }
            total = total + 1
            j = j + 1
        }
        i = i + 1
    }
    return total
}

/** The same with a claim that is false after the first round of the loop inside: total is assigned only there. */
fun gridZero(n: Int, m: Int): Int {
    requires { n >= 0 && n <= 10 && m >= 0 && m <= 10 }
    ensures { r: Int -> r == 0 }
    var total = 0
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && 0 <= total && total <= 10 * i }
        decreases { n - i }
        var j = 0
        while (j < m) {
            invariant { 0 <= j && j <= m && 0 <= total && total <= 10 * i + j }
            decreases { m - j }
            total = total + 1
            j = j + 1
        }
        i = i + 1
    }
    return total
}

/** A variable that only the loop inside assigns, and an invariant of the loop outside about it that nothing keeps. */
fun nestedForgets(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    var k = 5
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        var j = 0
        while (j < 3) {
            invariant { 0 <= j && j <= 3 && k == 5 }
            decreases { 3 - j }
            k = 5
            j = j + 1
        }
        i = i + 1
    }
    return k
}

/** Two `for` loops, the exact product. */
fun product(n: Int, m: Int): Int {
    requires { n >= 0 && n <= 10 && m >= 0 && m <= 10 }
    ensures { r: Int -> r == n * m }
    var total = 0
    for (i in 0 until n) {
        invariant { total == i * m }
        for (j in 0 until m) {
            invariant { total == i * m + j }
            total = total + 1
        }
    }
    return total
}

/** `return` out of two loops. */
fun findPair(n: Int, k: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == -1 || r == k }
    for (i in 0 until n) {
        for (j in 0 until n) {
            if (i + j == k) return i + j
        }
    }
    return -1
}

fun findPairWrong(n: Int, k: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == -1 || r == k }
    for (i in 0 until n) {
        for (j in 0 until n) {
            if (i + j >= k) return i + j
        }
    }
    return -1
}

/** `break` and `continue` of the loop inside, in a loop: each belongs to its own loop. */
fun innerJumps(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> 0 <= r && r <= 30 }
    var c = 0
    for (i in 0 until n) {
        invariant { 0 <= c && c <= 3 * i }
        var j = 0
        while (j < 3) {
            invariant { 0 <= j && j <= 3 && 0 <= c && c <= 3 * i + j }
            decreases { 3 - j }
            j = j + 1
            if (j == 2) continue
            if (c > 20) break
            c = c + 1
        }
    }
    return c
}

/** Two loops one after the other: the second one starts from what the first one leaves. */
fun twoLoops(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 2 * n }
    var s = 0
    for (i in 0 until n) {
        invariant { s == i }
        s = s + 1
    }
    for (i in 0 until n) {
        invariant { s == n + i }
        s = s + 1
    }
    return s
}

/** A loop in a branch, and code behind the branch. */
fun loopInBranch(n: Int, up: Boolean): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> if (up) r == n else r == 0 }
    var s = 0
    if (up) {
        for (i in 0 until n) {
            invariant { s == i }
            s = s + 1
        }
    }
    return s
}
