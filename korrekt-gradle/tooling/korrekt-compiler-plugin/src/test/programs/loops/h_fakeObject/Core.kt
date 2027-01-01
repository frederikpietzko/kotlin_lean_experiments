package bank.core
import korrekt.*
import kotlin as K

// `kotlin` here is the object of Other.kt, not Kotlin's library, with the names that a loop trusts.
// On the JVM: viaRepeat(n) is 0, viaUntil(n) is n + 1. Both claims are false.
// (A member `rangeUntil` of an object `kotlin.Int` is left out: Kotlin's own compiler takes it for the one of Int, and the code that it
// writes for such a loop ends with a NoSuchMethodError on the JVM.)

fun viaRepeat(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    K.repeat(n) { invariant { s == it }; s = s + 1 }
    return s
}

fun viaUntil(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in K.ranges.until(0, n)) { invariant { s == i }; s = s + 1 }
    return s
}
