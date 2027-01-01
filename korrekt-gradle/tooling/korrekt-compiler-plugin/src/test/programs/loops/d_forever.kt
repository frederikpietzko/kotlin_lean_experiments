package bank.core

import korrekt.*

// The Lean backend has no answer for this file: its model of a function that ends with a loop does not check (an internal error).

/** `while (true)` that only a `return` leaves: nothing is behind the loop. */
fun forever(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == n }
    var i = 0
    while (true) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i == n) return i
        i = i + 1
    }
}

fun foreverWrong(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> r == n + 1 }
    var i = 0
    while (true) {
        invariant { 0 <= i && i <= n }
        decreases { n - i }
        if (i == n) return i
        i = i + 1
    }
}
