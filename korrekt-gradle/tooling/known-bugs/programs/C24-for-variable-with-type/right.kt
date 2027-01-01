package kb.c24
import korrekt.*

// TRUE on the JVM, and proved today: the same kind of variable, only counted with. count(5) is 5.
fun count(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i: Int? in 0 until n) {
        invariant { s == i }
        s = s + 1
    }
    return s
}
