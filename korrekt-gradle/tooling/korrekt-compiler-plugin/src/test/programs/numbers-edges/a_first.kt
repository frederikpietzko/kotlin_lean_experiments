package a

import korrekt.*

fun minus(x0: Int): Int {
    ensures { r: Int -> r == 0 }
    var x = x0
    return x - x++
}

fun minusBad(x0: Int): Int {
    ensures { r: Int -> r == -1 }
    var x = x0
    return x - x++
}

fun div(a: Int, b: Int): Int {
    requires { b != 0 }
    ensures { r: Int -> r == a / b }
    return a / b
}

fun rec(n: Int): Int {
    requires { n >= 0 }
    ensures { r: Int -> r == n }
    decreases { n }
    if (n == 0) return 0
    return rec(n - 1) + 1
}

fun twice(x: Int): Int { return x * 2 }

fun user(x: Int): Int {
    requires { x in 0..100 }
    ensures { r: Int -> r == twice(x) + 1 }
    return x + x + 1
}
