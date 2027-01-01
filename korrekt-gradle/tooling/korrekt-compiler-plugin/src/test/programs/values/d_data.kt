package bank.core
import korrekt.*

data class Point(val x: Int, val y: Int)
data class Range(val low: Int, val high: Int) { init { require(low <= high) } }
data class Named(val name: String, val at: Point, val limit: Range?)

fun origin(): Point { ensures { r: Point -> r.x == 0 && r.y == 0 }; return Point(0, 0) }
fun originBad(): Point { ensures { r: Point -> r.x == 1 }; return Point(0, 0) }
fun swap(p: Point): Point { ensures { r: Point -> r.x == p.y && r.y == p.x }; return Point(p.y, p.x) }
fun swapBad(p: Point): Point { ensures { r: Point -> r == p }; return Point(p.y, p.x) }
fun twice(p: Point): Point { ensures { r: Point -> r == p }; return swap(swap(p)) }
fun moveX(p: Point): Point { requires { p.x < 100 }; ensures { r: Point -> r.x == p.x + 1 && r.y == p.y }; return p.copy(x = p.x + 1) }
fun moveXBad(p: Point): Point { ensures { r: Point -> r.x == p.x + 1 }; return p.copy(x = p.x + 1) }
fun eq(p: Point, q: Point): Boolean { ensures { r: Boolean -> r == (p.x == q.x && p.y == q.y) }; return p == q }
fun eqBad(p: Point, q: Point): Boolean { ensures { r: Boolean -> r == (p.x == q.x) }; return p == q }
fun built(a: Int, b: Int): Boolean { ensures { r: Boolean -> r }; return Point(a, b) == Point(a, b) }
fun builtBad(a: Int, b: Int): Boolean { ensures { r: Boolean -> r }; return Point(a, b) == Point(b, a) }
fun range(a: Int, b: Int): Range { requires { a <= b }; ensures { r: Range -> r.low == a && r.high == b }; return Range(a, b) }
fun rangeBad(a: Int, b: Int): Range { return Range(a, b) }
fun width(r: Range): Long { ensures { w: Long -> w >= 0L }; return r.high.toLong() - r.low.toLong() }
fun widthBad(r: Range): Long { ensures { w: Long -> w > 0L }; return r.high.toLong() - r.low.toLong() }
fun grow(r: Range): Range { requires { r.high < 1000 }; ensures { s: Range -> s.high == r.high + 1 }; return r.copy(high = r.high + 1) }
fun shrinkBad(r: Range): Range { requires { r.high > -1000 }; return r.copy(high = r.high - 1) }
fun afterInit(a: Int, b: Int): Int { ensures { r: Int -> r >= 0 }; val r = Range(a, b); return if (a <= b) 1 else -1 }
fun named(n: Named): Int { ensures { r: Int -> n.limit == null || r <= n.limit.high }; val l = n.limit; return if (l == null) 0 else l.low }
fun namedBad(n: Named): Int { ensures { r: Int -> r == 0 }; val l = n.limit; return if (l == null) 0 else l.low }
fun mk(s: String): Named { ensures { r: Named -> r.name == s && r.limit == null && r.at == Point(1, 2) }; return Named(s, Point(1, 2), null) }
fun mkBad(s: String): Named { ensures { r: Named -> r.limit != null }; return Named(s, Point(1, 2), null) }
fun inClause(a: Int): Boolean { ensures { r: Boolean -> r == (Point(a, a).x == a) }; return true }
fun inClauseInit(a: Int, b: Int): Boolean { ensures { r: Boolean -> r == (Range(a, b).low == a) }; return a <= b }
fun inClauseInitBad(a: Int, b: Int): Boolean { ensures { r: Boolean -> r == (Range(a, b).low == a) }; return true }
fun copyClause(p: Point): Boolean { ensures { r: Boolean -> r == (p.copy(x = 3).x == 3) }; return true }
fun copyClauseInit(r: Range): Boolean { ensures { b: Boolean -> b == (r.copy(low = 0).low == 0) }; return r.high >= 0 }
fun copyClauseInitBad(r: Range): Boolean { ensures { b: Boolean -> b == (r.copy(low = 0).low == 0) }; return true }
