package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }
fun id(x: Int): Int = x

// The block with the `var` is a branch of an `if` that is an argument of a call.
// TRUE on the JVM: zero(true, 3) and zero(false, 3) are 0.
// The Lean backend ends with an internal error (Unknown identifier `m`).
fun zero(c: Boolean, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 }
    val a = id(if (c) { var m = Lim(1); m = Lim(2); m.v } else 0)
    var k = 0
    for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
    return k
}
