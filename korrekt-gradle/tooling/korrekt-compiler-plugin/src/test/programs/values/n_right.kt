package bank.core
import korrekt.*

// Narrowing that Kotlin and the JVM know: nothing here fails.
sealed class Shape
data class Circle(val r: Int) : Shape()
data class Rect(val w: Int, val h: Int) : Shape()
data object Dot : Shape()
data class Node(val v: Int, val next: Node?)

fun left(x: Int?): Int { ensures { r: Int -> x == null || r == x }; if (x == null) return 0; return x }
fun leftBang(x: Int?): Int { if (x == null) return 0; return x!! }
fun both(x: Int?, y: Int?): Long { if (x == null || y == null) return 0L; return x.toLong() + y.toLong() }
fun three(x: Int?, y: Int?, z: Int?): Long { if (x == null || y == null || z == null) return 0L; return x.toLong() + y.toLong() + z.toLong() }
fun four(x: Int?, y: Int?, z: Int?, w: Int?): Long { if (x == null || y == null || z == null || w == null) return 0L; return x.toLong() + y.toLong() + z.toLong() + w.toLong() }
fun mixed(x: Int?, c: Boolean): Int { if (x == null || c) return 0; return x }
fun alias(x: Int?): Int { val y = x; if (y == null) return 0; return x!! }
fun inElse(x: Int?): Int { return if (x == null) 0 else x }
fun inThen(x: Int?): Int { return if (x != null) x else 0 }
fun whenNull(x: Int?): Int { return when (x) { null -> 0; else -> x } }
fun path(a: Node): Int { if (a.next == null) return 0; return a.next.v }
fun pathTwo(a: Node): Int { if (a.next == null) return 0; if (a.next.next == null) return 1; return a.next.next.v }
fun pathBang(a: Node): Int { requires { a.next != null }; val x = a.next!!.v; return a.next!!.v + (x - x) }
fun pathOr(a: Node, b: Node): Int { if (a.next == null || b.next == null) return 0; return if (a.next.v == b.next.v) 1 else 2 }
fun walk(a: Node?): Int { ensures { r: Int -> r >= 0 }; if (a == null) return 0; val n = a.next; if (n == null) return 1; return 2 }
fun isCircle(s: Shape): Int { ensures { r: Int -> r >= 0 || s !is Circle }; if (s !is Circle) return 0; return s.r }
fun circleOrRect(s: Shape): Int { if (s is Circle) return s.r; if (s is Rect) return s.w; return 0 }
fun whenShape(s: Shape): Int { return when (s) { is Circle -> s.r; is Rect -> s.h; Dot -> 0 } }
fun whenElse(s: Shape): Int { return when (s) { is Rect -> s.h; else -> 0 } }
fun eqObj(s: Shape): Int { ensures { r: Int -> (r == 1) == (s == Dot) }; return if (s == Dot) 1 else 0 }
fun notDot(s: Shape): Int { ensures { r: Int -> (r == 1) == (s != Dot) }; return if (s != Dot) 1 else 0 }
fun twoTests(s: Shape, t: Shape): Int { if (s !is Circle) return 0; if (t !is Rect) return 1; return s.r - s.r + t.w - t.w }
fun inCond(s: Shape): Boolean { ensures { r: Boolean -> r == (s is Circle && s.r > 0) }; return s is Circle && s.r > 0 }
fun inCondOr(x: Int?): Boolean { ensures { r: Boolean -> r == (x == null || x > 0) }; return x == null || x > 0 }
fun nullThenCase(s: Shape?): Int { if (s == null) return 0; return when (s) { is Circle -> 1; is Rect -> 2; Dot -> 3 } }
fun valOfCase(s: Shape): Int { if (s !is Rect) return 0; val w = s.w; val h = s.h; return if (w == h) 1 else 2 }
fun same(s: Shape): Shape { ensures { r: Shape -> r == s }; return when (s) { is Circle -> Circle(s.r); is Rect -> Rect(s.w, s.h); Dot -> Dot } }
fun sameBad(s: Shape): Shape { ensures { r: Shape -> r == s }; return when (s) { is Circle -> Circle(s.r); is Rect -> Rect(s.h, s.w); Dot -> Dot } }
