package kb.f15
import korrekt.*

// TRUE on the JVM: the same loop with what it really does. rounds(0), rounds(3), rounds(10) are 0, 6, 20.
fun rounds(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == 2 * n }
    var x = n
    var s = 0
    for (i in 0 until x + (x++)) {
        invariant { s == i }
        s = s + 1
    }
    return s
}
