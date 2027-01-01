package kb.f29
import korrekt.*

class Counter(var n: Int)

fun bump(@Exclusive c: Counter): Int {
    requires { c.n in -1000..1000 }
    ensures { r: Int -> c.n == old(c.n) + 1 && r == 7 }
    c.n = c.n + 1
    return 7
}
fun peek(@Borrow c: Counter): Int { ensures { r: Int -> r == c.n }; return c.n }

// TRUE on the JVM, and proved today: initial values that only read the object, and one that lends a new object. These have to
// stay proved.
class Seen(c: Counter) { val seen: Int = peek(@Borrow c); var d: Counter = c }
class Fresh(k: Int) { val got: Int = bump(Counter(k)); var z: Int = k }

fun seen(): Int {
    ensures { r: Int -> r == 10 }
    val w = Seen(Counter(5))
    return w.seen + w.d.n
}

fun fresh(): Int {
    ensures { r: Int -> r == 12 }
    val w = Fresh(5)
    return w.got + w.z
}
