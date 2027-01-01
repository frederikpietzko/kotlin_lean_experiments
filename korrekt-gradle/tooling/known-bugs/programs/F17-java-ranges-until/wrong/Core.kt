package kb.f17
import korrekt.*
import other.iterator
import kotlin.ranges as R

// FALSE on the JVM: R is the Java class `kotlin.ranges` of this program. Its until returns the number n, and Other.kt says that a loop
// over a number n runs for 0, 1, ..., n. viaUntil(5) is 6.
fun viaUntil(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in R.until(0, n)) { invariant { s == i }; s = s + 1 }
    return s
}
