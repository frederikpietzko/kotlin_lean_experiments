package bank.core
import korrekt.*

// Narrowing that must NOT happen: every function here has a check that fails on the JVM for some input.
sealed class Shape
data class Circle(val r: Int) : Shape()
data class Rect(val w: Int, val h: Int) : Shape()
data object Dot : Shape()
data class Node(val v: Int, val next: Node?)

fun touch(x: Int): Int { return x }

// the branch does not leave
fun notLeft(x: Int?): Int { if (x == null) { touch(1) }; return x!! }
// the test is the other way round
fun otherWay(x: Int?): Int { if (x != null) return 0; return x!! }
// only one of the two is known
fun andNotOr(x: Int?, c: Boolean): Int { if (x == null && c) return 0; return x!! }
// the narrowing of one branch is not known in the other
fun otherBranch(x: Int?, c: Boolean): Int { val y = if (c) { if (x == null) return 0; x } else 1; return x!! + (y - y) }
// behind the branch, the narrowing of the inside is gone
fun behindBranch(x: Int?, c: Boolean): Int { if (c) { if (x == null) return 0 }; return x!! }
// a var is never narrowed: it is another value later
fun varChanged(x: Int?, z: Int?): Int { var y = x; if (y == null) return 0; y = z; return y!! }
// a var that was checked, then assigned
fun varChecked(x: Int?, z: Int?): Int { var y = x; val a = y!!; y = z; return y!! + (a - a) }
// a property of a var's value: checked for one value, read from another
fun pathOfVar(a: Node, b: Node): Int { var n = a; if (n.next == null) return 0; n = b; return n.next!!.v }
fun pathOfVarChecked(a: Node, b: Node): Int { var n = a; val first = n.next!!.v; n = b; return n.next!!.v + (first - first) }
// two different values with the same shape of path
fun otherPath(a: Node, b: Node): Int { if (a.next == null) return 0; return b.next!!.v }
// the null check of one branch is not known behind it
fun checkInBranch(a: Node, c: Boolean): Int { if (c) { val x = a.next!!.v; touch(x) }; return a.next!!.v }
// the null check in the right side of && is not known behind it
fun checkInAnd(a: Node, c: Boolean): Int { val ok = c && a.next!!.v > 0; return if (ok) 1 else a.next!!.v }
// one level is known, the next is not
fun oneLevel(a: Node): Int { if (a.next == null) return 0; return a.next.next!!.v }
// a case that was excluded is not the other case
fun notCircle(s: Shape): Int { if (s is Circle) return 0; return if (s is Rect) 1 else if (s == Dot) 2 else 3 }
fun notCircleBad(s: Shape): Int { ensures { r: Int -> r == 1 }; if (s is Circle) return 0; return if (s is Rect) 1 else 2 }
// the test for a case in a branch that does not leave
fun caseNotLeft(s: Shape): Int { ensures { r: Int -> r == 1 }; if (s !is Circle) { touch(1) }; return if (s is Circle) 1 else 2 }
// what an earlier value was says nothing about this one
fun otherShape(s: Shape, t: Shape): Int { ensures { r: Int -> r == 1 }; if (s !is Circle) return 1; return if (t is Circle) 1 else 2 }
// shadowing: the inner name is another value
fun shadow(x: Int?, y: Int?, c: Boolean): Int { if (x == null) return 0; if (c) { val x = y; return x!! }; return x }
