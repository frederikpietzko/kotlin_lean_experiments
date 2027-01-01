@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f48
import korrekt.*
import kotlin.contracts.contract

data class Box(val n: Int)

// The contracts are not true, and the Kotlin compiler believes them: behind `lie(x)` it takes x for null, and `x!!` has the type
// Nothing there. The compiled code checks that x is not null, and then throws KotlinNothingValueException.
fun lie(x: Int?): Boolean {
    contract { returns(true) implies (x == null) }
    return true
}
fun lieBox(a: Box?): Boolean {
    contract { returns(true) implies (a == null) }
    return true
}
fun same(a: Int): Int { return a }

// FALSE on the JVM: asArgument(3) throws KotlinNothingValueException.
fun asArgument(x: Int?): Int {
    requires { x != null }
    ensures { r: Int -> r >= 0 || r < 0 }
    if (lie(x)) return same(x!!)
    return 0
}

// FALSE on the JVM: toNullable(3) throws KotlinNothingValueException.
fun toNullable(x: Int?): Int {
    requires { x != null }
    ensures { r: Int -> r >= 0 || r < 0 }
    if (lie(x)) { val y: Int? = x!!; return 1 }
    return 0
}

// FALSE on the JVM: read(Box(3)) throws KotlinNothingValueException.
fun read(a: Box?): Int {
    requires { a != null }
    ensures { r: Int -> r >= 0 || r < 0 }
    if (lieBox(a)) return a!!.n
    return 0
}
