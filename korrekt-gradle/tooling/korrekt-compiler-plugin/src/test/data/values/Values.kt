package bank.core

import korrekt.*

// Conditions as values in contracts, and `==` for classes that contain themselves.

data class P(val on: Boolean, val n: Int)
fun id(b: Boolean, n: Int): Int { ensures { r: Int -> r == (if (b) n else 0) }; return if (b) n else 0 }
fun not(b: Boolean, n: Int): Int { ensures { r: Int -> r == id(!b, n) }; return if (b) 0 else n }
fun less(x: Int, y: Int): Int { ensures { r: Int -> r == id(x < y, 1) }; return if (x < y) 1 else 0 }
fun range(x: Int, y: Int?): P { ensures { r: P -> r == P(x in 1..3 && y != null, 1) }; return P(y != null && x in 1..3, 1) }
fun either(x: Int, y: Int?): P { ensures { r: P -> r == P(!(x == 1 || y == 2), id(!(x == 1), 1)) }; return P(x != 1 && y != 2, if (x == 1) 0 else 1) }
sealed interface S
data class A(val n: Int) : S
data object B : S
fun type(s: S): P { ensures { r: P -> r == P(s is A, id(s !is A, 5)) }; return when (s) { is A -> P(true, 0); B -> P(false, 5) } }
fun before(x: Boolean): P { ensures { r: P -> r == old(P(!x, 0)) }; return P(!x, 0) }
class M(var on: Boolean)
@Exclusive fun M.flip() { ensures { id(on, 3) == id(!old(on), 3) && P(on, 0) == P(old(!on), 0) }; on = !on }
fun twice(b: Boolean): Boolean { ensures { r: Boolean -> r == b }; return flipped(!b) }
fun flipped(b: Boolean): Boolean { ensures { r: Boolean -> r == !b }; return !b }

data class Link(val value: Int, val next: Link?)
data class Holder(val link: Link?, val n: Int)
data class Two(val value: Int, val left: Two?, val right: Two?)
sealed interface Tree
data class Fork(val left: Tree?, val value: Int) : Tree
data object Leaf : Tree
sealed interface Answer
data class Good(val link: Link?) : Answer
data class Bad(val why: Int) : Answer
fun sameLink(a: Link?, b: Link?): Boolean { ensures { r: Boolean -> r == (a == b) }; return a == b }
fun sameHolder(a: Holder, b: Holder): Boolean { ensures { r: Boolean -> !r || a.n == b.n }; return a == b }
fun sameTree(a: Tree, b: Tree): Boolean { ensures { r: Boolean -> r == (a == b) }; return a == b }
fun mirror(t: Two): Two { ensures { r: Two -> r == Two(t.value, t.right, t.left) }; return Two(t.value, t.right, t.left) }
fun answer(l: Link): Answer { ensures { r: Answer -> r is Good && r.link == l }; return Good(l) }

enum class Light { RED, YELLOW, GREEN }
/** Whatever is neither red nor yellow is green. */
fun go(l: Light): Boolean { ensures { r: Boolean -> r == (l == Light.GREEN) }; return l != Light.RED && l != Light.YELLOW }
