package c

import korrekt.*
import kotlin as K

fun less(x: Int, y: Int): Boolean {
    ensures { r: Boolean -> r == (x < y) }
    return K.Int.compareTo(x, y) < 0
}
