package bank.core
import korrekt.*

data class Pos(val n: Int) { init { require(n > 0) } }
data class Span(val from: Pos, val len: Int) { init { require(len > 0 && from.n + len <= 1000) } }
fun end(s: Span): Int { ensures { r: Int -> r <= 1000 }; return s.from.n + s.len }
