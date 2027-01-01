package kb.f43
import korrekt.*

class Box(val v: Int, var w: Int)

fun call(g: (Int) -> Int, x: Int): Int = g(x)

// TRUE on the JVM: fixed(1) is 2 and fixed(0) is 1. `c` is a `var`, and it gets its last object before the lambda is written,
// so the lambda reads the same object whenever it runs. Proved today; a fix that refuses every `var` refuses this too.
fun fixed(k: Int): Int {
    ensures { r: Int -> r == (if (k > 0) 2 else 1) }
    var c = Box(1, 0)
    if (k > 0) c = Box(2, 0)
    val g = { y: Int -> c.v }
    return call(g, 0)
}
