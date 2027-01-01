package bank.core
import korrekt.*

/** control_inRewritten.kt without its loop. JVM: 0. */
fun inRewritten(): Int {
    ensures { r: Int -> r == 0 }
    var x = 5
    val t = x--
    return if (t in 0..x) 1 else 0
}

/** The false claim of control_inOrder.kt for the same code. */
fun inRewrittenBad(): Int {
    ensures { r: Int -> r == 1 }
    var x = 5
    val t = x--
    return if (t in 0..x) 1 else 0
}

fun inUntil(a: Int, b: Int): Boolean {
    ensures { r: Boolean -> r == (a >= 0 && a < b) }
    return a in 0 until b
}

fun inUntilBad(a: Int, b: Int): Boolean {
    ensures { r: Boolean -> r == (a >= 0 && a <= b) }
    return a in 0 until b
}

fun notIn(a: Long, b: Long): Boolean {
    ensures { r: Boolean -> r == (a < b || a > b + 1L) }
    requires { b < 100L }
    return a !in b..b + 1L
}

fun notInBad(a: Long, b: Long): Boolean {
    ensures { r: Boolean -> r == (a < b || a > b) }
    requires { b < 100L }
    return a !in b..b + 1L
}

/** A range test in a clause, in both polarities. */
fun clauseIn(a: Int): Int {
    requires { a in 1..9 }
    ensures { r: Int -> r in 2 until 11 }
    ensures { r: Int -> r !in 11..20 }
    return a + 1
}

fun clauseInBad(a: Int): Int {
    requires { a in 1..9 }
    ensures { r: Int -> r in 2 until 10 }
    ensures { r: Int -> r !in 10..20 }
    return a + 1
}
