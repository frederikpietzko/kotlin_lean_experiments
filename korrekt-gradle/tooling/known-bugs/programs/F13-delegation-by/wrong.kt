package kb.f13
import korrekt.*

fun zero(): Int { return 0 }
fun pick(n: Int): String { requires { n != 0 }; return if (10 / n > 0) "a" else "b" }
sealed interface Sh
data class Ci(val r: Int) : Sh
data class Re(val w: Int) : Sh by Ci(10 / w)
data object Bad : Sh by Ci(10 / zero())
enum class E : CharSequence by pick(zero()) { A, B }

// FALSE on the JVM: what stands behind `by` is computed when an object is created (for an object or an enum: at its first use).
// make() throws ArithmeticException: / by zero; useObject() and useEnum() throw ExceptionInInitializerError with that cause.
fun make(): Int { ensures { r: Int -> r == 0 }; val x = Re(0); return x.w }
fun useObject(): Int { ensures { r: Int -> r == 1 }; val s: Sh = Bad; return 1 }
fun useEnum(): Int { ensures { r: Int -> r == 1 }; val e = E.A; return 1 }
