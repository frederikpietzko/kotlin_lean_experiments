package kb.c20
import korrekt.*

class Counter(var n: Int)

fun inc(@Exclusive c: Counter): Int {
    requires { c.n < 1000 }
    ensures { r: Int -> r == c.n && c.n == old(c.n) + 1 }
    c.n = c.n + 1
    return c.n
}

// TRUE on the JVM: a function that is one expression, a call that changes its argument. next(Counter(4)) is 5.
fun next(@Unique c: Counter): Int { requires { c.n < 1000 }; return inc(@Exclusive c) }
