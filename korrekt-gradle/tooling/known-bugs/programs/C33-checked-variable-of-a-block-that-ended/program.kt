package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// A `var` of a class with an init check that lives in a block with a value, and a loop behind that block.
// On the JVM zero(true, 3) is 0, and the claim is true.
// The Lean backend ends with an internal error (Unknown identifier `m`).
fun zero(c: Boolean, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 }
    val a = if (c) { var m = Lim(1); m = Lim(2); m.v } else 0
    var k = 0
    for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
    return k
}
