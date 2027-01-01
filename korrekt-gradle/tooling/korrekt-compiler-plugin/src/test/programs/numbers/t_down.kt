package bank.core

import korrekt.*

fun down(n: Int): Int { requires { n >= 0 }; decreases { n }; return if (n == 0) 7 else down(n - 1) }
fun k0(): Int { ensures { r: Int -> r == down(0) }; return 7 }
fun k1(): Int { ensures { r: Int -> r == down(1) }; return 7 }
fun k2(): Int { ensures { r: Int -> r == down(2) }; return 7 }
