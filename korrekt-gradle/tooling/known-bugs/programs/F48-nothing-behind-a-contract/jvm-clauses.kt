@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f48
import kotlin.contracts.contract

// No program for korrekt: the clauses of wrong-clause.kt as functions, to see on the JVM that they have no value.
fun lie(x: Int?): Boolean {
    contract { returns(true) implies (x == null) }
    return true
}
fun same(a: Int): Int { return a }
data class Box(val n: Int)
fun lieBox(a: Box?): Boolean {
    contract { returns(true) implies (a == null) }
    return true
}

fun inIf(x: Int?, r: Int): Boolean = if (lie(x)) same(x!!) == r else false
fun inAnd(x: Int?, r: Int): Boolean = lie(x) && same(x!!) == r
fun inOr(x: Int?, r: Int): Boolean = !lie(x) || same(x!!) == r
fun built(x: Int?, r: Int): Boolean = if (lie(x)) Box(x!!).n == r else false
fun negated(x: Int?, r: Int): Boolean = !(lie(x) && same(x!!) != r)
fun inLoop(x: Int?, i: Int): Boolean = i >= 0 && (if (lie(x)) same(x!!) >= i else false)
fun need(x: Int?): Boolean = lie(x) && same(x!!) >= 0
fun ofObject(a: Box?, r: Int): Boolean = if (lieBox(a)) a!!.n == r else false
fun asNumber(x: Int?, r: Int): Boolean = (if (lie(x)) same(x!!) else 0) == r
