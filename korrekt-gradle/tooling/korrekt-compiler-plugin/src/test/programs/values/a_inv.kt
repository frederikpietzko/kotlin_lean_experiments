package bank.core
import korrekt.*

// What the init checks of a class say about its values, also about a value that is a part of another one, and about a class without values.
// Every function whose name ends with Fails claims something false: its 'ensures' must be rejected.
data class Nobody(val n: Int) { init { require(n > 0 && n < 0) } }
data class Wraps(val nobody: Nobody, val x: Int)
data class Pos(val n: Int) { init { require(n > 0) } }
data class Wrap(val p: Pos, val k: Int)
data class Chain(val v: Int, val next: Chain?) { init { require(v > 0) } }
sealed interface Ex
data class Lit(val v: Int) : Ex { init { require(v >= 0) } }
data class Neg(val of: Lit) : Ex
data class Add(val l: Ex, val r: Ex) : Ex
data class Program(val main: Ex, val rest: Program?, val limit: Int) { init { require(limit in 0..100) } }

fun chainFails(c: Chain): Boolean { ensures { r: Boolean -> r }; return c.v > 1 }
fun chainNextFails(c: Chain): Boolean { ensures { r: Boolean -> r }; val n = c.next; return n != null }
fun chainNext2Fails(c: Chain): Boolean { ensures { r: Boolean -> r }; val n = c.next; return n == null || n.v > 1 }
fun exFails(e: Ex): Boolean { ensures { r: Boolean -> r }; return e !is Lit || e.v > 0 }
fun ex2Fails(e: Ex): Boolean { ensures { r: Boolean -> r }; return if (e is Add) e.l is Lit else true }
fun ex3Fails(e: Ex): Boolean { ensures { r: Boolean -> r }; return if (e is Add) e.r is Neg else true }
fun wrapFails(w: Wrap): Boolean { ensures { r: Boolean -> r }; return w.k > 0 }
fun programFails(p: Program): Boolean { ensures { r: Boolean -> r }; return p.limit < 100 }
fun programRestFails(p: Program): Boolean { ensures { r: Boolean -> r }; val q = p.rest; return q == null || q.limit < 100 }
fun posBuiltFails(n: Int): Int { val p = Pos(n); return p.n }
fun wrapBuiltFails(n: Int): Int { val w = Wrap(Pos(n), 0); return w.k }
fun chainBuiltFails(c: Chain, v: Int): Int { val d = Chain(v, c); return d.v }
fun litBuiltFails(v: Int): Ex { return Add(Lit(v), Lit(0)) }
fun programBuiltFails(e: Ex): Program { return Program(e, null, 101) }

fun nobody(x: Nobody): Int { ensures { r: Int -> r == 1 }; return 0 }
fun wraps(w: Wraps): Int { ensures { r: Int -> r == 1 }; return 0 }
fun nobodyOpt(x: Nobody?): Boolean { ensures { r: Boolean -> r }; return x == null }
fun wrap(w: Wrap): Boolean { ensures { r: Boolean -> r }; return w.p.n > 0 }
fun chain(c: Chain): Boolean { ensures { r: Boolean -> r }; return c.v > 0 }
fun chainNext(c: Chain): Boolean { ensures { r: Boolean -> r }; val n = c.next; if (n == null) return true; val m = n.next; return n.v > 0 && (m == null || m.v > 0) }
fun ex(e: Ex): Boolean { ensures { r: Boolean -> r }; return when (e) { is Lit -> e.v >= 0; is Neg -> e.of.v >= 0; is Add -> true } }
fun exAdd(e: Ex): Boolean { ensures { r: Boolean -> r }; if (e !is Add) return true; val l = e.l; return if (l is Lit) l.v >= 0 else true }
fun program(p: Program): Boolean { ensures { r: Boolean -> r }; val q = p.rest; return p.limit in 0..100 && (q == null || q.limit <= 100) }
fun posBuilt(n: Int): Int { requires { n > 0 }; ensures { r: Int -> r > 0 }; val p = Pos(n); return p.n }
fun chainBuilt(c: Chain, v: Int): Chain { requires { v > 0 }; return Chain(v, c) }
fun programBuilt(e: Ex, p: Program): Program { return Program(e, p, 100) }
fun programMain(p: Program): Boolean { ensures { r: Boolean -> r }; val m = p.main; return if (m is Lit) m.v >= 0 else true }
fun programMainFails(p: Program): Boolean { ensures { r: Boolean -> r }; val m = p.main; return if (m is Lit) m.v > 0 else true }
