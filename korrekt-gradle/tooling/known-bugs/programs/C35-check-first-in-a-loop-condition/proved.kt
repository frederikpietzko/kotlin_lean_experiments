package kb.c35
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// TRUE on the JVM, and proved today: count(3) is 3. The same object made in the body of the loop.
fun count(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var j = 0
    while (j < n) { decreases { n - j }; invariant { j >= 0 && j <= n }; val l = Lim(j); j = l.v + 1 }
    return j
}
