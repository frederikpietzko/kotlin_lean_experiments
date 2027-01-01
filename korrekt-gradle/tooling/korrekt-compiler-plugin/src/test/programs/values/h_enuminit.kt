package h.enuminit
import korrekt.*

// An `init` block in an enum class runs on the JVM for every constant when the enum is used for the first time, and no check of
// a proof stands for that. Both backends proved every function below; each throws on the JVM.
enum class E { A, B; init { require(2 < 1) } }

// W: useEnumF()
fun useEnumF(): Int { ensures { r: Int -> r == 1 }; val e = E.A; return 1 }
// W: cmpEnumF(1)
fun cmpEnumF(a: Int): Boolean { ensures { r: Boolean -> r }; return (if (a > 0) E.A else E.B) != E.B || a <= 0 }
// W: whenEnumF(1)
fun whenEnumF(a: Int): Int { ensures { r: Int -> r == 1 }; return when (if (a > 0) E.A else E.B) { E.A -> 1; E.B -> 1 } }
