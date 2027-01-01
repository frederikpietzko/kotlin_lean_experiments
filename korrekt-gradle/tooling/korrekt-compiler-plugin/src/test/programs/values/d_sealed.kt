package bank.core
import korrekt.*

sealed class Shape
data class Circle(val r: Int) : Shape() { init { require(r >= 0) } }
data class Rect(val w: Int, val h: Int) : Shape()
data object Dot : Shape()

fun circle(): Shape { ensures { s: Shape -> s is Circle }; return Circle(1) }
fun circleBad(): Shape { ensures { s: Shape -> s is Rect }; return Circle(1) }
fun circleNeg(): Shape { return Circle(-1) }
fun dot(): Shape { ensures { s: Shape -> s == Dot }; return Dot }
fun dotBad(): Shape { ensures { s: Shape -> s != Dot }; return Dot }
fun isDot(s: Shape): Boolean { ensures { r: Boolean -> r == (s is Dot) }; return s == Dot }
fun kind(s: Shape): Int { ensures { r: Int -> (r == 1) == (s is Circle) }; return when (s) { is Circle -> 1; is Rect -> 2; Dot -> 3 } }
fun kindBad(s: Shape): Int { ensures { r: Int -> r == 1 }; return when (s) { is Circle -> 1; is Rect -> 2; Dot -> 3 } }
fun size(s: Shape): Int { ensures { r: Int -> r >= 0 || s is Rect }; return when (s) { is Circle -> s.r; is Rect -> s.w; is Dot -> 0 } }
fun sizeBad(s: Shape): Int { ensures { r: Int -> r >= 0 }; return when (s) { is Circle -> s.r; is Rect -> s.w; is Dot -> 0 } }
fun radius(s: Shape): Int { requires { s is Circle }; ensures { r: Int -> r >= 0 }; return if (s is Circle) s.r else -1 }
fun early(s: Shape): Int { ensures { r: Int -> r >= 0 }; if (s !is Circle) return 0; return s.r }
fun earlyBad(s: Shape): Int { ensures { r: Int -> r > 0 }; if (s !is Circle) return 1; return s.r }
fun notIs(s: Shape): Int { ensures { r: Int -> r >= 0 }; return if (s !is Circle) 0 else s.r }
fun ifIs(s: Shape): Int { ensures { r: Int -> (s is Rect) == (r == 1) }; return if (s is Rect) 1 else 0 }
fun grow(c: Circle): Circle { requires { c.r < 100 }; ensures { r: Circle -> r.r == c.r + 1 }; return Circle(c.r + 1) }
fun growBad(c: Circle): Circle { ensures { r: Circle -> r.r == c.r - 1 }; requires { c.r > -100 }; return Circle(c.r - 1) }
fun area(s: Shape): Long {
    ensures { r: Long -> r >= 0L || s is Rect }
    return when (s) { is Circle -> 3L * s.r.toLong() * s.r.toLong(); is Rect -> s.w.toLong() * s.h.toLong(); Dot -> 0L }
}
fun twoWhen(s: Shape, t: Shape): Int {
    ensures { r: Int -> r == 2 || !(s is Dot && t is Dot) }
    return when (s) { is Dot -> when (t) { is Dot -> 2; else -> 1 }; else -> 0 }
}
fun propClause(s: Shape): Boolean { requires { s is Circle }; ensures { r: Boolean -> r }; return radius(s) >= 0 }
fun circleR(c: Circle): Int { ensures { r: Int -> r == c.r && r >= 0 }; return c.r }
fun circleRBad(c: Circle): Int { ensures { r: Int -> r > 0 }; return c.r }
fun asShape(c: Circle): Shape { ensures { s: Shape -> s is Circle }; return c }
fun eqShape(a: Shape, b: Shape): Boolean { ensures { r: Boolean -> r == (a == b) }; return a == b }
fun eqShapeBad(a: Shape, b: Shape): Boolean { ensures { r: Boolean -> r == (a is Dot && b is Dot) }; return a == b }
