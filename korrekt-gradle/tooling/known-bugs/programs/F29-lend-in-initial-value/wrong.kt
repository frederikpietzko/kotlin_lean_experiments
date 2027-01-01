package kb.f29
import korrekt.*

class Counter(var n: Int)

fun bump(@Exclusive c: Counter): Int {
    requires { c.n in -1000..1000 }
    ensures { r: Int -> c.n == old(c.n) + 1 && r == 7 }
    c.n = c.n + 1
    return 7
}

// The initial value of `got` counts the object up, before `d` keeps it.
class Wrap(c: Counter) { val got: Int = bump(@Exclusive c); var d: Counter = c }
class Checked(c: Counter) { val got: Int = bump(@Exclusive c); var d: Counter = c; init { require(d.n == 5) } }

// FALSE on the JVM: kept() is 6.
fun kept(): Int {
    ensures { r: Int -> r == 5 }
    val w = Wrap(Counter(5))
    return w.d.n
}

// FALSE on the JVM: d.n is 6 when the init block runs, and checked() throws IllegalArgumentException.
fun checked(): Int {
    ensures { r: Int -> r == 1 }
    val w = Checked(Counter(5))
    return 1
}
