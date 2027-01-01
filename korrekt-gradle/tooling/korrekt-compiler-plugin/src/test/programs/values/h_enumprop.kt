package h.enumprop
import korrekt.*

// A property with a value of its own in the body of an enum class: its value is computed on the JVM for every constant when the
// enum is used for the first time, and neither translator reads that code. Both backends proved every function below;
// each throws on the JVM, because of the division by zero.
fun zero(): Int { return 0 }
enum class E { A, B; val bad: Boolean = zero() / zero() > 0; fun same(o: E): Boolean { return this == o } }

// W: useF()
fun useF(): Boolean { ensures { r: Boolean -> r }; return E.A.same(E.A) }
// W: useEnumF()
fun useEnumF(): Int { ensures { r: Int -> r == 1 }; val e = E.A; return 1 }
