package bank.core
import korrekt.*

data class Pos(val n: Int) { init { require(n > 0) } }
fun find(a: Int): Pos? { ensures { r: Pos? -> (r == null) == (a <= 0) }; return if (a > 0) Pos(a) else null }
fun findBad(a: Int): Pos? { ensures { r: Pos? -> r != null }; return if (a > 0) Pos(a) else null }
fun findN(a: Int): Pos? { ensures { r: Pos? -> r == null || r.n == a }; return if (a > 0) Pos(a) else null }
fun findNBad(a: Int): Pos? { ensures { r: Pos? -> r == null || r.n == 1 }; return if (a > 0) Pos(a) else null }
fun isOne(p: Pos?): Boolean { ensures { r: Boolean -> r == (p != null && p.n == 1) }; return p == Pos(1) }
fun isOneBad(p: Pos?): Boolean { ensures { r: Boolean -> r == (p != null) }; return p == Pos(1) }
fun viaFind(a: Int): Int { ensures { r: Int -> r >= 0 }; val p = find(a); return if (p == null) 0 else p.n }
fun viaFindBad(a: Int): Int { ensures { r: Int -> r > 0 }; val p = find(a); return if (p == null) 0 else p.n }
fun widen(p: Pos): Pos? { ensures { r: Pos? -> r != null && r == p }; return p }
fun widenBad(p: Pos): Pos? { ensures { r: Pos? -> r == null }; return p }
fun twoOpts(p: Pos?, q: Pos?): Boolean { ensures { r: Boolean -> r == ((p == null && q == null) || (p != null && q != null && p.n == q.n)) }; return p == q }
fun twoOptsBad(p: Pos?, q: Pos?): Boolean { ensures { r: Boolean -> r == ((p == null) == (q == null)) }; return p == q }
fun bang(p: Pos?): Int { requires { p != null }; ensures { r: Int -> r > 0 }; return p!!.n }
fun bangBad(p: Pos?): Int { ensures { r: Int -> r > 0 }; return p!!.n }
