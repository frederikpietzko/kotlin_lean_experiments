package bank.core
import korrekt.*

// Recursion behind a narrowed local: the Lean backend ends with an internal error here ("Could not prove ... to be monotone in its
// recursive calls"), so there is no Lean verdict to compare with. What is true is what the JVM does.
data class Node(val v: Int, val next: Node?)
sealed class Tree
data object Leaf : Tree()
data class Fork(val left: Tree, val v: Int, val right: Tree) : Tree()

fun nonNull(l: Node): Int { ensures { r: Int -> r >= 1 }; decreases { l }; val n = l.next; if (n == null) return 1; val r = nonNull(n); return if (r == Int.MAX_VALUE) r else r + 1 }
fun nonNullThree(): Int { ensures { r: Int -> r == 3 }; return nonNull(Node(1, Node(2, Node(3, null)))) }
fun last(l: Node): Int { decreases { l }; val n = l.next; return if (n == null) l.v else last(n) }
fun lastOf(): Int { ensures { r: Int -> r == 7 }; return last(Node(1, Node(2, Node(7, null)))) }
fun lastOfBad(): Int { ensures { r: Int -> r == 2 }; return last(Node(1, Node(2, Node(7, null)))) }
fun leftmost(t: Fork): Int { decreases { t }; val l = t.left; return if (l is Fork) leftmost(l) else t.v }
fun leftmostOf(): Int { ensures { r: Int -> r == 3 }; return leftmost(Fork(Fork(Fork(Leaf, 3, Leaf), 2, Leaf), 1, Leaf)) }
fun leftmostOfBad(): Int { ensures { r: Int -> r == 1 }; return leftmost(Fork(Fork(Fork(Leaf, 3, Leaf), 2, Leaf), 1, Leaf)) }
// The same with the size as the only claim (a_size.kt): every recursive call must be shown to get smaller.
fun next(x: Node): Int { decreases { x }; val n = x.next; return if (n == null) 0 else next(n) }
fun two(x: Node?): Int { decreases { x }; if (x == null) return 0; val n = x.next; if (n == null) return 1; return two(n.next) }
fun rebuilt(x: Node?): Int { decreases { x }; if (x == null) return 0; val n = x.next; if (n == null) return 1; return rebuilt(Node(5, n.next)) }
fun rebuiltFails(x: Node?): Int { decreases { x }; if (x == null) return 0; val n = x.next; if (n == null) return 1; return rebuiltFails(Node(5, n)) }
fun twoFails(x: Node?, y: Node?): Int { decreases { x }; if (x == null) return 0; val n = x.next; if (n == null) return 1; return twoFails(y, n.next) }
