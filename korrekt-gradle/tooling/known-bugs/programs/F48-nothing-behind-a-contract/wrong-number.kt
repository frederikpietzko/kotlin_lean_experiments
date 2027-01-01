@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f48
import korrekt.*
import kotlin.contracts.contract

fun lie(x: Int?): Boolean {
    contract { returns(true) implies (x == null) }
    return true
}
fun same(a: Int): Int { return a }

// `x!!` of the type Nothing where a number is calculated, and as the value of a `val`.
// Every claim is FALSE on the JVM: each function throws KotlinNothingValueException for 3.
fun plusWrong(x: Int?): Int { requires { x != null && x < 100 }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) return x!! + 1; return 0 }
fun minusWrong(x: Int?): Int { requires { x != null && x > 0 }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) return -(x!!); return 0 }
fun asLongWrong(x: Int?): Long { requires { x != null }; ensures { r: Long -> r >= 0L || r < 0L }; if (lie(x)) return (x!!).toLong(); return 0L }
fun namedWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { val n = x!!; return 1 }; return 0 }
fun namedAndReadWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { val n = x!!; return same(n) }; return 0 }
