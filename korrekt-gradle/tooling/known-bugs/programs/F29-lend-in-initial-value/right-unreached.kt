package kb.f29
import korrekt.*

class Counter(var n: Int)

fun bump(@Exclusive c: Counter): Int {
    requires { c.n in -1000..1000 }
    ensures { r: Int -> c.n == old(c.n) + 1 && r == 7 }
    c.n = c.n + 1
    return 7
}

// No class with an initial value at all: a call that lends an object, in code behind a `return` that no run reaches.
// TRUE on the JVM, and proved today: dead(Counter(9)) is 1 and the counter is as it was.
// It is here because the refusal that was tried for this entry refuses it too ("this code cannot be reached").
fun dead(@Exclusive c: Counter): Int {
    ensures { r: Int -> r == 1 && c.n == old(c.n) }
    if (c.n > 5) { return 1; bump(c) }
    return 1
}
