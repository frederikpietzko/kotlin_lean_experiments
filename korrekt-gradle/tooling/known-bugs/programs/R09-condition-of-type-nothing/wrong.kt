package kb.r09
import korrekt.*

// FALSE on the JVM: whileNever(-1) throws IllegalStateException.
fun whileNever(x: Int): Int {
    ensures { r: Int -> r == x }
    if (x < 0) { var i = 0; while (error("no")) { decreases { 10 - i }; i = i + 1 } }
    return x
}
