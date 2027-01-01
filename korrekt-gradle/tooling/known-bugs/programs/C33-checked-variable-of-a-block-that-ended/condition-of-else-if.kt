package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// The `var` lives in the condition of the second branch of an `if` that is a statement.
// TRUE on the JVM: zero(true, 3) and zero(false, 3) are 0.
// The Lean backend ends with an internal error (Unknown identifier `m`).
fun zero(c: Boolean, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 }
    var k = 0
    if (c) { k = 0 } else if (run { var m = Lim(1); m = Lim(2); m.v } > 0) { k = 0 }
    for (i in 0 until n) { invariant { k == 0 }; k = k + 0 }
    return k
}
