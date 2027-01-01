package bank.core
import korrekt.*

data class Pos(val n: Int) { init { require(n > 0) } }
data class Maybe(val p: Pos?, val k: Int?) { init { require(p == null || k != null); require(k == null || k > 5) } }
fun use(m: Maybe): Boolean { ensures { r: Boolean -> r }; val p = m.p; val k = m.k; return p == null || (k != null && k > 5 && p.n > 0) }
fun useBad(m: Maybe): Boolean { ensures { r: Boolean -> r }; val k = m.k; return k != null }
fun mk(p: Pos): Maybe { return Maybe(p, 6) }
fun mkBad(p: Pos): Maybe { return Maybe(p, null) }
fun mkBad2(p: Pos): Maybe { return Maybe(null, 5) }
