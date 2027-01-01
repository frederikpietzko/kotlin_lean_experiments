package kb.noerror.nested
import korrekt.*

fun call(f: (Int) -> Int, x: Int): Int = f(x)

// FALSE on the JVM: nested(7) is 7.
fun nested(k: Int): Int {
    ensures { r: Int -> r == k + 1 }
    val g = { x: Int -> call({ y: Int -> k }, x) }
    return call(g, 0)
}
