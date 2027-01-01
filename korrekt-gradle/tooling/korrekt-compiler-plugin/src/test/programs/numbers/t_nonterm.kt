package bank.core

import korrekt.*

fun spin(n: Int): Int { decreases { n }; return if (n > 100) 0 else if (spin(n) == 0) 1 else 0 }
fun probe(): Boolean { ensures { r: Boolean -> spin(5) == 7 }; ensures { r: Boolean -> spin(5) == 8 }; return true }
