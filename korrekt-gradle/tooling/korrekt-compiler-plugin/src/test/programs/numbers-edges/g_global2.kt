package gl

import korrekt.*

val limit: Int = 100
fun limitT(): Int { ensures { r: Int -> r == 100 }; return limit }
fun limitF(): Int { ensures { r: Int -> r == 101 }; return limit }
