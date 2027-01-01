package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// The block with the `var` is a branch of an `if` that is the value of `return`, and the loop is in the other branch.
// TRUE on the JVM: viaReturn(true, 3) is 2, viaReturn(false, 3) is 0.
// The Lean backend ends with an internal error (Unknown identifier `m`).
fun viaReturn(c: Boolean, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 || r == 2 }
    return if (c) { var m = Lim(1); m = Lim(2); m.v } else { var k = 0; for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }; k }
}
