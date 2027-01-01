package bank.core
import korrekt.*
import kotlin as K

// `kotlin` here is the class of kotlin.java, not Kotlin's library, and what it calls `repeat` and `until` is not what Kotlin calls so.
// On the JVM: viaRepeat(n) is 0, viaUntil(n) and viaRangeUntil(n) are n + 1. Each of the three claims is false.
// viaRepeat was proved by this backend before it asked where a name is declared, and the Lean backend proves it.

fun viaRepeat(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    K.repeat<(Int) -> Unit>(n) { invariant { s == it }; s = s + 1 }
    return s
}

fun viaUntil(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in K.ranges.until(0, n)) { invariant { s == i }; s = s + 1 }
    return s
}

fun viaRangeUntil(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in K.Int.rangeUntil(0, n)) { invariant { s == i }; s = s + 1 }
    return s
}
