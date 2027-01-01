package bank.core
import korrekt.*

fun small(n: Int): Boolean { return n in 0..9 }
data class Digit(val d: Int) { init { require(small(d)) } }
fun use(x: Digit): Int { ensures { r: Int -> r <= 9 }; return x.d }
fun useBad(x: Digit): Int { ensures { r: Int -> r <= 8 }; return x.d }
fun mk(n: Int): Digit { requires { n in 0..9 }; return Digit(n) }
fun mkBad(n: Int): Digit { requires { n in 0..10 }; return Digit(n) }
