package bank.core
import korrekt.*

// Objects as measures of recursive functions: the claim is that the argument of the
// recursive call is smaller. Names ending with Fails have a call whose argument is not smaller; `other` and `keepList` have one that is
// smaller, and neither backend finds that; `skip` is proved here and not by the Lean backend (a known difference).
data class Link(val value: Int, val next: Link?)
data class Holder(val link: Link?, val n: Int)
data class Both(val list: Link?, val next: Both?)
data class Range(val low: Int, val high: Int)
sealed interface Tree
data object Leaf : Tree
data class Node(val left: Tree, val right: Tree) : Tree
sealed interface Sh
data class Ci(val h: Holder) : Sh
data object No : Sh
sealed interface Tr
data object Lf : Tr
data class Nd(val left: Tr, val right: Tr, val h: Holder) : Tr

fun count(h: Holder): Int { decreases { h }; return if (h.link != null) count(Holder(h.link.next, h.n)) else 0 }
fun other(p: Both): Int { decreases { p }; return if (p.list != null) other(Both(p.list.next, p.next)) else 0 }
fun ownFails(p: Both, big: Link): Int { decreases { p }; return if (p.next != null) ownFails(Both(big, p.next.next), big) else 0 }
fun dropTwo(p: Both): Int { decreases { p }; return if (p.next != null) dropTwo(Both(null, p.next.next)) else 0 }
fun keepList(p: Both): Int { decreases { p }; return if (p.next != null) keepList(Both(p.list, p.next.next)) else 0 }
fun walkBoth(p: Both): Int { decreases { p }; return if (p.next != null) walkBoth(p.next) else 0 }
fun skip(l: Link): Int { decreases { l }; return if (l.next != null) skip(Link(0, l.next.next)) else 0 }
fun walkFails(r: Range): Int { decreases { r }; return if (r.low < r.high) walkFails(Range(r.low + 1, r.high)) else 0 }
fun nodes(t: Tree): Int { decreases { t }; if (t !is Node) return 0; val a = nodes(t.left); val b = nodes(t.right); return if (a > b) a else b }
fun nodesAnyFails(t: Tree, u: Tree): Int { decreases { t }; if (t !is Node) return 0; return nodesAnyFails(u, t.left) }
fun shrink(s: Sh): Int { decreases { s }; return if (s is Ci && s.h.link != null) shrink(Ci(Holder(s.h.link.next, s.h.n))) else 0 }
fun otherTr(t: Tr): Int { decreases { t }; return if (t is Nd && t.h.link != null) otherTr(Nd(t.left, t.right, Holder(t.h.link.next, t.h.n))) else 0 }
fun ownTrFails(t: Tr, big: Holder): Int { decreases { t }; if (t !is Nd) return 0; val l = t.left; if (l !is Nd) return 0; return ownTrFails(Nd(l.left, l.right, big), big) }
