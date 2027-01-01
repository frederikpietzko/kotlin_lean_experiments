@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f48
import korrekt.*
import kotlin.contracts.contract

// `x ?: return 7` where the compiler takes x for null has the type Nothing: for the compiler it never has a value, and it writes
// a cast to Void where the value is used. Every claim is FALSE on the JVM: each function throws ClassCastException for 3 (for true).
fun lie(x: Int?): Boolean {
    contract { returns(true) implies (x == null) }
    return true
}
fun lieFlag(b: Boolean?): Boolean {
    contract { returns(true) implies (b == null) }
    return true
}
fun same(a: Int): Int { return a }
data class Box(val n: Int)

fun asValueWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { val y: Int = x ?: return 7; return y }; return 0 }
fun asArgumentWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { return same(x ?: return 7) }; return 0 }
fun thrownWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { val y: Int = x ?: error("no"); return y }; return 0 }
fun toNullableWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { val y: Int? = x ?: return 7; return y ?: 9 }; return 0 }
fun returnedWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { return (x ?: return 7) }; return 0 }
fun builtWrong(x: Int?): Int { requires { x != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lie(x)) { return Box(x ?: return 7).n }; return 0 }
fun asConditionWrong(b: Boolean?): Int { requires { b != null }; ensures { r: Int -> r >= 0 || r < 0 }; if (lieFlag(b)) { if (b ?: return 7) return 1; return 2 }; return 0 }
