package kb.f24
import korrekt.*
import kotlin.internal.ir as X

// FALSE on the JVM: X.CHECK_NOT_NULL of the Java class of this program returns 0. sure(4) is 0.
fun sure(a: Int): Int {
    ensures { r: Int -> r == a }
    val x: Int? = a
    return X.CHECK_NOT_NULL(x)
}
