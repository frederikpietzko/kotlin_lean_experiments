package bank.core

import korrekt.*

fun abs(x: Int): Int {
    requires { x > Int.MIN_VALUE }
    ensures { r: Int -> r >= 0 && (r == x || r == -x) }
    return if (x < 0) -x else x
}

fun clamp(x: Int, lo: Int, hi: Int): Int {
    requires { lo <= hi }
    ensures { r: Int -> lo <= r && r <= hi && (x < lo || x > hi || r == x) }
    if (x < lo) return lo
    if (x > hi) return hi
    return x
}

fun midpoint(lo: Int, hi: Int): Int {
    requires { 0 <= lo && lo <= hi }
    ensures { r: Int -> lo <= r && r <= hi }
    return lo + (hi - lo) / 2
}

/** Percentage of an amount in cents, rounded down. */
fun feeCents(amount: Long, basisPoints: Int): Long {
    requires { 0 <= amount && amount <= 100_000_000_000L && 0 <= basisPoints && basisPoints <= 10_000 }
    ensures { r: Long -> 0 <= r && r <= amount }
    return amount * basisPoints / 10_000
}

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

fun area(w: Int, h: Int): Int {
    requires { w in 0..40_000 && h in 0..40_000 }
    ensures { r: Int -> r >= 0 && (w == 0 || r >= h) }
    return w * h
}
/** Share of [part] in [whole], in percent. */
fun percentOf(part: Long, whole: Long): Long {
    requires { 0 < whole && part in 0..whole && whole <= 1_000_000_000_000L }
    ensures { r: Long -> r in 0..100 }
    return part * 100 / whole
}
/** Two different rates and a volume: a product of three variables. */
fun volume(a: Int, b: Int, c: Int): Int {
    requires { a in 0..100 && b in 0..100 && c in -100..100 }
    ensures { r: Int -> r <= 1_000_000 }
    return a * b * c
}
