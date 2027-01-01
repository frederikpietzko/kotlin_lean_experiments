package kb.c34
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// The name of a `var` of a class with an init check has a quote in it, and a loop stands behind it.
// TRUE on the JVM: zero(3) is 0.
// The Lean backend ends with an internal error (unexpected identifier).
fun zero(n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 }
    var `a"b` = Lim(1)
    `a"b` = Lim(2)
    var k = 0
    for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
    return k
}
