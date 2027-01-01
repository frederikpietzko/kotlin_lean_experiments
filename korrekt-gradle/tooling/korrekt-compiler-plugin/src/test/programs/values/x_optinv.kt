package bank.core
import korrekt.*

// Shapes of classes with an invariant for which the Lean backend ends with an internal error, so there is no Lean answer to compare
// with: a case that contains its hierarchy behind a null (Lean cannot show that Inv' terminates), and a class that contains itself
// and has a property of the type of a case (the theorem Inv'_eq is left with unsolved goals). Names ending with Fails claim something false.
sealed interface Ex
data class Lit(val v: Int) : Ex { init { require(v >= 0) } }
data class Neg(val of: Lit) : Ex
data class Add(val l: Ex, val r: Ex?) : Ex
data class Program(val main: Ex, val rest: Program?, val entry: Neg, val limit: Int) { init { require(limit in 0..100) } }

fun exFails(e: Ex): Boolean { ensures { r: Boolean -> r }; return e !is Lit || e.v > 0 }
fun ex2Fails(e: Ex): Boolean { ensures { r: Boolean -> r }; return if (e is Add) e.l is Lit else true }
fun ex3Fails(e: Ex): Boolean { ensures { r: Boolean -> r }; return if (e is Add) e.r != null else true }
fun ex4Fails(e: Ex): Boolean { ensures { r: Boolean -> r }; if (e !is Add) return true; val x = e.r; if (x == null) return true; return if (x is Lit) x.v > 0 else true }
fun litBuiltFails(v: Int): Ex { return Add(Lit(0), Lit(v)) }
fun programFails(p: Program): Boolean { ensures { r: Boolean -> r }; return p.entry.of.v > 0 }
fun programRestFails(p: Program): Boolean { ensures { r: Boolean -> r }; val q = p.rest; return q == null || q.entry.of.v > 0 }
fun programBuiltFails(e: Ex, n: Neg): Program { return Program(e, null, n, 101) }

fun ex(e: Ex): Boolean { ensures { r: Boolean -> r }; return when (e) { is Lit -> e.v >= 0; is Neg -> e.of.v >= 0; is Add -> true } }
fun exAdd(e: Ex): Boolean { ensures { r: Boolean -> r }; if (e !is Add) return true; val x = e.r; if (x == null) return true; return if (x is Lit) x.v >= 0 else true }
fun exAdd2(e: Ex): Boolean { ensures { r: Boolean -> r }; if (e !is Add) return true; val x = e.r; if (x == null) return true; return if (x is Neg) x.of.v >= 0 else true }
fun litBuilt(v: Int): Ex { requires { v >= 0 }; return Add(Lit(0), Lit(v)) }
fun nullBuilt(): Ex { return Add(Lit(0), null) }
fun program(p: Program): Boolean { ensures { r: Boolean -> r }; val q = p.rest; return p.limit in 0..100 && p.entry.of.v >= 0 && (q == null || (q.limit <= 100 && q.entry.of.v >= 0)) }
fun programBuilt(e: Ex, n: Neg, p: Program): Program { return Program(e, p, n, 100) }
