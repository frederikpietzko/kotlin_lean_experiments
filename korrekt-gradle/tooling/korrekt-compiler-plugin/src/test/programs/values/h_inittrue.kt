package h.inittrue
import korrekt.*

// The same classes as in h_objinit and h_enuminit with `init` blocks that hold. The Lean backend proves everything here, and the
// functions do return on the JVM. The Viper backend refuses the two classes: it has no check for such a block (see h_objinit).
sealed class Sh
data class Ci(val r: Int) : Sh()
data object Good : Sh() { init { require(1 < 2) } }
enum class E { A, B; init { require(2 > 1) } }

// V: useGoodT()
fun useGoodT(): Int { ensures { r: Int -> r == 1 }; val s: Sh = Good; return 1 }
// V: useEnumT()
fun useEnumT(): Int { ensures { r: Int -> r == 1 }; val e = E.A; return 1 }
// V: retGoodT()
fun retGoodT(): Sh { return Good }
