package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// The `var` lives in a block whose value is compared with null, in front of a `return`.
// TRUE on the JVM: blockNull(true, 3) is 7, blockNull(false, 3) is 0.
// The Lean backend ends with an internal error (Unknown identifier `m`).
fun blockNull(c: Boolean, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 || r == 7 }
    if (run { var m = Lim(1); m = Lim(2); if (c) null else m.v } == null) return 7
    var k = 0
    for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
    return k
}
