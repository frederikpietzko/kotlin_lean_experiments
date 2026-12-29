package bank.core

import korrekt.*

// The left side of `&&` and `||` changes something. It was once translated twice, which proved wrong results.

class Counter { var n: Int = 0; internal set }
internal fun inc(@Exclusive c: Counter): Int {
    requires { c.n < 1000 }
    ensures { r: Int -> r == old(c.n) + 1 && c.n == r }
    c.n = c.n + 1
    return c.n
}
fun twice(): Int {
    ensures { r: Int -> r == 2 }
    val c = Counter()
    if (inc(@Exclusive c) > 0 && inc(@Exclusive c) > 1) return c.n
    return 3
}
/** Not true: it returns 2. */
fun wrong(): Int {
    ensures { r: Int -> r == 3 }
    val c = Counter()
    if (inc(@Exclusive c) > 0 && inc(@Exclusive c) > 1) return c.n
    return 3
}
fun either(): Int {
    ensures { r: Int -> r == 1 }
    val c = Counter()
    if (inc(@Exclusive c) > 0 || inc(@Exclusive c) > 1) return c.n
    return 3
}
class Started(var n: Int) { val first: Int = compute(3) }
fun compute(x: Int): Int { ensures { r: Int -> r == x / 2 }; return x / 2 }
/** Knows what the initial value of a property is. */
fun starts(): Int { ensures { r: Int -> r == 1 }; val s = Started(0); return s.first }
