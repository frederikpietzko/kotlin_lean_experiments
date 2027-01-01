package kb.f01
import korrekt.*

// FALSE on the JVM: the lower bound is 1 (x becomes 1), the upper bound is 4 (x becomes 3). Three rounds: f() is 3 * 100 + 3 = 303.
// The claim says 103: one round, which is what a loop from 3 until 4 makes.
fun f(): Int {
    ensures { r: Int -> r == 103 }
    var x = 0
    var s = 0
    for (i in run { x = x + 1; x } until run { x = x + 2; x + 1 }) {
        invariant { s == i - 3 && x == 3 }
        s = s + 1
    }
    return s * 100 + x
}
