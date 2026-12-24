package bank.core
import korrekt.*

/** Early return inside a loop. */
fun firstDivisor(n: Int): Int {
    requires { n >= 2 }
    ensures { r: Int -> 2 <= r && r <= n && n % r == 0 }
    var d = 2
    while (d < n) {
        invariant { 2 <= d && d <= n }
        decreases { n - d }
        if (n % d == 0) return d
        d++
    }
    return n
}

fun triangle(n: Int): Int {
    requires { 0 <= n && n <= 1000 }
    ensures { r: Int -> 0 <= r && r <= n * 1000 }
    var s = 0
    for (i in 0 until n) {
        invariant { 0 <= s && s <= i * 1000 }
        s += i
    }
    return s
}

/** break and a compound condition. */
fun bits(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> 0 <= r && r <= 32 }
    var v = x
    var n = 0
    while (true) {
        invariant { 0 <= n && n <= 32 && v >= 0 }
        decreases { 32 - n }
        if (v == 0 || n == 32) break
        v /= 2
        n += 1
    }
    return n
}

/** Wrong invariant: not preserved. */
fun wrongInvariant(n: Int): Int {
    requires { 0 <= n && n <= 100 }
    var i = 0
    while (i < n) {
        invariant { i <= 5 }
        decreases { n - i }
        i++
    }
    return i
}

/** Does not terminate. */
fun spin(n: Int): Int {
    var i = n
    while (i != 0) {
        decreases { i }
        i = i
    }
    return i
}
