package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// The block with the `var` stands behind `?:`.
// TRUE on the JVM: zero(null, 3) and zero(1, 3) are 0.
// The Lean backend ends with an internal error (Unknown identifier `m`).
fun zero(x: Int?, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 }
    val a = x ?: run { var m = Lim(1); m = Lim(2); m.v }
    var k = 0
    for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
    return k
}
