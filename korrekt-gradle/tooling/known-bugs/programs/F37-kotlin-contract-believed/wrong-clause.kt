@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f37
import korrekt.*
import kotlin.contracts.contract

// A cast that the compiler writes in a clause because it believes a contract that is not true. The clause of every function whose
// name ends in Wrong throws ClassCastException on the JVM for Square(1), and so does the `requires` of need at the call in
// callerWrong: such a clause says nothing that holds, and it is proved.
sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val s: Int) : Shape
data class Holder(val c: Circle)
data class HolderOrNull(val c: Circle?)
fun two(c: Circle): Int { return 2 }
fun twoOrNull(c: Circle?): Int { return 2 }
fun isCircle(s: Shape): Boolean {
    contract { returns(true) implies (s is Circle) }
    return true
}
fun isCircleOrNull(s: Shape?): Boolean {
    contract { returns(true) implies (s is Circle?) }
    return true
}
fun isNull(s: Shape?): Boolean {
    contract { returns(true) implies (s == null) }
    return true
}

fun asArgumentWrong(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) two(s) == r else false }; return 2 }
fun inAndWrong(s: Shape): Int { ensures { r: Int -> isCircle(s) && two(s) == r }; return 2 }
fun negatedWrong(s: Shape): Int { ensures { r: Int -> !(isCircle(s) && two(s) != 2) }; return 0 }
fun builtWrong(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) Holder(s).c == s else false }; return 2 }
fun namedWrong(s: Shape): Int { ensures { r: Int -> if (isCircle(s)) { val c: Circle = s; two(c) == 2 } else false }; return 0 }
fun inLoopWrong(s: Shape): Int { var i = 0; while (i < 3) { invariant { i >= 0 && i <= 3 && (if (isCircle(s)) two(s) == 2 else false) }; decreases { 3 - i }; i = i + 1 }; return i }
fun need(s: Shape): Int { requires { if (isCircle(s)) two(s) == 2 else false }; return 2 }
fun callerWrong(): Int { ensures { r: Int -> r == 2 }; return need(Square(1)) }
fun takenForNullWrong(s: Shape?): Int { requires { s != null }; ensures { r: Int -> if (isNull(s)) twoOrNull(s) == 2 else false }; return 0 }
fun orNullWrong(s: Shape?): Int { requires { s != null }; ensures { r: Int -> if (isCircleOrNull(s)) twoOrNull(s) == 2 else false }; return 0 }
fun builtOrNullWrong(s: Shape?): Int { requires { s != null }; ensures { r: Int -> if (isCircleOrNull(s)) HolderOrNull(s) == HolderOrNull(s) else false }; return 0 }
