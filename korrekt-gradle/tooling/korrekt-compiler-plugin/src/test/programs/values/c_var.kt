package bank.core
import korrekt.*

data class Pos(val n: Int) { init { require(n > 0) } }
fun vars(a: Int, p: Pos): Int { ensures { r: Int -> r > 0 }; var q = p; if (a > 0) q = Pos(a); return q.n }
fun varsBad(a: Int, p: Pos): Int { ensures { r: Int -> r == p.n }; var q = p; if (a > 0) q = Pos(a); return q.n }
fun varNull(a: Int): Int { ensures { r: Int -> r >= 0 }; var q: Pos? = null; if (a > 0) q = Pos(a); val x = q; return if (x == null) 0 else x.n }
fun varNullBad(a: Int): Int { ensures { r: Int -> r > 0 }; var q: Pos? = null; if (a > 0) q = Pos(a); val x = q; return if (x == null) 0 else x.n }
fun varNarrow(a: Int): Int { var q: Pos? = null; if (a > 0) q = Pos(a); if (q == null) return 0; return q.n }
fun varNarrowChange(a: Int, p: Pos?): Int { var q = p; if (q == null) return 0; q = null; return 1 }
