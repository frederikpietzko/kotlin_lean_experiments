package h

import korrekt.*

class Limits(val n: Int) {
    companion object {
        val MAX_VALUE: Int get() = 100
        const val MIN_VALUE: Int = -100
    }
}

fun limitF(): Int {
    ensures { r: Int -> r == 2147483647 }
    return Limits.MAX_VALUE
}

fun limitT(): Int {
    ensures { r: Int -> r == 100 }
    return Limits.MAX_VALUE
}

fun belowF(x: Int): Boolean {
    ensures { r: Boolean -> r }
    return x <= Limits.MAX_VALUE
}

fun constT(): Int {
    ensures { r: Int -> r == -100 }
    return Limits.MIN_VALUE
}

fun constF(): Int {
    ensures { r: Int -> r == -2147483648 }
    return Limits.MIN_VALUE
}
