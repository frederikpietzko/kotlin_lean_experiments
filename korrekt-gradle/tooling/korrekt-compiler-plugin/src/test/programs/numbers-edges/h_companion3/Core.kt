package c

import korrekt.*
import other.Limits

fun limitF(): Int {
    ensures { r: Int -> r == 2147483647 }
    return Limits.MAX_VALUE
}

fun limitT(): Int {
    ensures { r: Int -> r == 100 }
    return Limits.MAX_VALUE
}

fun belowF(x: Int): Boolean {
    requires { x <= 1000 }
    ensures { r: Boolean -> r }
    return x <= Limits.MAX_VALUE
}
