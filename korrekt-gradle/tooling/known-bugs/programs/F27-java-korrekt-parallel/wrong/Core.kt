package kb.f27
import korrekt.*
import korrekt as Q

// FALSE on the JVM: Q.parallel of the Java class of this program runs none of its arguments and returns 42. both(5) is 42.
fun both(x: Int): Int {
    requires { x >= 0 && x < 100 }
    ensures { r: Int -> r == x + 1 }
    return Q.parallel({ x }, { 1 }) { a: Int, b: Int -> a + b }
}
