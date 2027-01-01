package c

import korrekt.*
import other.invoke

fun viaInvokeF(x: Int): Int {
    requires { x >= 0 && x < 100 }
    ensures { r: Int -> r == x + 1 }
    return invoke({ it + 1 }, x)
}

fun viaInvokeT(x: Int): Int {
    requires { x >= 0 && x < 100 }
    ensures { r: Int -> r == 42 }
    return invoke({ it + 1 }, x)
}
