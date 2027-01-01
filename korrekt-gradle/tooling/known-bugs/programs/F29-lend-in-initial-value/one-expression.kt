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

// The same class, made in a function that is one expression. On the JVM make(5).d.n is 6.
// The Lean backend ends with an internal error (the claim `value of make` does not check).
fun make(k: Int): Wrap {
    requires { k in 0..100 }
    return Wrap(Counter(k))
}
