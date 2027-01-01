package kb.c35
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// FALSE on the JVM: count(3) is 3, and the claim says 4. The program of program.kt with a false claim.
// The Lean backend ends with an internal error today; after a fix this claim has to be unproved.
fun count(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n + 1 }
    var j = 0
    while (Lim(j).v < n) { decreases { n - j }; invariant { j >= 0 && j <= n }; j = j + 1 }
    return j
}
