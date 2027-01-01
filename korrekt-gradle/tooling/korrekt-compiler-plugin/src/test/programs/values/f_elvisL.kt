package f.elvisl
import korrekt.*

// The forms of f_elvis.kt that the Lean translator writes Lean for, so that both backends can be compared function by function.
data class Flag(val on: Boolean, val maybe: Boolean?)
data class Link(val v: Int, val next: Link?)

fun el1T(x: Link, d: Link): Int { ensures { r: Int -> (x.next ?: d) == d || r == 1 }; return if (x.next == null) 0 else 1 }
// W: Link(1, Link(2, null)).let { x -> (x.next ?: Link(3, null)) == Link(3, null) }
fun el1F(x: Link, d: Link): Int { ensures { r: Int -> (x.next ?: d) == d }; return 0 }
fun el6T(f: Flag): Boolean { ensures { r: Boolean -> r == (f.maybe ?: false) }; val m = f.maybe; return if (m == null) false else m }
// W: Flag(true, null).let { f -> (f.maybe == null) == (f.maybe ?: false) }
fun el6F(f: Flag): Boolean { ensures { r: Boolean -> r == (f.maybe ?: false) }; return f.maybe == null }
fun el8T(f: Flag): Int { ensures { r: Int -> (f.maybe ?: false) || r == 0 }; val m = f.maybe; return if (m == null || !m) 0 else 1 }
// W: Flag(true, true).let { f -> !(f.maybe ?: false) }
fun el8F(f: Flag): Int { ensures { r: Int -> !(f.maybe ?: false) }; return 0 }
fun orSelf(x: Link, d: Link): Link { return x.next ?: d }
fun vOr(x: Link?): Int { return x?.v ?: -1 }
fun use2T(x: Link, d: Link): Int { ensures { r: Int -> x.next != null || r == d.v }; return orSelf(x, d).v }
// W: use2F(Link(1, Link(2, null)), Link(3, null)) == 3
fun use2F(x: Link, d: Link): Int { ensures { r: Int -> r == d.v }; return orSelf(x, d).v }
fun use4N(x: Link?): Int { ensures { r: Int -> x != null || r == -1 }; return vOr(x) }
