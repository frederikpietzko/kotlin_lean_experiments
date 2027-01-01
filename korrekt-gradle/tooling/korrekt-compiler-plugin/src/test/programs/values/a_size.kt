package bank.core
import korrekt.*

// The sizes of values as measures of recursive functions: the claim is that the measure gets smaller.
// Every function whose name ends with Fails has a recursive call whose argument is not known to be smaller.
data class Node(val value: Int, val next: Node?)
sealed interface Tree
data class Leaf(val v: Int) : Tree
data class Fork(val left: Tree, val right: Tree?) : Tree
data object Stump : Tree

fun unknownFails(x: Node, y: Node): Int { decreases { x }; return unknownFails(y, x) }
fun equalFails(x: Node): Int { decreases { x }; return equalFails(Node(x.value, x.next)) }
fun growFails(x: Node): Int { decreases { x }; return growFails(Node(0, x)) }
fun otherTreeFails(t: Tree, u: Tree): Int { decreases { t }; return if (t is Fork) otherTreeFails(u, t.left) else 0 }
fun sameTreeFails(t: Tree): Int { decreases { t }; return if (t is Fork) sameTreeFails(Fork(t.left, t.right)) else 0 }
fun optFails(x: Node?): Int { decreases { x }; return if (x == null) 0 else optFails(Node(1, x.next)) }
fun nullGrowFails(x: Node?): Int { decreases { x }; return if (x == null) nullGrowFails(Node(1, null)) else 0 }

fun next(x: Node): Int { decreases { x }; return if (x.next == null) 0 else next(x.next) }
fun nextOpt(x: Node?): Int { decreases { x }; return if (x == null) 0 else nextOpt(x.next) }
fun two(x: Node?): Int { decreases { x }; if (x == null) return 0; if (x.next == null) return 1; return two(x.next.next) }
fun left(t: Tree): Int { decreases { t }; return if (t is Fork) left(t.left) else 0 }
fun right(t: Tree): Int { decreases { t }; if (t !is Fork) return 0; val r = t.right; return if (r == null) 1 else right(r) }
fun both(t: Tree): Int { decreases { t }; return when (t) { is Leaf -> 1; is Fork -> { val a = both(t.left); val r = t.right; val b = if (r == null) 0 else both(r); if (a > b) a else b }; Stump -> 0 } }
fun rebuilt(x: Node?): Int { decreases { x }; if (x == null) return 0; if (x.next == null) return 1; return rebuilt(Node(5, x.next.next)) }
