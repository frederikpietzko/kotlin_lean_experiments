package bank.core
import korrekt.*

data class Half(val n: Int, val m: Int) { init { require(n > 0 && m > 0) } }
data class Wrap(val a: Half, val k: Int, val o: Half?) { init { require(k > 0) } }
data class WrapBad(val a: Half, val k: Int) { init { require(k + 1 > 0) } }
data class Fn(val g: (Int) -> Int, val k: Int) { init { require(k > 0) } }
fun plain(x: Int): Int { ensures { r: Int -> r == x }; return x }
