package bank.core

import korrekt.*

fun loopF(x: Int): Int {
    decreases { x }
    return loopF(x) + 1
}

fun liarF(x: Int): Int {
    decreases { x }
    return if (liarF(x) == 0) 1 else 0
}

fun usesBoth(x: Int): Int {
    requires { loopF(x) == liarF(x) }
    ensures { r: Int -> r == 42 }
    return 0
}

fun mentions(x: Int): Int {
    ensures { r: Int -> r == 0 || loopF(x) == 1 }
    return 0
}
