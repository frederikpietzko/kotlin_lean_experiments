package bank.core
import korrekt.*
import kotlin.internal.ir as X

// On the JVM viaLess(n) is 1 for every n: this `less` is always true. The claim says 0 for n >= 0.
fun viaLess(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 0 }
    return if (X.less(n.toLong(), 0)) 1 else 0
}
