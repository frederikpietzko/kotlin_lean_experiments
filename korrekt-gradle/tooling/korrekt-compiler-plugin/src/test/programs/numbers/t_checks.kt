package bank.core

import korrekt.*

fun d(a: Int, b: Int): Int { requires { b >= 0 }; ensures { r: Int -> b > 0 }; return a / b }
fun o(a: Int): Int { requires { a >= 0 }; ensures { r: Int -> r > a }; return a + 1 }
