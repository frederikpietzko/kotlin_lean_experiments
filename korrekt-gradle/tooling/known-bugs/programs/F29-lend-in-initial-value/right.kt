package kb.f29
import korrekt.*

class Counter(var n: Int)

fun bump(@Exclusive c: Counter): Int {
    requires { c.n in -1000..1000 }
    ensures { r: Int -> c.n == old(c.n) + 1 && r == 7 }
    c.n = c.n + 1
    return 7
}

class Wrap(c: Counter) { val got: Int = bump(@Exclusive c); var d: Counter = c }
class Checked(c: Counter) { val got: Int = bump(@Exclusive c); var d: Counter = c; init { require(d.n == 5) } }

// TRUE on the JVM: kept() is 6, and checked() is 1 because the counter starts at 4.
fun kept(): Int {
    ensures { r: Int -> r == 6 }
    val w = Wrap(Counter(5))
    return w.d.n
}

fun checked(): Int {
    ensures { r: Int -> r == 1 }
    val w = Checked(Counter(4))
    return 1
}
