package kb.f15
import korrekt.*

// FALSE on the JVM: in `x + (x++)` the left x is read before the increment, so the bound is n + n. rounds(3) is 6, the claim says 7.
fun rounds(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 2 * n + 1 }
    var x = n
    var s = 0
    for (i in 0 until x + (x++)) {
        invariant { s == i }
        s = s + 1
    }
    return s
}
