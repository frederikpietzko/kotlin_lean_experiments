package bank.core

import korrekt.*

/** A `for` loop with nothing in it, and one whose body is one statement. */
fun emptyBody(n: Int): Int {
    for (i in 0 until n) { }
    return 0
}

fun oneStatement(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    var s = 0
    for (i in 0 until n) s = s + 0
    return s
}

/** Bounds that are numbers: an empty range, and negative bounds. */
fun literalBounds(): Int {
    ensures { r: Int -> r == 5 }
    var s = 0
    for (i in 5 until 2) { invariant { s == 0 }; s = s + 100 }
    for (i in -3 until 2) { invariant { s == i + 3 }; s = s + 1 }
    for (i in 2 until -3) { invariant { s == 5 }; s = s + 100 }
    return s
}

fun literalBoundsWrong(): Int {
    ensures { r: Int -> r == 105 }
    var s = 0
    for (i in 5 until 2) { invariant { s == 0 }; s = s + 100 }
    for (i in -3 until 2) { invariant { s == i + 3 }; s = s + 1 }
    for (i in 2 until -3) { invariant { s == 5 }; s = s + 100 }
    return s
}

/** The counter of a range that ends at the largest Int: the step never leaves the type. */
fun toTheEnd(n: Int): Int {
    requires { n >= 2147483640 }
    ensures { r: Int -> r == 2147483647 - n }
    var s = 0
    for (i in n until 2147483647) { invariant { s == i - n }; s = s + 1 }
    return s
}

/** The lower bound is the smallest Int, the upper one a parameter below it or equal: no round. */
fun fromTheStart(n: Int): Int {
    requires { n <= -2147483647 }
    ensures { r: Int -> r == n + 2147483647 + 1 }
    var s = 0
    for (i in -2147483648 until n) { invariant { s == i + 2147483647 + 1 }; s = s + 1 }
    return s
}
