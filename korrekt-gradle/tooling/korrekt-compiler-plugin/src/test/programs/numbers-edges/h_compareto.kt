package h

import korrekt.*

fun compareTo(a: Int, b: Int): Int { return 0 }

fun less(x: Int, y: Int): Boolean {
    ensures { r: Boolean -> r == (x < y) }
    return compareTo(x, y) < 0
}

fun lessTrue(x: Int, y: Int): Boolean {
    ensures { r: Boolean -> !r }
    return compareTo(x, y) < 0
}
