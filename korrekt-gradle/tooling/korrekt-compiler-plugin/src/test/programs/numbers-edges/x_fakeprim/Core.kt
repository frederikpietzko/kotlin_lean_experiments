package c

import korrekt.*
import kotlin as K

fun conv(x: Int): Int {
    ensures { r: Int -> r == 0 }
    return K.Int.toInt() - K.Int.plus(x)
}
