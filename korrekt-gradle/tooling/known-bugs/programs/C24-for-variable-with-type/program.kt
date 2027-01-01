package kb.c24
import korrekt.*

// TRUE on the JVM: the loop variable is declared as Int?, and is never null. count(5) is 0.
fun count(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 0 }
    var s = 0
    for (i: Int? in 0 until n) {
        invariant { s == 0 }
        if (i == null) s = s + 1
    }
    return s
}
