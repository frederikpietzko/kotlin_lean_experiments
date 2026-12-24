package bank.core

import korrekt.*

internal fun must(x: Int?): Int {
    requires { x != null }
    return x!!
}

fun orZero(x: Int?): Int = if (x == null) 0 else must(x)
