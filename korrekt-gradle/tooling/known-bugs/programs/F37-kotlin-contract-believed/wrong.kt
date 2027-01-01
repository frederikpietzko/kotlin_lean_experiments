@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f37
import korrekt.*
import kotlin.contracts.contract

sealed class Shape
data class Circle(val r: Int) : Shape()
data class Square(val side: Int) : Shape()
data class Holder(val c: Circle)

// The contract is not true, and the Kotlin compiler believes it: behind `isCircle(s)` it takes s for a Circle and writes a cast.
fun isCircle(s: Shape): Boolean {
    contract { returns(true) implies (s is Circle) }
    return true
}

// FALSE on the JVM: hold(Square(1)) throws ClassCastException, where s becomes the argument of Holder.
fun hold(s: Shape): Int {
    ensures { r: Int -> r == 1 }
    if (isCircle(s)) { val h = Holder(s); return 1 }
    return 1
}
