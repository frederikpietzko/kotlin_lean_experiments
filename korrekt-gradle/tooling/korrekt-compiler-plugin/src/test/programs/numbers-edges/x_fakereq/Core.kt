package c

import korrekt.*
import kotlin as K

fun one(x: Int): Int {
    ensures { r: Int -> r == 1 }
    K.require(x == x)
    return 1
}
