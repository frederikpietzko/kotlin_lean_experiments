package bank.core
import korrekt.*

@JvmInline value class Cents(val value: Long) { init { require(value in 0..1_000_000_000_000L) } }
data class Range(val low: Int, val high: Int) { init { require(low <= high) { "low must not exceed high" } } }
data class Order(val total: Cents, val paid: Cents?, val note: String = "") { init { require(total.value > 0) } }

sealed interface Shape
data class Bar(val r: Range, val next: Shape) : Shape
data class Dot(val at: Int) : Shape { init { require(at >= 0) } }

// what the types guarantee may be used without a precondition
fun width(r: Range): Long { ensures { w: Long -> w >= 0 }; return r.high.toLong() - r.low }
fun add(a: Cents, b: Cents): Long { ensures { r: Long -> r >= a.value }; return a.value + b.value }
fun widen(r: Range): Range = if (r.high < Int.MAX_VALUE) r.copy(high = r.high + 1) else r
fun open(o: Order): Long { ensures { r: Long -> r >= -1_000_000_000_000L }; return o.total.value - (o.paid?.value ?: 0L) }
fun lastDot(s: Shape): Int { decreases { s }; ensures { r: Int -> r >= 0 }; return when (s) { is Dot -> s.at; is Bar -> lastDot(s.next) } }
fun half(c: Cents): Cents = Cents(c.value / 2)
fun shrink(start: Range): Range {
    var r = start
    while (r.low < r.high) { decreases { r.high.toLong() - r.low }; r = Range(r.low, r.high - 1) }
    return r
}
