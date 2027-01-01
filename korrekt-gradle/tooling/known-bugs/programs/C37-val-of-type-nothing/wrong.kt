package kb.c37
import korrekt.*

// FALSE on the JVM: declared(-1) throws IllegalStateException.
fun declared(x: Int): Int {
    ensures { r: Int -> r == x }
    if (x < 0) { val n: Nothing = error("no") }
    return x
}
