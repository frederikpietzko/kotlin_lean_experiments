package sq

import korrekt.*

fun quo(x: Int, y: Int): Int { return x / y }
fun q10(a: Int, b: Int): Int { var x = a; return quo(b, x--) + quo(b, x) }
