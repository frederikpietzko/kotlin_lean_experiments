package bank.core

import korrekt.*

fun pos(x: Int): Boolean = x > 0

/** The condition is a call. Behind the loop its value is known only with the definition of the function. */
fun condIsCall(b: Int): Int {
    requires { b >= 0 && b <= 3 }
    ensures { r: Int -> r == 3 }
    var i = b
    while (pos(3 - i)) {
        invariant { b <= i && i <= 3 }
        decreases { 3 - i }
        i = i + 1
    }
    return i
}

/** The same with a claim that is wrong. */
fun condIsCallWrong(b: Int): Int {
    requires { b >= 0 && b <= 3 }
    ensures { r: Int -> r == 2 }
    var i = b
    while (pos(3 - i)) {
        invariant { b <= i && i <= 3 }
        decreases { 3 - i }
        i = i + 1
    }
    return i
}

fun neg(x: Int): Boolean = x < 0

/** A clause that mentions the function: now every proof knows it by its code. */
fun condIsCallKnown(b: Int): Int {
    requires { b >= 0 && b <= 3 }
    ensures { r: Int -> r == 3 }
    var i = b
    while (neg(i - 3)) {
        invariant { b <= i && i <= 3 && !neg(1) }
        decreases { 3 - i }
        i = i + 1
    }
    return i
}

fun condIsCallKnownWrong(b: Int): Int {
    requires { b >= 0 && b <= 3 }
    ensures { r: Int -> r == 2 }
    var i = b
    while (neg(i - 3)) {
        invariant { b <= i && i <= 3 && !neg(1) }
        decreases { 3 - i }
        i = i + 1
    }
    return i
}
