package kb.c19
import korrekt.*

class Counter(var n: Int)

fun bump(@Exclusive c: Counter): Int {
    requires { c.n in -1000..1000 }
    ensures { r: Int -> c.n == old(c.n) + 1 && r == c.n }
    c.n = c.n + 1
    return c.n
}

// The condition of the loop changes the object, and the loop has a measure. On the JVM upTo() is 5.
// The Lean backend ends with an internal error (Invalid field `toInt`).
fun upTo(): Int {
    ensures { r: Int -> r == 5 }
    val c = Counter(1)
    var i = 0
    while (bump(@Exclusive c) < 5) { decreases { 5 - c.n }; i = i + 1 }
    return c.n
}
