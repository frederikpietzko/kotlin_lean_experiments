package kb.c35
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// The condition of a `while` loop creates an object of a class with an init check.
// TRUE on the JVM: count(3) is 3, count(0) is 0.
// The Lean backend ends with an internal error (Function expected).
fun count(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var j = 0
    while (Lim(j).v < n) { decreases { n - j }; invariant { j >= 0 && j <= n }; j = j + 1 }
    return j
}
