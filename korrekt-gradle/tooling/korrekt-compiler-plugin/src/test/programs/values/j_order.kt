package bank.core
import korrekt.*

// Point checks against the JVM for the order in which Kotlin evaluates what a value is made of: the arguments of a
// constructor and of copy in the order in which they are WRITTEN, also when they are named in another order than the parameters;
// the receiver before the arguments; the left side of == before the right one. Every function changes a variable on the way, so
// another order gives another value. `x++` can overflow, so every function has a failed check `overflow`: that is right, and the
// points are proved behind it. initNamed and copyInit throw for every pair (their init check fails).
enum class Color { RED, GREEN, BLUE }
data class P(val u: Int, val v: Int)
data class R(val low: Int, val high: Int) { init { require(low <= high) } }
data class Q(val p: P, val q: P?)
data class D(val a: Int = 1, val b: Int = 2, val c: Int = 3)
sealed class Sh
data class Ci(val r: Int) : Sh()
data class Re(val w: Int, val h: Int) : Sh()
data object Dot : Sh()

fun mk(u: Int, v: Int): P { return P(u, v) }

fun consOrder(a: Int, b: Int): Int { var x = a; val p = P(x++, x++); return p.u * 100 + p.v * 10 + x }
fun consNamed(a: Int, b: Int): Int { var x = a; val p = P(v = x++, u = x++); return p.u * 100 + p.v * 10 + x }
fun consNamed2(a: Int, b: Int): Int { var x = a; var y = b; val p = P(v = x + y++, u = y + x++); return p.u * 100 + p.v * 10 + x + y }
fun copyNamed(a: Int, b: Int): Int { var x = a; val p = P(b, b).copy(v = x++, u = x++); return p.u * 100 + p.v * 10 + x }
fun copyOne(a: Int, b: Int): Int { var x = a; val p = P(x++, x++).copy(v = x++); return p.u * 100 + p.v * 10 + x }
fun copyRecv(a: Int, b: Int): Int { var x = a; val p = P(x, b); val q = p.copy(u = ++x); return q.u * 100 + q.v * 10 + p.u }
fun callNamed(a: Int, b: Int): Int { var x = a; val p = mk(v = x++, u = x++); return p.u * 100 + p.v * 10 + x }
fun defaults(a: Int, b: Int): Int { var x = a; val d = D(c = x++, a = x++); return d.a * 100 + d.b * 10 + d.c }
fun defaults2(a: Int, b: Int): Int { var x = a; val d = D(b = x++); val e = d.copy(a = x++, c = b); return e.a * 100 + e.b * 10 + e.c + x }
fun nested(a: Int, b: Int): Int { var x = a; val q = Q(P(x++, x), if (b > 0) P(x, x++) else null); val o = q.q; return q.p.u * 1000 + q.p.v * 100 + (if (o == null) 7 else o.u * 10 + o.v) + x }
fun nestedNamed(a: Int, b: Int): Int { var x = a; val q = Q(q = P(x++, x), p = P(x, x++)); val o = q.q; return q.p.u * 1000 + q.p.v * 100 + (if (o == null) 7 else o.u * 10 + o.v) + x }
fun recvOrder(a: Int, b: Int): Int { var x = a; return P(x++, x++).u * 10 + x }
fun eqOrder(a: Int, b: Int): Boolean { var x = a; return P(x++, b) == P(x++, b) }
fun eqOrder2(a: Int, b: Int): Boolean { var x = a; return P(x++, b) == P(x, b + (x - a - 1)) }
fun eqOrder3(a: Int, b: Int): Int { var x = a; val same = P(x, b) == P(x++, b); return if (same) x else -x }
fun initOrder(a: Int, b: Int): Int { var x = a; val r = R(x++, x++); return r.low * 10 + r.high }
fun initNamed(a: Int, b: Int): Int { var x = a; val r = R(high = x++, low = x++); return r.low * 10 + r.high }
fun initNamedOk(a: Int, b: Int): Int { var x = a; val r = R(high = x--, low = x--); return r.low * 10 + r.high }
fun caseOrder(a: Int, b: Int): Int { var x = a; val s: Sh = if (b > 0) Re(h = x++, w = x++) else if (b == 0) Ci(x++) else Dot; return when (s) { is Ci -> s.r + x; is Re -> s.w * 100 + s.h * 10 + x; Dot -> x } }
fun nullOrder(a: Int, b: Int): Int { var x = a; val y: Int? = if (x++ > 0) x else null; return (if (y == null) -1 else y * 10) + x }
fun enumOrder(a: Int, b: Int): Int { var x = a; val c = if (x++ > 0) Color.RED else if (x++ > 0) Color.GREEN else Color.BLUE; return when (c) { Color.RED -> x; Color.GREEN -> x * 10; Color.BLUE -> x * 100 } }
fun stringOrder(a: Int, b: Int): Boolean { var x = a; val s = if (x++ > 0) "p" else "n"; val t = if (x++ > 1) "p" else "n"; return s == t }
fun copyInit(a: Int, b: Int): Int { var x = a; val r = R(0, 5).copy(high = x++, low = x++); return r.low * 10 + r.high }
fun condCons(a: Int, b: Int): Int { var x = a; val p = if (b > 0) P(u = x++, v = x) else P(v = x++, u = x); return p.u * 100 + p.v * 10 + x }
