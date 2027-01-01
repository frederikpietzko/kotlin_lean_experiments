package kb.lent
import korrekt.*

class Counter(var n: Int)

/** Gets the object for changing, and changes nothing. */
fun peek(@Exclusive c: Counter): Int { ensures { r: Int -> r == c.n && c.n == old(c.n) }; return c.n }

// TRUE on the JVM: sum(Counter(4)) is 12, and c.n is still 4. Rejected, and rightly: the invariant does not say that c.n stays (see with-invariant.kt).
fun sum(@Exclusive c: Counter): Int {
    requires { c.n >= 0 && c.n <= 100 }
    ensures { r: Int -> c.n == old(c.n) }
    var s = 0
    for (i in 0 until 3) {
        invariant { 0 <= s && s <= 100 * i }
        s = s + peek(@Exclusive c)
    }
    return s
}
