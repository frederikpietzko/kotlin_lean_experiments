package bank.core
import korrekt.*

// Point check against the JVM for `null` on a way through an `if`, a `when`, a safe call or `?:`, in code: the Viper backend
// has to prove the value that the JVM computed for every pair of numbers, and to reject every other one. Where the JVM throws
// (`!!` gets to a `null`), the function must have a failed check. These functions are one `return` each and have no `ensures`,
// so the file as it is also asks for their "value of" claims, which are read as clauses.
data class Box(val v: Int)
data class Link(val v: Int, val next: Link?)
enum class Co { R, G }
sealed interface Sh
data class Ci(val r: Int) : Sh
data object Dot : Sh
fun mkL(a: Int): Link? { return if (a > 2) Link(a, Link(a - 1, null)) else if (a > 0) Link(a, null) else null }
fun mkB(a: Int): Box? { return if (a > 0) Box(a) else null }
fun mkI(a: Int): Int? { return if (a > 0) a else null }
fun mkS(a: Int): Sh? { return if (a > 2) Ci(a) else if (a > 0) Dot else null }
fun vv(b: Box?): Int { return if (b == null) 0 else b.v }
fun ww(b: Box): Int { return b.v }

fun bangIf(a: Int, b: Int): Int { return (if (a > 0) Box(b) else null)!!.v }
fun bangIfVal(a: Int, b: Int): Int { val x: Box = (if (a > 0) Box(b) else null)!!; return x.v }
fun bangWhen(a: Int, b: Int): Int { return (when { a > 1 -> 1; a > 0 -> null; else -> b })!! }
fun bangSafe(a: Int, b: Int): Int { val n = (mkL(a)?.next)!!; return if (b > 0) n.v else 0 }
fun bangElvis(a: Int, b: Int): Int { return (mkI(a) ?: mkI(b))!! }
fun bangNested(a: Int, b: Int): Int { return (if (a > 0) (if (b > 0) Box(a) else null) else Box(b))!!.v }
fun bangEnum(a: Int, b: Int): Boolean { return (if (a > 0) Co.R else if (b > 0) null else Co.G)!! == Co.R }
fun bangSealed(a: Int, b: Int): Int { val s: Sh = (if (a > 0) mkS(b) else null)!!; return when (s) { is Ci -> s.r; Dot -> -1 } }
fun bangArg(a: Int, b: Int): Int { return ww((if (a > 0) mkB(b) else null)!!) }
fun bangCond(a: Int, b: Int): Boolean { return (if (a > 0) (b > 0) else null)!! }
fun bangInCond(a: Int, b: Int): Int { return if ((if (a > 0) null else mkI(b))!! > 1) 1 else 0 }
fun bangLong(a: Int, b: Int): Long { return (if (a > 0) b.toLong() else null)!! }
fun bangChain(a: Int, b: Int): Int { return (mkL(a)?.next?.v)!! }
fun bangCopy(a: Int, b: Int): Int { return (mkL(a)?.copy(v = b))!!.v }
fun elvisSafe(a: Int, b: Int): Int { return mkL(a)?.v ?: b }
fun elvisSafeObj(a: Int, b: Int): Int { val l = mkL(a)?.next ?: Link(b, null); return l.v }
fun elvisObj(a: Int, b: Int): Int { return (mkL(a) ?: Link(b, null)).v }
fun safeEqNull(a: Int, b: Int): Boolean { return mkL(a)?.next == null }
fun safeEq(a: Int, b: Int): Boolean { return mkL(a)?.next == mkL(b)?.next }
fun ifNullEq(a: Int, b: Int): Boolean { return (if (a > 0) null else mkL(b)) == null }
fun whenNullArg(a: Int, b: Int): Int { return vv(if (a > 0) null else mkB(b)) }
fun elvisArg(a: Int, b: Int): Int { return ww(mkB(a) ?: Box(b)) }
