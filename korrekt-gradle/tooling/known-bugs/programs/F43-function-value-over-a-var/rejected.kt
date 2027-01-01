package kb.f43
import korrekt.*

class Box(val v: Int, var w: Int)

fun call(g: (Int) -> Int, x: Int): Int = g(x)

// TRUE on the JVM: stale() is 7. The code of wrong.kt with the true claim. It is rejected today.
fun stale(): Int {
    ensures { r: Int -> r == 7 }
    var c = Box(1, 0)
    val g = { y: Int -> c.v }
    c = Box(7, 0)
    return call(g, 0)
}
