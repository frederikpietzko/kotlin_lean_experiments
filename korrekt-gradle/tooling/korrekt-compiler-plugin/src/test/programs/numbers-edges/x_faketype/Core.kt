package c

import korrekt.*
import kotlin as K

fun sum(a: K.Int, b: K.Int): K.Int {
    ensures { r: K.Int -> r == b + a }
    return a + b
}
