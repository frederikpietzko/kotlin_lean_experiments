package c

import korrekt.*
import kotlin as K

fun limit(): Int {
    ensures { r: Int -> r == 2147483647 }
    return K.Int.Companion.MAX_VALUE
}
