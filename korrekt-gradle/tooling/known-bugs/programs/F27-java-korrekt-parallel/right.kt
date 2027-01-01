package kb.f27
import korrekt.*

// TRUE on the JVM: the parallel of korrekt. both(5) is 6.
fun both(x: Int): Int {
    requires { x >= 0 && x < 100 }
    ensures { r: Int -> r == x + 1 }
    return parallel({ x }, { 1 }) { a: Int, b: Int -> a + b }
}
