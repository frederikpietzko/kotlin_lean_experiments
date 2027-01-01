package bank.core

import korrekt.*

/** With `break` nothing but the invariant is known behind the loop: no exit fact. */
fun findStop(n: Int, stop: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> 0 <= r && r <= n }
    ensures { r: Int -> r == n || r == stop }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i == stop) break
        i = i + 1
    }
    return i
}

/** What the second claim of findStop needs, written into the invariant. */
fun findStopOk(n: Int, stop: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> 0 <= r && r <= n }
    var i = 0
    var hit = false
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i == stop) { hit = true; break }
        i = i + 1
    }
    return i
}

/** The invariant has to hold at a `break`. */
fun breakAfterChange(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i }
        decreases { n - i }
        if (i == 7) { i = -1; break }
        i = i + 1
    }
    return i
}

/** `while (true)` with `break`: the condition of the `if` is not known behind the loop. */
fun breakOnly(n: Int): Int {
    requires { n >= 0 && n <= 100 }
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

/** `continue`: the measure and the invariant are checked there too. */
fun skipFive(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> 0 <= r && r <= n }
    var i = 0
    var s = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && 0 <= s && s <= i }
        decreases { n - i }
        i = i + 1
        if (i == 5) continue
        s = s + 1
    }
    return s
}

/** The way of the `continue` breaks the invariant. */
fun continueBreaks(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    var i = 0
    var s = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && 0 <= s && s <= i }
        decreases { n - i }
        i = i + 1
        if (i == 5) { s = i + 1; continue }
        s = s + 1
    }
    return s
}

/** A `continue` in front of the step: no progress on that way. */
fun continueSpins(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i == 5) continue
        i = i + 1
    }
    return i
}

/** `return` inside the loop: the promises of the function are checked there, the invariant is not. */
fun firstAbove(n: Int, limit: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == -1 || r > limit }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i > limit) return i
        i = i + 1
    }
    return -1
}

/** The value of the `return` in the loop is wrong. */
fun firstAboveWrong(n: Int, limit: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == -1 || r > limit }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i >= limit) return i
        i = i + 1
    }
    return -1
}

/** The invariant is broken in front of the `return`, which nobody has to mind. */
fun returnBreaksInvariant(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == -5 || r == n }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i == 3) { i = -5; return i }
        i = i + 1
    }
    return i
}
