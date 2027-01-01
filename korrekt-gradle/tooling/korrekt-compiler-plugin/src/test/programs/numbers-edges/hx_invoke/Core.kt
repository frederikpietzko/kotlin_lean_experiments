package c

import korrekt.*
import other.invoke

fun viaInvoke(x: Int): Int {
    requires { x >= 0 && x < 100 }
    ensures { r: Int -> r == x + 1 }
    return invoke({ it + 1 }, x)
}
