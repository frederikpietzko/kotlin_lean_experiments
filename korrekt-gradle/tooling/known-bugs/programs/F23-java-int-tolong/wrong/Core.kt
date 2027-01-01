package kb.f23
import korrekt.*
import kotlin as K

// FALSE on the JVM: K.Int.toLong of the Java class of this program returns 0. five() is 0.
fun five(): Long {
    ensures { r: Long -> r == 5L }
    return K.Int.toLong(5)
}
