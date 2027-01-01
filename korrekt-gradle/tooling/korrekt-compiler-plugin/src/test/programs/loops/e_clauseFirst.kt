package bank.core

import korrekt.*

// Clauses that the Viper translator refuses (e_clauses.kt), in functions that the Lean translator refuses for something else. The
// message of a function is the one that both backends have. Only the last function differs: its contract is refused here as well.

/** No measure: the loop is refused for that, not for its `ensures`. */
fun noMeasure(a: Int): Int {
    var i = 0
    while (i < 3) {
        ensures { r: Int -> r == 77 }
        i = i + 1
    }
    return i
}

/** Two measures of a `while` loop count as none: the Lean translator's message, at the loop. */
fun twoMeasuresInWhile(a: Int): Int {
    var i = 0
    while (i < 3) {
        invariant { 0 <= i && i <= 3 }
        decreases { 3 - i }
        decreases { 5 }
        i = i + 1
    }
    return i
}

/** The same for a recursive function. */
fun twoMeasuresInRecursive(a: Int): Int {
    requires { a >= 0 }
    decreases { a }
    decreases { a + 1 }
    return if (a == 0) 0 else twoMeasuresInRecursive(a - 1)
}

/** A clause behind a statement. */
fun clauseLate(a: Int): Int {
    var i = 0
    while (i < 3) {
        ensures { r: Int -> r == 77 }
        decreases { 3 - i }
        i = i + 1
        invariant { 0 <= i && i <= 3 }
    }
    return i
}

/** An invariant that cannot be read. */
fun invariantUnread(a: Int): Int {
    var i = 0
    while (i < 3) {
        requires { a > 0 }
        invariant { i++ >= 0 }
        decreases { 3 - i }
        i = i + 1
    }
    return i
}

/** The code is refused by both backends, and the contract by this one: two messages here, one in the Lean backend. */
fun invariantAndCode(a: Int): Int {
    invariant { a > 0 }
    return a shl 1
}
