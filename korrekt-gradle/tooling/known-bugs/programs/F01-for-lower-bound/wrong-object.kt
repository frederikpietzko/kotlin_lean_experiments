package kb.f01
import korrekt.*

class Counter(var n: Int)

fun bump(@Exclusive c: Counter): Int {
    requires { c.n in 0..10 }
    ensures { r: Int -> r == 20 && c.n == old(c.n) + 1 }
    c.n = c.n + 1
    return 20
}

// FALSE on the JVM: the lower bound c.n is read first (0), then bump(c) gives 20. Twenty rounds: rounds(Counter(0)) is 20. The claim says 19.
fun rounds(@Exclusive c: Counter): Int {
    requires { c.n == 0 }
    ensures { r: Int -> r == 19 }
    var s = 0
    for (i in c.n until bump(@Exclusive c)) {
        invariant { s == i - 1 }
        s = s + 1
    }
    return s
}
