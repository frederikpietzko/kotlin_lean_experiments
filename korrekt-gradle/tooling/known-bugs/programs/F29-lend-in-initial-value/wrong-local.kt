package kb.f29
import korrekt.*

class Counter(var n: Int)

fun bump(@Exclusive c: Counter): Int {
    requires { c.n in -1000..1000 }
    ensures { r: Int -> c.n == old(c.n) + 1 && r == 7 }
    c.n = c.n + 1
    return 7
}

// The object that is lent is a local of the initial value, and it is read behind the call.
class Fresh(k: Int) { val got: Int = Counter(k).let { c -> bump(@Exclusive c) + c.n }; var z: Int = k }

// FALSE on the JVM: bump returns 7 and leaves 6 in the new counter, so fresh() is 13. The claim says 12.
fun fresh(): Int {
    ensures { r: Int -> r == 12 }
    val w = Fresh(5)
    return w.got
}
