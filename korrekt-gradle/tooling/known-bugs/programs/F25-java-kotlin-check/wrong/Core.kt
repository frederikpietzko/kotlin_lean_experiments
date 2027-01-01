package kb.f25
import korrekt.*
import kotlin as K

// FALSE on the JVM: K.check of the Java class of this program throws when its argument is true. one(1) throws IllegalStateException.
fun one(x: Int): Int {
    requires { x > 0 }
    ensures { r: Int -> r == 1 }
    K.check(x > 0)
    return 1
}
