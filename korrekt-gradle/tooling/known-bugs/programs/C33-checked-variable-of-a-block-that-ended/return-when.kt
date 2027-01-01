package kb.c33
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// Three branches of a `when` that is the value of `return`: a `var` and a loop in each.
// TRUE on the JVM: viaWhen(0, 3) is 2, viaWhen(1, 3) is 3, viaWhen(2, 3) is 1.
// The Lean backend ends with an internal error (Unknown identifier `m`).
fun viaWhen(c: Int, n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r >= 0 && r <= 10 }
    return when (c) {
        0 -> { var m = Lim(1); for (i in 0 until n) { m = Lim(i) }; m.v }
        1 -> { var q = Lim(3); var k = 0; while (k < n) { decreases { n - k }; k = k + 1 }; q.v }
        else -> { var k = 0; for (i in 0 until n) { invariant { k == 0 || k == 1 }; k = 1 }; k }
    }
}
