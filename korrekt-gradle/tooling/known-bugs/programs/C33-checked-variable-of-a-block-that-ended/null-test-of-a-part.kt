package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }
class Box(var v: Int?)

// The same behind a null test of a property of an object that can change.
// TRUE on the JVM: partNull(Box(null), 3) is 2, partNull(Box(1), 3) is 0.
// The Lean backend ends with an internal error (Unknown identifier `m`).
fun partNull(@Borrow b: Box, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 || r == 2 }
    if (b.v == null) { var m = Lim(1); m = Lim(2); return m.v }
    var k = 0
    for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
    return k
}
