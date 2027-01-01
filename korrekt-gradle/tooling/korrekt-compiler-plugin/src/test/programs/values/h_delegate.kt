package h.delegate
import korrekt.*

// A class that implements an interface with `by`: what stands behind `by` is computed on the JVM when an object of the class is
// made (for an object or an enum: when it is used for the first time), and neither translator reads that code. Both backends
// proved every function below; each throws on the JVM. h_objinit.kt, h_enuminit.kt and h_enumprop.kt have more code of that kind.
fun zero(): Int { return 0 }
fun pick(n: Int): String { requires { n != 0 }; return if (10 / n > 0) "a" else "b" }
sealed interface Sh
data class Ci(val r: Int) : Sh
data class Re(val w: Int) : Sh by Ci(10 / w)
data object Bad : Sh by Ci(10 / zero())
enum class E : CharSequence by pick(zero()) { A, B }

// W: mkF() == 0
fun mkF(): Int { ensures { r: Int -> r == 0 }; val x = Re(0); return x.w }
// W: useBadF()
fun useBadF(): Int { ensures { r: Int -> r == 1 }; val s: Sh = Bad; return 1 }
// W: useEnumF()
fun useEnumF(): Int { ensures { r: Int -> r == 1 }; val e = E.A; return 1 }
