@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f37
import korrekt.*
import kotlin.contracts.contract

sealed class Shape
data class Circle(val r: Int) : Shape()
data class Square(val side: Int) : Shape()

fun isCircle(s: Shape): Boolean {
    contract { returns(true) implies (s is Circle) }
    return true
}

// FALSE on the JVM: radius(Square(1)) throws ClassCastException.
// This one is found today: where a property is read behind a cast of the compiler, the cast is a check ("smart cast").
fun radius(s: Shape): Int {
    ensures { r: Int -> r >= 0 || r < 0 }
    if (isCircle(s)) return s.r
    return 1
}
