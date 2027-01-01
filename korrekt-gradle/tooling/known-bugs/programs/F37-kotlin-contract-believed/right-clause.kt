@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f37
import korrekt.*
import kotlin.contracts.contract

// The same clauses behind a contract that is true, and behind a test in the clause itself. TRUE on the JVM for both shapes.
sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val s: Int) : Shape
fun two(c: Circle): Int { return 2 }
fun isCircle(s: Shape): Boolean {
    contract { returns(true) implies (s is Circle) }
    return s is Circle
}

fun behindContract(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) two(s) == r else r == 2 }; return 2 }
fun behindTest(s: Shape): Int { ensures { r: Int -> if (s is Circle) two(s) == r else r == 2 }; return 2 }
fun inAnd(s: Shape): Int { ensures { r: Int -> !(s is Circle && two(s) != r) }; return 2 }
