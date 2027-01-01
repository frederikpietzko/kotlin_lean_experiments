package kb.lent
import korrekt.*

class Counter(var n: Int)

fun peek(@Exclusive c: Counter): Int { ensures { r: Int -> r == c.n && c.n == old(c.n) }; return c.n }

fun sum(@Exclusive c: Counter): Int {
    requires { c.n >= 0 && c.n <= 100 }
    ensures { r: Int -> c.n == old(c.n) }
    var s = 0
    for (i in 0 until 3) {
        invariant { 0 <= s && s <= 100 * i && c.n == old(c.n) }
        s = s + peek(@Exclusive c)
    }
    return s
}
