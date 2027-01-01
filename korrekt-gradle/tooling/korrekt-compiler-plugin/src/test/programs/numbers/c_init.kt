package bank.core
import korrekt.*

data class Pos(val n: Int, val flag: Boolean) { init { require(n > 0); require(flag || n < 100) } }
fun plain(x: Int): Int { ensures { r: Int -> r == x }; return x }
