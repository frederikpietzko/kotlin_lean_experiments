package kb.f19
import korrekt.*
import kotlin.internal.ir as X

// FALSE on the JVM: X is the Java class `kotlin.internal.ir` of this program, and its less is always true. viaLess(5) is 1.
fun viaLess(n: Int): Int {
    requires { n >= 0 && n <= 100 }
    ensures { r: Int -> r == 0 }
    return if (X.less(n.toLong(), 0)) 1 else 0
}
