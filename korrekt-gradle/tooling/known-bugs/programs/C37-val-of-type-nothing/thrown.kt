package kb.c37
import korrekt.*

// The same with `throw` as the value. TRUE on the JVM: thrown(3) is 3.
fun thrown(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> r == x }
    if (x < 0) { val n: Int = throw IllegalStateException("no") }
    return x
}

// FALSE on the JVM: thrownWrong(-1) throws IllegalStateException.
fun thrownWrong(x: Int): Int {
    ensures { r: Int -> r == x }
    if (x < 0) { val n: Int = throw IllegalStateException("no") }
    return x
}
