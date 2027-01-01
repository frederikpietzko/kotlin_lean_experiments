package bank.core

import korrekt.*

// The loops of test folders that need more than numbers elsewhere: core/Arith.kt, measure/Measure.kt, values2/Values.kt, capture3/A.kt.

fun sumTo(n: Int): Int {
    requires { 0 <= n && n <= 65535 }
    ensures { r: Int -> 2 * r == n * (n + 1) }
    var i = 0
    var s = 0
    while (i < n) {
        invariant { 0 <= i && i <= n && 2 * s == i * (i + 1) }
        decreases { n - i }
        i++
        s += i
    }
    return s
}

/** No contract at all: the plugin still demands termination, no overflow and no exception. */
fun countDown(start: Int): Int {
    var n = start
    var steps = 0
    while (n > 0) {
        invariant { steps >= 0 && (n < 0 || steps + n <= Int.MAX_VALUE) && (n <= start) && steps <= start - n }
        decreases { n }
        n -= 1
        steps += 1
    }
    return steps
}

fun halves(n: Int): Int { var x = n; var k = 0; while (x > 0) { decreases { x / 1 }; invariant { k in 0..32 }; x = x / 2; if (k < 32) k++ }; return k }
fun rest(n: Int): Int { requires { n >= 0 }; var x = n; while (x > 9) { decreases { x / 10 }; x -= 10 }; return x }
fun wrongMeasure(n: Int): Int { requires { n >= 0 }; var x = n; while (x > 9) { decreases { x % Int.MAX_VALUE + x }; x -= 10 }; return x }
fun max(a: Int, b: Int): Int = if (a > b) a else b
fun upTo(n: Int): Int {
    requires { n <= 100 }
    ensures { r: Int -> r <= 100 }
    var c = 0
    for (i in 0 until n) { invariant { c <= i }; c++ }
    return max(c, 0)
}
