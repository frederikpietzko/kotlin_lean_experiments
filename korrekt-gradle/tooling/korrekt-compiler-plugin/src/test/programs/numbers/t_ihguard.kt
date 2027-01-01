package bank.core

import korrekt.*

fun g(n: Int): Int { ensures { r: Int -> g(0) == 5 }; decreases { n }; return 1 }
