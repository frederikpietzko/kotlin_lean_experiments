package kb.f22
import korrekt.*
import kotlin.internal.ir as X

// FALSE on the JVM: X.EQEQ of the Java class of this program is always true. same(1, 2) is true.
fun same(a: Int, b: Int): Boolean {
    ensures { r: Boolean -> r == (a == b) }
    return X.EQEQ(a, b)
}
