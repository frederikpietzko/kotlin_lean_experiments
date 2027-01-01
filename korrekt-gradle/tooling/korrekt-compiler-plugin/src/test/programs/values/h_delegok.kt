package h.delegok
import korrekt.*

// `by` with something behind it that cannot throw: a property of the class, a constant. Both functions return on the JVM and the
// Lean backend proves them. The Viper backend refuses every class with `by` (see h_delegate): what stands behind it is code that
// the translator does not read, and it does not tell the harmless cases apart.
sealed interface Sh
data class Ci(val r: Int) : Sh
data class Wrap(val inner: Ci) : Sh by inner
enum class E : CharSequence by "abc" { A, B }

// V: wrapT()
fun wrapT(): Int { ensures { r: Int -> r == 3 }; val x = Wrap(Ci(3)); return x.inner.r }
// V: enumT()
fun enumT(): Int { ensures { r: Int -> r == 1 }; val e = E.A; return 1 }
