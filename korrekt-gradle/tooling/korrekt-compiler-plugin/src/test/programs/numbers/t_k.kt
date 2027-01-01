package bank.core

import korrekt.*

fun g(x: Int): Int { requires { x >= 0 }; ensures { r: Int -> r >= x }; return x }
fun law(x: Int): Boolean { requires { x >= 0 }; ensures { r: Boolean -> r && g(x) >= x }; return true }
fun caller(x: Int): Int { requires { x >= 0 }; ensures { r: Int -> r >= x }; return g(x) }
fun careless(x: Int): Int { ensures { r: Int -> r >= x }; ensures { r: Int -> x >= 0 }; return g(x) }
