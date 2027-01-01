package kb.f01
import korrekt.*

// FALSE on the JVM: Kotlin reads the lower bound first (x is 0), then evaluates the upper bound (x becomes 1, the bound is 10).
// The loop makes ten rounds and rounds() is 10. The claim says 9.
fun rounds(): Int {
    ensures { r: Int -> r == 9 }
    var x = 0
    var s = 0
    for (i in x until (x++) + 10) {
        invariant { s == i - 1 }
        s = s + 1
    }
    return s
}
