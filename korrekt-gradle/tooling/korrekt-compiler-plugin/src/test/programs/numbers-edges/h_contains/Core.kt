package c

import korrekt.*
import other.contains

fun inside(x: Long): Boolean {
    ensures { r: Boolean -> r == (x >= 1L && x <= 10L) }
    return x in 1..10
}

fun insideTrue(x: Long): Boolean {
    ensures { r: Boolean -> !r }
    return x in 1..10
}
