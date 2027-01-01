package f

import korrekt.*

fun pingF(n: Int): Int { decreases { n }; return if (n <= 0) 0 else pongF(n - 1) }
fun pongF(n: Int): Int { decreases { n }; return if (n <= 0) 0 else pingF(n - 1) }
