package bank.core

import korrekt.*

fun g(x: Int): Int { requires { x >= 0 }; ensures { r: Int -> r >= x }; return x }
fun h(x: Int): Int { requires { x >= 0 }; ensures { r: Int -> r >= g(x) }; return g(x) }
fun chain(x: Int): Boolean { requires { x >= 0 }; ensures { r: Boolean -> r && h(x) >= x }; return true }
