package gl

import korrekt.*

object Box { var n: Int = 0 }
fun pokeF(): Boolean { ensures { r: Boolean -> r }; val a = Box.n; Box.n = a + 1; return Box.n == a }
