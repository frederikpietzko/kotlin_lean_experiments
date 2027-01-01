package f.elvis
import korrekt.*

// `?:` and safe calls whose value is an object or a Boolean, in clauses and in functions of one `return` (their value is read as
// a clause). In the tree of this compiler the other side of `?:` reads its variable with the type that may be null, and without
// a cast. f_safeelvis.kt and f_safenull.kt have the forms next to these. Each of the forms here once ended the whole file with
// `internal error: the generated Viper does not check` (or with a message that called itself an internal error), also where the
// Lean backend proves the function (el1T, el6T, el8T, orSelf).
data class Box(val v: Int)
data class Flag(val on: Boolean, val maybe: Boolean?)
data class Link(val v: Int, val next: Link?)
sealed interface Sh
data class Ci(val r: Int) : Sh
data object Dot : Sh
fun mb(a: Int): Box? { return if (a > 0) Box(a) else null }
fun ww(b: Box): Int { return b.v }

fun el1T(x: Link, d: Link): Int { ensures { r: Int -> (x.next ?: d) == d || r == 1 }; return if (x.next == null) 0 else 1 }
// W: Link(1, Link(2, null)).let { x -> (x.next ?: Link(3, null)) == Link(3, null) }
fun el1F(x: Link, d: Link): Int { ensures { r: Int -> (x.next ?: d) == d }; return 0 }
fun el2T(x: Link?, d: Link): Int { ensures { r: Int -> (x?.next ?: d) == d || r == 1 }; return if (x == null || x.next == null) 0 else 1 }
// W: Link(1, Link(2, null)).let { x -> (x?.next ?: Link(3, null)) == Link(3, null) }
fun el2F(x: Link?, d: Link): Int { ensures { r: Int -> (x?.next ?: d) == d }; return 0 }
fun el3T(x: Link?, e: Link?): Int { ensures { r: Int -> (x?.next ?: e) == e || r == 1 }; return if (x == null || x.next == null) 0 else 1 }
// W: Link(1, Link(2, null)).let { x -> (x?.next ?: null) == null }
fun el3F(x: Link?, e: Link?): Int { ensures { r: Int -> (x?.next ?: e) == null }; return 0 }
fun el5T(a: Int): Int { ensures { r: Int -> ww(mb(a) ?: Box(1)) == r }; val b = mb(a); return if (b == null) 1 else b.v }
// W: ww(mb(5) ?: Box(1)) == 1
fun el5F(a: Int): Int { ensures { r: Int -> ww(mb(a) ?: Box(1)) == 1 }; return 1 }
fun el6T(f: Flag): Boolean { ensures { r: Boolean -> r == (f.maybe ?: false) }; val m = f.maybe; return if (m == null) false else m }
// W: Flag(true, null).let { f -> (f.maybe == null) == (f.maybe ?: false) }
fun el6F(f: Flag): Boolean { ensures { r: Boolean -> r == (f.maybe ?: false) }; return f.maybe == null }
fun el7T(f: Flag?): Boolean { ensures { r: Boolean -> r == (f?.on ?: false) }; return if (f == null) false else f.on }
// W: Flag(false, null).let { f -> f?.on ?: true }
fun el7F(f: Flag?): Boolean { ensures { r: Boolean -> f?.on ?: true }; return true }
fun el8T(f: Flag): Int { ensures { r: Int -> (f.maybe ?: false) || r == 0 }; val m = f.maybe; return if (m == null || !m) 0 else 1 }
// W: Flag(true, true).let { f -> !(f.maybe ?: false) }
fun el8F(f: Flag): Int { ensures { r: Int -> !(f.maybe ?: false) }; return 0 }
fun el9T(a: Int, x: Link?): Int { ensures { r: Int -> ((if (a > 0) null else x) == null) || r == 0 }; return if (a > 0 || x == null) 1 else 0 }
// W: (if (0 > 0) null else Link(1, null)) == null
fun el9F(a: Int, x: Link?): Int { ensures { r: Int -> (if (a > 0) null else x) == null }; return 0 }
fun el16T(x: Link?): Int { ensures { r: Int -> x?.next?.v == null || r == 1 }; val n = x?.next; return if (n == null) 0 else 1 }
// W: Link(1, Link(2, null)).let { x -> x?.next?.v == null }
fun el16F(x: Link?): Int { ensures { r: Int -> x?.next?.v == null }; return 0 }
fun el18T(x: Link?): Int { ensures { r: Int -> (x?.next ?: x) == null || r == 1 }; return if (x == null) 0 else 1 }
// W: Link(1, null).let { x -> (x?.next ?: x) == null }
fun el18F(x: Link?): Int { ensures { r: Int -> (x?.next ?: x) == null }; return 0 }
fun cp1T(x: Link?, d: Link): Int { ensures { r: Int -> (x ?: d).copy(v = 1).v == 1 }; return 0 }
// W: (null as Link?).let { x -> (x ?: Link(2, null)).copy(v = 1) == Link(2, null) }
fun cp1F(x: Link?, d: Link): Int { ensures { r: Int -> (x ?: d).copy(v = 1) == d }; return 0 }
fun is1T(s: Sh?): Int { ensures { r: Int -> ((s ?: Dot) is Ci) == (r == 1) }; return if (s == null) 0 else if (s is Ci) 1 else 0 }
// W: (null as Sh?).let { s -> (s ?: Dot) is Ci }
fun is1F(s: Sh?): Int { ensures { r: Int -> (s ?: Dot) is Ci }; return 0 }

// One `return` and no `ensures`: callers learn the value, which is the expression read as a clause.
fun nx(x: Link?): Link? { return x?.next }
fun isEnd(x: Link?): Boolean { return x?.next == null }
fun orSelf(x: Link, d: Link): Link { return x.next ?: d }
fun vOr(x: Link?): Int { return x?.v ?: -1 }
fun use1T(x: Link?): Int { ensures { r: Int -> (x != null && x.next != null) || r == 1 }; return if (isEnd(x)) 1 else 0 }
// W: use1F(Link(1, Link(2, null))) == 1
fun use1F(x: Link?): Int { ensures { r: Int -> r == 1 }; return if (isEnd(x)) 1 else 0 }
fun use2T(x: Link, d: Link): Int { ensures { r: Int -> x.next != null || r == d.v }; return orSelf(x, d).v }
// W: use2F(Link(1, Link(2, null)), Link(3, null)) == 3
fun use2F(x: Link, d: Link): Int { ensures { r: Int -> r == d.v }; return orSelf(x, d).v }
fun use3T(x: Link?): Int { ensures { r: Int -> x != null || r == 0 }; return if (nx(x) == null) 0 else 1 }
// W: use3F(Link(1, Link(2, null))) == 0
fun use3F(x: Link?): Int { ensures { r: Int -> r == 0 }; return if (nx(x) == null) 0 else 1 }
// True, and proved by neither backend: `?:` behind a safe call is `not a number` for a clause, so nothing says what vOr returns.
fun use4N(x: Link?): Int { ensures { r: Int -> x != null || r == -1 }; return vOr(x) }
