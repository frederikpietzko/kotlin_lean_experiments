package bank.core
import korrekt.*

data class P(val a: Int, val b: Int) {
    init { require(a <= b) }
    val width: Int get() = if (b - a.toLong() > 1000L) 1000 else b - a
    fun inside(n: Int): Boolean { ensures { r: Boolean -> r == (n >= a && n <= b) }; return n in a..b }
    fun low(): Int { ensures { r: Int -> r <= b }; return a }
    fun lowBad(): Int { ensures { r: Int -> r < b }; return a }
}
fun useMember(p: P): Boolean { ensures { r: Boolean -> r }; return p.inside(p.a) }
fun useMemberBad(p: P): Boolean { ensures { r: Boolean -> r }; return p.inside(p.a - 1) }
fun useLow(p: P): Int { ensures { r: Int -> r <= p.b }; return p.low() }
fun useWidth(p: P): Int { ensures { r: Int -> r >= 0 }; return p.width }
