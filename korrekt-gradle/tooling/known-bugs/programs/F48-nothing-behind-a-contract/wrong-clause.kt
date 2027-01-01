@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f48
import korrekt.*
import kotlin.contracts.contract

// `x!!` of the type Nothing in a clause. The clause of every function whose name ends in Wrong throws KotlinNothingValueException
// on the JVM for 3 (for Box(3)), and so does the `requires` of need at the call in callerWrong: such a clause says nothing that
// holds, and it is proved.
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

fun inIfWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> if (lie(x)) same(x!!) == r else false }; return x!! }
fun inAndWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> lie(x) && same(x!!) == r }; return x!! }
fun inOrWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> !lie(x) || same(x!!) == r }; return x!! }
fun builtWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> if (lie(x)) Box(x!!).n == r else false }; return x!! }
fun negatedWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> !(lie(x) && same(x!!) != r) }; return x!! }
fun inLoopWrong(x: Int?): Int {
    requires { x != null && x >= 0 && x <= 10 }
    ensures { r: Int -> r == x }
    var i = 0
    while (i < x!!) { invariant { i >= 0 && (if (lie(x)) same(x!!) >= i else false) }; decreases { 10 - i }; i = i + 1 }
    return i
}
fun need(x: Int?): Int { requires { lie(x) && same(x!!) >= 0 }; ensures { r: Int -> r == 1 }; return 1 }
fun callerWrong(): Int { ensures { r: Int -> r == 1 }; return need(3) }
fun ofObjectWrong(a: Box?): Int { requires { a != null }; ensures { r: Int -> if (lieBox(a)) a!!.n == r else false }; return a!!.n }
fun asNumberWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> (if (lie(x)) same(x!!) else 0) == r }; return x!! }
