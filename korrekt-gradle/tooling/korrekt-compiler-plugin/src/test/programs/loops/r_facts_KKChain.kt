package bank.core

import korrekt.*

fun k(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == x + 1 }
    var i = 0
    while (i < 1) {
        invariant { i >= 0 && i <= 1 }
        decreases { 1 - i }
        i = i + 1
    }
    return x + i
}

fun g(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == k(x) }
    var i = 0
    while (i < 1) {
        invariant { i >= 0 && i <= 1 }
        decreases { 1 - i }
        i = i + 1
    }
    return x + i
}

fun f(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> g(x) == r }
    return x + 1
}
