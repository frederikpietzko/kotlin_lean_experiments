package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// The block with the `var` ends in `return` and stands behind a null test of a parameter.
// TRUE on the JVM: orLoop(null, 3) is 2, orLoop(1, 3) is 0.
// The Lean backend ends with an internal error (Unknown identifier `m`).
fun orLoop(x: Int?, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 || r == 2 }
    if (x == null) { var m = Lim(1); m = Lim(2); return m.v }
    var k = 0
    for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
    return k
}
