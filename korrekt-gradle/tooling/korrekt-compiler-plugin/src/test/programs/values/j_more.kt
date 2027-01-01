package bank.core
import korrekt.*

// More functions for the point check against the JVM: each is run for pairs of numbers, and the Viper backend has to prove
// the value that the JVM computed and to reject every other one. Where the JVM throws, the function must have a failed check.
enum class Kind { A, B, C }
data class Opts(val low: Int = 1, val high: Int = 10, val name: String = "x") { init { require(low <= high) } }
data class In(val a: Int, val b: Int?)
data class Mid(val i: In, val j: In?, val k: Kind)
data class Out(val m: Mid, val n: Mid?)
sealed interface Ex
data class Lit(val v: Int) : Ex { init { require(v >= 0) } }
data class Neg(val of: Ex) : Ex
data class Add(val l: Ex, val r: Ex) : Ex
data object Zero : Ex
data class Pt(val x: Int, val y: Int) {
    val sum: Long get() = x.toLong() + y.toLong()
    fun flip(): Pt { return Pt(y, x) }
    fun dist(o: Pt): Long { return (if (x < o.x) o.x.toLong() - x.toLong() else x.toLong() - o.x.toLong()) + (if (y < o.y) o.y.toLong() - y.toLong() else y.toLong() - o.y.toLong()) }
}
fun Pt.scaled(n: Int): Pt { return if (n in -3..3 && x in -100..100 && y in -100..100) Pt(x * n, y * n) else this }
fun eval(e: Ex): Long { decreases { e }; return when (e) { is Lit -> e.v.toLong(); is Neg -> { val v = eval(e.of); if (v < -1000000L || v > 1000000L) v else -v }; is Add -> { val a = eval(e.l); val b = eval(e.r); if (a < -1000000L || a > 1000000L || b < -1000000L || b > 1000000L) a else a + b }; Zero -> 0L } }
fun depth(e: Ex): Int { decreases { e }; return when (e) { is Lit -> 1; is Neg -> { val d = depth(e.of); if (d > 1000) d else d + 1 }; is Add -> { val a = depth(e.l); val b = depth(e.r); val m = if (a > b) a else b; if (m > 1000) m else m + 1 }; Zero -> 0 } }
fun kindOf(n: Int): Kind? { return if (n < 0) null else if (n == 0) Kind.A else if (n == 1) Kind.B else Kind.C }

fun defaults(a: Int, b: Int): Int { val o = if (a > 0) Opts(high = 20) else Opts(); val p = if (b > 0) Opts(b, 100) else o; return p.low + p.high }
fun defaultsInit(a: Int, b: Int): Int { val o = Opts(a); return o.high - o.low + b }
fun namedArgs(a: Int, b: Int): Int { val o = Opts(high = if (a > 1) a else 1, low = if (b < 1) b else 1, name = "n"); return if (o.name == "n") o.high - o.low else -1 }
fun strings(a: Int, b: Int): Int { val s = if (a > 0) "a" else if (a == 0) "" else "A"; val t = if (b > 0) "a" else if (b == 0) " " else "A"; return if (s == t) 1 else if (s == "") 2 else if (t != "A") 3 else 4 }
fun stringWhen(a: Int, b: Int): Int { val s = if (a > 0) "one" else if (a == 0) "two" else "three"; return when (s) { "one" -> 1; "two" -> if (b > 0) 2 else 22; else -> 3 } }
fun nullEnumWhen(a: Int, b: Int): Int { val k = kindOf(a); return when (k) { null -> -1; Kind.A -> b; Kind.B -> 1; Kind.C -> 2 } }
fun enumCommas(a: Int, b: Int): Int { val k = kindOf(if (a < 0) 0 else a); val j = kindOf(if (b < 0) 2 else b); return when (k) { Kind.A, Kind.B -> if (k == j) 1 else 2; else -> if (j == Kind.C) 3 else 4 } }
fun isInt(a: Int, b: Int): Boolean { val x: Int? = if (a > 0) b else null; return x is Int }
fun elvis(a: Int, b: Int): Int { val x: Int? = if (a > 0) b else null; val y = x ?: return -1; return if (y > 100) 100 else y + 1 }
fun elvisValue(a: Int, b: Int): Int { val x: In? = if (a > 0) In(a, if (b > 0) b else null) else null; return x?.b ?: -5 }
fun safeCalls(a: Int, b: Int): Int { val o = Out(Mid(In(a, null), if (b > 0) In(b, b) else null, Kind.A), if (a > 0) Mid(In(b, a), null, Kind.B) else null); val x = o.n?.i?.b; val y = o.m.j?.a; return (if (x == null) -1 else x) + (if (y == null) -10 else 0) }
fun deepCopy(a: Int, b: Int): Int { val o = Out(Mid(In(a, null), null, Kind.A), null); val p = o.copy(m = o.m.copy(i = o.m.i.copy(b = b), k = Kind.C), n = o.m); val n = p.n; val x = p.m.i.b; return (if (n == null) 0 else n.i.a) + (if (x == null) 0 else 1) + (if (p.m.k == Kind.C) 10 else 20) + (if (p == o) 100 else 200) }
fun deepEq(a: Int, b: Int): Boolean { val x = Mid(In(a, if (b > 0) b else null), null, Kind.A); val y = Mid(In(b, if (a > 0) a else null), null, if (a == 2) Kind.B else Kind.A); return x == y }
fun reversed(a: Int, b: Int): Int { val e: Ex = if (a > 0) Lit(a) else if (a == 0) Zero else Neg(Zero); val l = Lit(if (b < 0) 0 else b); return (if (Zero == e) 1 else 0) + (if (l == e) 10 else 0) + (if (e == l) 100 else 0) + (if (e != Zero) 1000 else 0) }
fun whenPlain(a: Int, b: Int): Int { val e: Ex = if (a > 0) Lit(a) else if (a == 0) Zero else Add(Zero, Lit(if (b < 0) 0 else b)); return when { e is Lit -> e.v; e is Add -> 2; else -> 3 } }
fun narrowJump(a: Int, b: Int): Int { val e: Ex = if (a > 0) Lit(a) else if (a == 0) Zero else Add(Zero, Lit(if (b < 0) 0 else b)); if (e !is Add) return -1; val r = e.r; if (r !is Lit) return -2; return r.v }
fun narrowBoth(a: Int, b: Int): Int { val e: Ex = if (a > 0) Lit(a) else Neg(if (b > 0) Lit(b) else Zero); if (e is Neg && e.of is Lit) return 1; return if (e is Lit && e.v > 1) 2 else 3 }
fun evalBuilt(a: Int, b: Int): Long { val x = Lit(if (a < 0) 0 else a); val y = Lit(if (b < 0) 0 else b); return eval(Add(Neg(x), Add(y, Zero))) }
fun depthBuilt(a: Int, b: Int): Int { val x: Ex = if (a > 0) Neg(Neg(Zero)) else Zero; val y: Ex = if (b > 0) Add(x, x) else Lit(0); return depth(Add(x, y)) }
fun litInit(a: Int, b: Int): Int { val l = Lit(a); return l.v + (if (b > 0) 1 else 0) }
fun members(a: Int, b: Int): Long { val p = Pt(a, b); val q = p.flip(); return p.sum + q.dist(Pt(0, 0)) + (if (q == Pt(b, a)) 1L else 0L) }
fun extension(a: Int, b: Int): Int { val p = Pt(a, b).scaled(2).scaled(a); return p.x - p.y }
fun requireNull(a: Int, b: Int): Int { val x: In? = if (a > 0) In(a, b) else null; require(x != null); val y = x.b; check(y != null); return y + x.a }
fun errorCall(a: Int, b: Int): Int { val k = kindOf(a); if (k == null) error("none"); return if (k == Kind.B) b else 0 }
fun bangs(a: Int, b: Int): Int { val x: In? = if (a != 0) In(a, if (b > 0) b else null) else null; return x!!.b!! }
fun optEq(a: Int, b: Int): Int { val x: Pt? = if (a > 0) Pt(a, b) else null; val y: Pt? = if (b > 0) Pt(b, a) else null; return (if (x == y) 1 else 0) + (if (x == Pt(1, 1)) 10 else 0) + (if (y != null && x != y) 100 else 0) }
fun shadowing(a: Int, b: Int): Int { val x: In? = if (a > 0) In(a, null) else null; var y: In? = x; if (b > 0) y = In(b, 1); if (y == null) return 0; val z = y; y = null; return z.a + (if (y == null) 1 else 2) }
