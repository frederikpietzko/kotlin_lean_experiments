package bank.core

import korrekt.*

fun k(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    return x + 1
}

fun g2(x: Int): Int {
    requires { k(x) > 0 }
    ensures { r: Int -> r == 7 }
    var i = 0
    while (i < 7) {
        invariant { i >= 0 && i <= 7 }
        decreases { 7 - i }
        i = i + 1
    }
    return i
}

fun f3(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> g2(x) == r }
    return 7
}
