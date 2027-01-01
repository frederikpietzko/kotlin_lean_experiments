package bank.core
import korrekt.*

data class Pos(val n: Int) { init { require(n > 0) } }
data class Span(val from: Pos, val len: Int) { init { require(len > 0 && from.n <= 1000 - len) } }
fun end(s: Span): Int { ensures { r: Int -> r <= 1000 && r > 1 }; return s.from.n + s.len }
fun endBad(s: Span): Int { ensures { r: Int -> r < 1000 }; return s.from.n + s.len }
fun mk(p: Pos): Span { requires { p.n <= 999 }; return Span(p, 1) }
fun mkBad(p: Pos): Span { return Span(p, 1) }
