package kb.f43
import korrekt.*

class Box(val v: Int, var w: Int)

fun call(g: (Int) -> Int, x: Int): Int = g(x)

// TRUE on the JVM: viaVal() is 1. `d` names for good the object that `c` named where `d` was written.
fun viaVal(): Int {
    ensures { r: Int -> r == 1 }
    var c = Box(1, 0)
    val d = c
    val g = { y: Int -> d.v }
    c = Box(7, 0)
    return call(g, 0) + c.w
}

// TRUE on the JVM: copied(3) is 1. The value is read into a `val` before the lambda is written.
fun copied(): Int {
    ensures { r: Int -> r == 1 }
    var c = Box(1, 0)
    val v = c.v
    val g = { y: Int -> v }
    c = Box(7, 0)
    return call(g, 0) + c.w
}

// TRUE on the JVM: viaParameter(Box(5, 0)) is 5. A parameter cannot be assigned.
fun viaParameter(@Borrow p: Box): Int {
    ensures { r: Int -> r == p.v }
    val g = { y: Int -> p.v }
    return call(g, 0)
}
