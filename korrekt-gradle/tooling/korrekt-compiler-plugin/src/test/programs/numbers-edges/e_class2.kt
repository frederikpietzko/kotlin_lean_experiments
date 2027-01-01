package ec

import korrekt.*

data class Pair2(val a: Int, val b: Int)
enum class Mode2 { ON, OFF }
fun plainT(a: Int): Int { ensures { r: Int -> r == a }; return a }
