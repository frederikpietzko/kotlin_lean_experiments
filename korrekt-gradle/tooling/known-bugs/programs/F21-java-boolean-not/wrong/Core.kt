package kb.f21
import korrekt.*
import kotlin as K

// FALSE on the JVM: K.Boolean.not of the Java class of this program returns its argument. flip(true) is true.
fun flip(b: Boolean): Boolean {
    ensures { r: Boolean -> r == !b }
    return K.Boolean.not(b)
}
