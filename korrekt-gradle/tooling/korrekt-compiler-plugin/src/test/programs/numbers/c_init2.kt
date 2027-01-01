package bank.core
import korrekt.*

fun pos(x: Int): Boolean { return x > 0 }
fun small(x: Int): Boolean { ensures { r: Boolean -> r == (x < 100) }; return x < 100 }
data class A(val n: Int) { init { require(n + 1 > 0) } }
data class B(val n: Int, val m: Int) { init { require(n / m > 0) } }
class C(var n: Int, val big: Long) { init { require(n > 0); require(big >= n.toLong()) } }
data class D(val n: Int) { init { require(pos(n)) } }
data class E(val n: Int) { init { require(small(n)) } }
data class F(val a: Boolean, val b: Boolean) { init { require(a || b); require(!(a && b)) } }
data class G(val n: Int) { init { require(n in 1..9) } }
data class H(val n: Int) { init { require(if (n > 5) n < 10 else n > 2) } }
