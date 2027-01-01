package kb.noerror.nested
import korrekt.*

fun call(f: (Int) -> Int, x: Int): Int = f(x)

// TRUE on the JVM: nested(7) is 7. A function value that makes a function value and calls it.
fun nested(k: Int): Int {
    ensures { r: Int -> r == k }
    val g = { x: Int -> call({ y: Int -> k }, x) }
    return call(g, 0)
}
