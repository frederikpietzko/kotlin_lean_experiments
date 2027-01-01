@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f37
import korrekt.*
import kotlin.contracts.contract

// A property that is read through the cast of the compiler, in a clause. On the JVM each clause throws ClassCastException for
// Square(1) where it is evaluated. These are found today: where a property is read through the cast, the cast is a check.
sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val s: Int) : Shape
data class Holder(val c: Circle)
fun same(a: Int): Int { return a }
fun isCircle(s: Shape): Boolean {
    contract { returns(true) implies (s is Circle) }
    return true
}

fun readWrong(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) s.r == s.r else false }; return 0 }
fun readNamedWrong(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) { val c: Circle = s; c.r == c.r } else false }; return 0 }
fun readBuiltWrong(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) Holder(s).c.r == Holder(s).c.r else false }; return 0 }
fun readAsArgumentWrong(s: Shape): Int { ensures { r: Int -> isCircle(s) && same(s.r) == same(s.r) }; return 0 }
