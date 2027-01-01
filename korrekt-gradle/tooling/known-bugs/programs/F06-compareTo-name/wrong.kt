package kb.f06
import korrekt.*

fun compareTo(a: Int, b: Int): Int { return 0 }

// FALSE on the JVM: this compareTo is always 0, so less(1, 2) is false, and 1 < 2 is true.
fun less(x: Int, y: Int): Boolean {
    ensures { r: Boolean -> r == (x < y) }
    return compareTo(x, y) < 0
}
