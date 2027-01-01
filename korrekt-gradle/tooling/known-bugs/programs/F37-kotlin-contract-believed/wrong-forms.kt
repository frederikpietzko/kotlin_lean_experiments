@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f37
import korrekt.*
import kotlin.contracts.contract

sealed class Shape
data class Circle(val r: Int) : Shape()
data class Square(val side: Int) : Shape()
data class Maybe(val c: Circle?)

fun isCircle(s: Shape): Boolean {
    contract { returns(true) implies (s is Circle) }
    return true
}

fun isCircleOrNull(s: Shape?): Boolean {
    contract { returns(true) implies (s is Circle?) }
    return true
}

// FALSE on the JVM: assign(Square(1)) throws ClassCastException at the assignment.
fun assign(s: Shape): Int {
    ensures { r: Int -> r == 1 }
    var c = Circle(1)
    if (isCircle(s)) c = s
    return 1
}

// FALSE on the JVM: maybe(Square(1)) throws ClassCastException.
fun maybe(s: Shape?): Int {
    ensures { r: Int -> r == 1 }
    if (isCircleOrNull(s)) { val m = Maybe(s); return 1 }
    return 1
}
