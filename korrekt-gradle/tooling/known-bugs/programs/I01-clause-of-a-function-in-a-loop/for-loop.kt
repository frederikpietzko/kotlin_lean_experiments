package kb.i01
import korrekt.*

// count(0) is 0 on the JVM. The same two clauses in a `for` loop.
fun count(a: Int): Int {
    var s = 0
    for (i in 0 until 3) {
        requires { a > 100 }
        ensures { r: Int -> r == 77 }
        invariant { s == 0 }
    }
    return s
}
