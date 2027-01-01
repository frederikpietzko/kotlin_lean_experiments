package kb.c33
import korrekt.*

class Cnt(var n: Int) { init { require(n >= 0) } }

// A `val` of a class with a `var` and an init check: the same claim is kept for an object that can change.
// TRUE on the JVM: zero(true, 3) is 2, zero(false, 3) is 0.
// The Lean backend ends with an internal error (Unknown identifier `m`).
fun zero(c: Boolean, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 || r == 2 }
    return if (c) { val m = Cnt(1); m.n = 2; m.n } else { var k = 0; for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }; k }
}
