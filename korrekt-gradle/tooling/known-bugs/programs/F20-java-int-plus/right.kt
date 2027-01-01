package kb.f20
import korrekt.*

// TRUE on the JVM: the arithmetic of Kotlin. next(3) is 4, nextLong(3L) is 4.
fun next(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n + 1 }
    return n.plus(1)
}
fun nextLong(n: Long): Long {
    requires { n >= 0L && n <= 10L }
    ensures { r: Long -> r == n + 1L }
    return n + 1L
}
