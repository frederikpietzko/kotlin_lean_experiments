package kb.f22
import korrekt.*

// TRUE on the JVM: same(1, 2) is false, same(2, 2) is true.
fun same(a: Int, b: Int): Boolean {
    ensures { r: Boolean -> r == (a == b) }
    return a == b
}
