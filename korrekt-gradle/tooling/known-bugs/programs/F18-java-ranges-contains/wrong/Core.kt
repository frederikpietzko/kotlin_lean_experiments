package kb.f18
import korrekt.*
import kotlin.ranges as R

// FALSE on the JVM: R is the Java class `kotlin.ranges` of this program, and its contains is always true. inside(12) is 1.
fun inside(n: Int): Int {
    requires { n >= 10 && n <= 20 }
    ensures { r: Int -> r == 0 }
    return if (R.contains(R.until(0, 10), n)) 1 else 0
}
