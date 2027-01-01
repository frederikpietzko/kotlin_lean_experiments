package kb.f09
import korrekt.*
import kotlin as K

// FALSE on the JVM: limit() is 100.
fun limit(): Int {
    ensures { r: Int -> r == 2147483647 }
    return K.Int.Companion.MAX_VALUE
}
