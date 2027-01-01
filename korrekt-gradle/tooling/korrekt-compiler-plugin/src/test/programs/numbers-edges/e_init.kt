package ei

import korrekt.*

fun half(x: Int): Int { requires { x % 2 == 0 }; ensures { r: Int -> r + r == x }; return x / 2 }
fun pos(x: Int): Boolean { return x > 0 }
data class Pos(val n: Int) { init { require(n > 0) } }
data class DivF(val n: Int) { init { require(10 / n > 0) } }
data class OverF(val n: Int) { init { require(n + 1 > 0) } }
data class CallF(val n: Int) { init { require(half(n) > 0) } }
data class CallT(val n: Int) { init { require(pos(n)) } }
data class TwoT(val a: Int, val b: Int) { init { require(a > 0); require(b > a && b - a < 100) } }
data class ShortT(val n: Int) { init { require(n != 0 && 10 / n > 0) } }
fun plainT(a: Int): Int { ensures { r: Int -> r == a }; return a }
