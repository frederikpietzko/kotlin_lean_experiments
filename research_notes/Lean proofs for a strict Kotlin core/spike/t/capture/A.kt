package bank.core
import korrekt.*

// FALSE claim: returns `b`, says the result is null. A parameter called `none` must not capture Lean's `none`.
fun pick(none: Int?, b: Int?): Int? {
    requires { b == none }
    ensures { r: Int? -> r == null }
    return b
}
