package kb.f09
import korrekt.*
import kotlin as K

// FALSE on the JVM: K is the object `kotlin` of Other.kt, whose run never calls its argument. viaRun(5) is 42.
fun viaRun(x: Int): Int {
    ensures { r: Int -> r == x }
    return K.run { x }
}
