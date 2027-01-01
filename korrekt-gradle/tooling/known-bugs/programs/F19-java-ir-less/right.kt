package kb.f19
import korrekt.*

// TRUE on the JVM: the comparison of Kotlin itself. viaLess(5) is 0.
fun viaLess(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 0 }
    return if (n.toLong() < 0) 1 else 0
}
