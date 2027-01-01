package mu

import korrekt.*

internal fun abs(x: Int): Int {
    requires { x > -2147483647 }
    ensures { r: Int -> r >= 0 && (r == x || r == -x) }
    return if (x < 0) -x else x
}

internal fun max(a: Int, b: Int): Int {
    ensures { r: Int -> r >= a && r >= b && (r == a || r == b) }
    return if (a > b) a else b
}

internal fun clamp(x: Int, lo: Int, hi: Int): Int {
    requires { lo <= hi }
    ensures { r: Int -> r >= lo && r <= hi && (r == x || (x < lo && r == lo) || (x > hi && r == hi)) }
    return if (x < lo) lo else if (x > hi) hi else x
}

internal fun sign(x: Int): Int {
    ensures { r: Int -> (x > 0 && r == 1) || (x == 0 && r == 0) || (x < 0 && r == -1) }
    return when { x > 0 -> 1; x < 0 -> -1; else -> 0 }
}

internal fun sumTo(n: Int): Int {
    requires { n >= 0 && n <= 1000 }
    ensures { r: Int -> 2 * r == n * (n + 1) }
    decreases { n }
    return if (n == 0) 0 else n + sumTo(n - 1)
}

internal fun div3(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> 3 * r <= x && x < 3 * r + 3 }
    return x / 3
}

internal fun mid(a: Int, b: Int): Int {
    requires { 0 <= a && a <= b }
    ensures { r: Int -> a <= r && r <= b && 2 * r <= a + b && a + b <= 2 * r + 1 }
    return a + (b - a) / 2
}

internal fun isEven(x: Int): Boolean {
    ensures { r: Boolean -> r == (x % 2 == 0) }
    return x % 2 == 0
}

internal fun dist(a: Int, b: Int): Long {
    ensures { r: Long -> r >= 0L && (r == a.toLong() - b || r == b.toLong() - a) }
    return if (a > b) a.toLong() - b else b.toLong() - a
}

internal fun safeDiv(a: Int, b: Int): Int {
    requires { b != 0 && (a != -2147483647 - 1 || b != -1) }
    ensures { r: Int -> (b > 0 && a >= 0) == (b > 0 && a >= 0 && r >= 0 && r * b <= a && a < r * b + b) }
    return a / b
}

internal fun count(a: Int, b: Int, c: Int): Int {
    ensures { r: Int -> r >= 0 && r <= 3 && (r == 3) == (a > 0 && b > 0 && c > 0) && (r == 0) == (a <= 0 && b <= 0 && c <= 0) }
    var n = 0
    if (a > 0) n++
    if (b > 0) n++
    if (c > 0) n++
    return n
}

internal fun useAll(x: Int): Int {
    requires { x >= -1000 && x <= 1000 }
    ensures { r: Int -> r >= 0 && r <= 1000 && (r == x || r == -x) }
    return clamp(abs(x), 0, max(abs(x), 5))
}

internal fun between(x: Int, lo: Int, hi: Int): Boolean {
    ensures { r: Boolean -> r == (lo <= x && x <= hi) }
    return x in lo..hi
}

internal fun parity(x: Int): Int {
    requires { x >= 0 }
    ensures { r: Int -> (r == 0 || r == 1) && (r == 0) == isEven(x) }
    return x % 2
}
