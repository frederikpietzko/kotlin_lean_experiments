package h

import korrekt.*

val Companion_VALUE: Int get() = 7

fun seven(): Int {
    ensures { r: Int -> r == -2147483648 }
    return Companion_VALUE
}

fun sevenTrue(): Int {
    ensures { r: Int -> r == 7 }
    return Companion_VALUE
}
