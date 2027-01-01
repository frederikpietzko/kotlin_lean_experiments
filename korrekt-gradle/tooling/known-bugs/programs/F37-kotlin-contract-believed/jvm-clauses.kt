@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f37
import kotlin.contracts.contract

// No program for korrekt: the clauses of wrong-clause.kt as functions, to see on the JVM that they have no value.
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

fun asArgument(s: Shape, r: Int): Boolean = if (isCircle(s)) two(s) == r else false
fun inAnd(s: Shape, r: Int): Boolean = isCircle(s) && two(s) == r
fun negated(s: Shape): Boolean = !(isCircle(s) && two(s) != 2)
fun built(s: Shape): Boolean = if (isCircle(s)) Holder(s).c == s else false
fun named(s: Shape): Boolean = if (isCircle(s)) { val c: Circle = s; two(c) == 2 } else false
fun need(s: Shape): Boolean = if (isCircle(s)) two(s) == 2 else false
fun takenForNull(s: Shape?): Boolean = if (isNull(s)) twoOrNull(s) == 2 else false
fun orNull(s: Shape?): Boolean = if (isCircleOrNull(s)) twoOrNull(s) == 2 else false
fun builtOrNull(s: Shape?): Boolean = if (isCircleOrNull(s)) HolderOrNull(s) == HolderOrNull(s) else false
