@file:OptIn(kotlin.contracts.ExperimentalContracts::class)
package kb.f48
import korrekt.*
import kotlin.contracts.contract

data class Box(val n: Int)

// The contract is true here, so the code behind `isNull(x)` never runs for an x that is not null.
fun isNull(x: Int?): Boolean {
    contract { returns(true) implies (x == null) }
    return x == null
}
fun same(a: Int): Int { return a }

// TRUE on the JVM: asArgument(3) is 0.
fun asArgument(x: Int?): Int {
    requires { x != null }
    ensures { r: Int -> r == 0 }
    if (isNull(x)) return same(x!!)
    return 0
}

// TRUE on the JVM: orSeven(3) is 0.
fun orSeven(x: Int?): Int {
    requires { x != null }
    ensures { r: Int -> r == 0 }
    if (isNull(x)) { val y: Int = x ?: return 7; return y }
    return 0
}

// TRUE on the JVM: plain(3) is 3 and plain(null) is 7. No contract: the usual `!!` and `?:`.
fun plain(x: Int?): Int {
    ensures { r: Int -> r == (if (x == null) 7 else x) }
    val y: Int = x ?: return 7
    return same(y)
}
