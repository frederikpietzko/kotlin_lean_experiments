package f.safeelvis
import korrekt.*

// `?:` over a safe call, as a number in a clause. The Lean translator refuses each of these functions with `not a number`: in
// the branch where the receiver is null, the value that `?:` looks at is the constant null.
data class Box(val v: Int)
data class Link(val v: Int, val next: Link?)
fun mb(a: Int): Box? { return if (a > 0) Box(a) else null }

fun safe7T(x: Link?): Int { ensures { r: Int -> r == (x?.v ?: -1) }; return if (x == null) -1 else x.v }
// W: (null as Link?).let { x -> 0 == (x?.v ?: -1) }
fun safe8F(x: Link?): Int { ensures { r: Int -> r == (x?.v ?: -1) }; return if (x == null) 0 else x.v }
fun safe9T(x: Link?): Int { ensures { r: Int -> (x?.next?.v ?: 5) == r }; val n = x?.next; return if (n == null) 5 else n.v }
// W: Link(1, Link(2, null)).let { x -> (x?.next?.v ?: 5) == 5 }
fun safe10F(x: Link?): Int { ensures { r: Int -> (x?.next?.v ?: 5) == 5 }; return 5 }
// W: (mb(0)?.v ?: 1) == 0
fun null4F(a: Int): Int { ensures { r: Int -> a != 0 || (mb(a)?.v ?: 1) == 0 }; return 0 }
fun null4T(a: Int): Int { ensures { r: Int -> a != 0 || (mb(a)?.v ?: 1) == 1 }; return 0 }
