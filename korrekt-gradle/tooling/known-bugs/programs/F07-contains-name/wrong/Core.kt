package kb.f07
import korrekt.*
import other.contains

// FALSE on the JVM: `x in 1..10` calls other.contains (an Int range and a Long value), which is always false. inside(5L) is false.
fun inside(x: Long): Boolean {
    ensures { r: Boolean -> r == (x >= 1L && x <= 10L) }
    return x in 1..10
}
