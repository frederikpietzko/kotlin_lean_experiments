package ec

import korrekt.*

data class Pos(val n: Int) { init { require(n > 0) } }
fun plainT(a: Int): Int { ensures { r: Int -> r == a }; return a }
