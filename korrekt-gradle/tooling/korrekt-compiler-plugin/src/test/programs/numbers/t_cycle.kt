package bank.core

import korrekt.*

fun f(n: Int): Int { ensures { r: Int -> r == 0 && g(n) == 5 }; return 0 }
fun g(n: Int): Int { ensures { r: Int -> f(n) == 0 && g(n) == 5 }; return 1 }
