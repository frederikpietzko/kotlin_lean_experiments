package h

import korrekt.*

fun viaLocalLessF(x: Int, y: Int): Boolean {
    ensures { r: Boolean -> r == (x < y) }
    fun less(a: Int, b: Int): Boolean { return a > b }
    return less(x, y)
}
