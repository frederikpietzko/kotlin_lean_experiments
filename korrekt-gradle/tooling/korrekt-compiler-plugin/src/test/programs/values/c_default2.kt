package bank.core
import korrekt.*

data class Opts(val low: Int = 1, val high: Int = low + 9) { init { require(low <= high) } }
fun defaults(): Int { ensures { r: Int -> r == 11 }; val o = Opts(); return o.low + o.high }
fun defaults2(a: Int): Int { requires { a in 0..100 }; ensures { r: Int -> r == a + 9 }; return Opts(a).high }
fun defaultOverflow(a: Int): Opts { return Opts(a) }
