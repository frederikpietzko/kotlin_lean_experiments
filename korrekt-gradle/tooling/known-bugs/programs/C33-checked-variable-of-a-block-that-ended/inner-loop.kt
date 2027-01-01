package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// A block with a `var` inside of a block with a `var`, and a loop inside of the outer block that changes the outer variable:
// the claim about the outer variable has to stay in the invariant of that loop, and the one about the inner variable must not be there.
// TRUE on the JVM: inner(true, 3) is 2, inner(true, 0) is 1, inner(false, 3) is 0.
// The Lean backend ends with an internal error (Unknown identifier `q`).
fun inner(c: Boolean, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r >= 0 && r <= 10 }
    val a = if (c) { var m = Lim(1); val b = if (n > 1) { var q = Lim(2); q = Lim(3); q.v } else 0; for (i in 0 until n) { m = Lim(i) }; m.v } else 0
    return a
}
