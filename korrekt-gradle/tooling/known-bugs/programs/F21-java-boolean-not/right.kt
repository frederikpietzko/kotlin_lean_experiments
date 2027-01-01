package kb.f21
import korrekt.*

// TRUE on the JVM: flip(true) is false, flip(false) is true.
fun flip(b: Boolean): Boolean {
    ensures { r: Boolean -> r == !b }
    return b.not()
}
