package bank.core
import korrekt.*

data class P(val a: Int, val b: Int) { init { require(a <= b) } }
fun P.low(): Int { ensures { r: Int -> r <= b }; return a }
fun P.lowBad(): Int { ensures { r: Int -> r < this.b }; return this.a }
fun P?.orZero(): Int { ensures { r: Int -> this == null || r == this.a }; return if (this == null) 0 else a }
fun use(p: P): Int { ensures { r: Int -> r <= p.b }; return p.low() }
fun useBad(p: P): Int { ensures { r: Int -> r < p.b }; return p.low() }
