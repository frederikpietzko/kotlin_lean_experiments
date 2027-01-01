package bank.core

import korrekt.*

// The clauses that are read where they stand, so that e_clauses.kt refuses no more than it should: one measure of a function without
// recursion, one measure of a `for` loop, the clauses in the lambda of `repeat`, and the clauses of a lambda that runs in a loop,
// which are the loop's. Each with a variant in which the clause is wrong: a clause that is read is checked.

/** One measure, no recursion: nothing asks for it. */
fun oneMeasure(a: Int): Int {
    decreases { a }
    return a
}

/** The measure of a `for` loop, in place of the generated one. */
fun forMeasure(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in 0 until n) {
        invariant { s == i }
        decreases { n - i }
        s = s + 1
    }
    return s
}

/** It does not get smaller. */
fun forMeasureWrong(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in 0 until n) {
        invariant { s == i }
        decreases { n + i }
        s = s + 1
    }
    return s
}

/** The invariant and the measure of a `repeat` stand in its lambda. */
fun repeatClauses(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 2 * n }
    var s = 0
    repeat(n) {
        invariant { s == 2 * it }
        decreases { n - it }
        s = s + 2
    }
    return s
}

fun repeatClausesWrong(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 2 * n }
    var s = 0
    repeat(n) {
        invariant { s == 3 * it }
        decreases { n - it }
        s = s + 2
    }
    return s
}

/** A lambda that runs in a loop gives the loop its invariant, with the argument in place of the parameter. */
fun lambdaInvariant(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var i = 0
    while (i < n) {
        decreases { n - i }
        val step = { x: Int -> invariant { 0 <= x && x <= n }; x + 1 }
        i = step(i)
    }
    return i
}

/** The invariant does not hold after the last round. */
fun lambdaInvariantWrong(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var i = 0
    while (i < n) {
        decreases { n - i }
        val step = { x: Int -> invariant { 0 <= x && x < n }; x + 1 }
        i = step(i)
    }
    return i
}

/** And its measure. */
fun lambdaMeasure(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        val step = { x: Int -> decreases { n - x }; x + 1 }
        i = step(i)
    }
    return i
}

fun lambdaMeasureWrong(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == n }
    var i = 0
    while (i < n) {
        invariant { 0 <= i && i <= n }
        val step = { x: Int -> decreases { n + x }; x + 1 }
        i = step(i)
    }
    return i
}
