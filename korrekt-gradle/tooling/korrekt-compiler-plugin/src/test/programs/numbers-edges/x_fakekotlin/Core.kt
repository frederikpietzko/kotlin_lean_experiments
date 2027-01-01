package c

import korrekt.*
import kotlin as K

fun viaRun(x: Int): Int {
    ensures { r: Int -> r == x }
    return K.run { x }
}
