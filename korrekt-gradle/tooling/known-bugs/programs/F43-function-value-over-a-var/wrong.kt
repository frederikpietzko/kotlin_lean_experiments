package kb.f43
import korrekt.*

class Box(val v: Int, var w: Int)

fun call(g: (Int) -> Int, x: Int): Int = g(x)

// FALSE on the JVM: stale() is 7. A lambda holds the variable `c`, not the object that `c` names where the lambda is written,
// so `c.v` is read from the Box that `c` names when the lambda runs.
fun stale(): Int {
    ensures { r: Int -> r == 1 }
    var c = Box(1, 0)
    val g = { y: Int -> c.v }
    c = Box(7, 0)
    return call(g, 0)
}
