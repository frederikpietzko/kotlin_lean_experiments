package bank.core

import korrekt.*

// Clauses in a lambda that runs where it stands. The frontend refuses the ones that have no place there, for both backends, and
// before any function is translated: a file with one of these says nothing about its other functions. (A lambda that runs in a
// loop may start with `invariant` and `decreases`: they are the loop's, l_clauses.kt.)

/** The lambda of `repeat` is verified where it runs: the frontend refuses a contract of its own. */
fun requiresInRepeat(a: Int): Int {
    var s = 0
    repeat(3) {
        requires { a > 100 }
        invariant { s == 0 }
    }
    return s
}

/** A lambda that does not run in a loop has no loop for its invariant: the frontend's message. */
fun invariantInRun(a: Int): Int {
    return run { invariant { a > 100 }; a }
}
