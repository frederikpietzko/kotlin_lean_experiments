package bank.core
import korrekt.*

enum class Color { RED, GREEN, BLUE }
data class Point(val x: Int, val y: Int)
data class Range(val low: Int, val high: Int) { init { require(low <= high) } }
sealed class Shape
data class Circle(val r: Int) : Shape()
data class Rect(val w: Int, val h: Int) : Shape()
data object Dot : Shape()
data class Node(val v: Int, val next: Node?)
data class Box(val p: Point?, val c: Color, val s: String)

fun count(l: Node?): Int { decreases { l }; if (l == null) return 0; val r = count(l.next); return if (r > 1000) r else r + 1 }
fun total(l: Node?): Long { decreases { l }; if (l == null) return 0L; val s = total(l.next); return if (s > 1000000L || s < -1000000L) s else s + l.v.toLong() }
fun keepCount(l: Node?): Int { return count(l) }
fun keepTotal(l: Node?): Long { return total(l) }

fun enumWhen(a: Int, b: Int): Int { val c = if (a < 0) Color.RED else if (a == 0) Color.GREEN else Color.BLUE; return when (c) { Color.RED -> 1; Color.GREEN -> if (b > 0) 2 else 3; Color.BLUE -> 4 } }
fun enumEq(a: Int, b: Int): Boolean { val c = if (a < 0) Color.RED else Color.BLUE; val d = if (b < 0) Color.RED else Color.GREEN; return c == d }
fun enumNe(a: Int, b: Int): Boolean { val c = if (a < 0) Color.RED else Color.BLUE; val d = if (b < 0) Color.RED else Color.BLUE; return c != d }
fun enumNull(a: Int, b: Int): Int { val c: Color? = if (a < 0) null else if (a == 0) Color.GREEN else Color.BLUE; val d: Color? = if (b < 0) null else Color.GREEN; return if (c == d) 1 else if (c == null) 2 else if (c == Color.BLUE) 3 else 4 }
fun dataEq(a: Int, b: Int): Boolean { return Point(a, b) == Point(b, a) }
fun dataCopy(a: Int, b: Int): Int { val p = Point(a, b); val q = p.copy(y = a); return if (q == Point(a, a)) q.x else -7 }
fun dataNested(a: Int, b: Int): Int { val x = Box(if (a > 0) Point(a, b) else null, Color.RED, "s"); val p = x.p; return if (p == null) -1 else p.y }
fun dataBoxEq(a: Int, b: Int): Boolean { val x = Box(if (a > 0) Point(a, b) else null, Color.RED, "s"); val y = Box(if (b > 0) Point(b, b) else null, if (a == 1) Color.RED else Color.BLUE, if (b == 5) "t" else "s"); return x == y }
fun strEq(a: Int, b: Int): Boolean { val s = if (a > 0) "pos" else "neg"; val t = if (b > 0) "pos" else "other"; return s == t }
fun strNull(a: Int, b: Int): Int { val s: String? = if (a > 0) "x" else null; val t: String? = if (b > 0) "x" else if (b == 0) "y" else null; return if (s == t) 1 else if (s == null) 2 else 3 }
fun initOk(a: Int, b: Int): Int { val r = Range(a, b); return r.high }
fun initCopy(a: Int, b: Int): Int { val r = Range(0, 2); val s = r.copy(low = a, high = b); return s.low }
fun shapeWhen(a: Int, b: Int): Int { val s: Shape = if (a < 0) Dot else if (a == 0) Circle(b) else Rect(a, b); return when (s) { is Circle -> s.r; is Rect -> s.w; Dot -> -100 } }
fun shapeIs(a: Int, b: Int): Boolean { val s: Shape = if (a < 0) Dot else if (a == 0) Circle(b) else Rect(a, b); return s is Rect || s == Dot && b > 0 }
fun shapeEarly(a: Int, b: Int): Int { val s: Shape = if (a < b) Circle(a) else Rect(a, b); if (s !is Circle) return -1; return s.r }
fun shapeEq(a: Int, b: Int): Boolean { val s: Shape = if (a < 0) Dot else Circle(a); val t: Shape = if (b < 0) Dot else if (b == 0) Rect(1, 2) else Circle(b); return s == t }
fun shapeSmart(a: Int, b: Int): Int { val s: Shape = if (a < 0) Dot else if (a == 0) Circle(b) else Rect(a, b); return if (s is Circle) s.r else if (s is Rect) s.h else 77 }
fun shapeNot(a: Int, b: Int): Int { val s: Shape = if (a < 0) Dot else if (a == 0) Circle(b) else Rect(a, b); return if (s !is Rect) 5 else s.w }
fun shapeNull(a: Int, b: Int): Int { val s: Shape? = if (a < 0) null else if (a == 0) Circle(b) else Dot; if (s == null) return -9; return when (s) { is Circle -> s.r; is Rect -> 8; Dot -> 9 } }
fun nullElvis(a: Int, b: Int): Int { val x: Int? = if (a > 0) a else null; return x ?: b }
fun nullBang(a: Int, b: Int): Int { val x: Int? = if (a > b) a else null; return x!! }
fun nullTwo(a: Int, b: Int): Long { val x: Int? = if (a > 0) a else null; val y: Int? = if (b > 0) b else null; if (x == null || y == null) return -1L; return x.toLong() + y.toLong() }
fun nullVar(a: Int, b: Int): Int { var x: Int? = if (a > 0) a else null; if (x == null) x = b; return x }
fun nullEq(a: Int, b: Int): Boolean { val x: Int? = if (a > 0) a else null; val y: Int? = if (b > 1) b else null; return x == y }
fun nullEqNum(a: Int, b: Int): Boolean { val x: Int? = if (a > 0) a else null; return x == b }
fun whenNull(a: Int, b: Int): Int { val x: Int? = if (a == b) null else a; return when (x) { null -> -5; else -> x } }
fun listLen(a: Int, b: Int): Int { val l = if (a > 0) Node(a, if (b > 0) Node(b, null) else null) else null; return count(l) }
fun listSum(a: Int, b: Int): Long { return total(Node(a, Node(b, Node(a, null)))) }
fun pathNull(a: Int, b: Int): Int { val n = Node(a, if (b > 0) Node(b, null) else null); if (n.next == null) return -1; return n.next.v }
fun pathBang(a: Int, b: Int): Int { val n = Node(a, if (b > 0) Node(b, null) else null); return n.next!!.v }
fun copyCase(a: Int, b: Int): Int { val c = Circle(a); val d = c.copy(r = b); return if (d == Circle(b) && c.r == a) 1 else 0 }
fun unitVal(a: Int, b: Int): Boolean { val u = Unit; val v = if (a > b) Unit else u; return u == v }
fun longNull(a: Int, b: Int): Long { val x: Long? = if (a > 0) a.toLong() else null; return if (x == null) b.toLong() else x }
fun boolNull(a: Int, b: Int): Boolean { val x: Boolean? = if (a > 0) (b > 0) else null; return x ?: (a == b) }
