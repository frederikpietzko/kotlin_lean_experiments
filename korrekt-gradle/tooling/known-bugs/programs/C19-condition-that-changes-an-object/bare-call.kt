package kb.c19
import korrekt.*

class Counter(var n: Int)

/** Takes one away while there is one, and says whether it did. */
fun take(@Exclusive c: Counter): Boolean {
    requires { c.n >= 0 }
    ensures { r: Boolean -> r == (old(c.n) > 0) && (!r || c.n == old(c.n) - 1) && (r || c.n == old(c.n)) }
    if (c.n > 0) { c.n = c.n - 1; return true }
    return false
}

// TRUE on the JVM: drain(Counter(3)) is 3. The condition of the loop is the call itself, with nothing around it.
fun drain(@Exclusive c: Counter): Int {
    requires { c.n >= 0 && c.n <= 10 }
    ensures { r: Int -> r >= 0 && c.n >= 0 }
    var k = 0
    while (take(@Exclusive c)) {
        invariant { c.n >= 0 && k >= 0 && k + c.n <= 10 }
        decreases { c.n }
        k = k + 1
    }
    return k
}
