package kb.noerror.nested
import korrekt.*

fun call(f: (Int) -> Int, x: Int): Int = f(x)

// TRUE on the JVM: single(7) is 7. One function value: proved today.
fun single(k: Int): Int {
    ensures { r: Int -> r == k }
    val g = { x: Int -> k }
    return call(g, 0)
}
