package bank.core

import korrekt.*

fun j4(x: Int): Int {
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

fun k4(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == j4(x) }
    var i = 0
    while (i < 1) {
        invariant { i >= 0 && i <= 1 }
        decreases { 1 - i }
        i = i + 1
    }
    return x + i
}

fun g4(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == k4(x) }
    var i = 0
    while (i < 1) {
        invariant { i >= 0 && i <= 1 }
        decreases { 1 - i }
        i = i + 1
    }
    return x + i
}

fun h4(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> r == g4(x) }
    var i = 0
    while (i < 1) {
        invariant { i >= 0 && i <= 1 }
        decreases { 1 - i }
        i = i + 1
    }
    return x + i
}

fun f4(x: Int): Int {
    requires { x >= 0 && x <= 1000 }
    ensures { r: Int -> h4(x) == r }
    return x + 1
}
