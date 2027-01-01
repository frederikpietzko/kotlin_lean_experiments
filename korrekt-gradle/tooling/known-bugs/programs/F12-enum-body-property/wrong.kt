package kb.f12
import korrekt.*

fun zero(): Int { return 0 }
enum class E { A, B; val bad: Boolean = zero() / zero() > 0; fun same(o: E): Boolean { return this == o } }

// FALSE on the JVM: the value of `bad` is computed for every constant when E is used for the first time: 0 / 0.
// same() and use() throw ExceptionInInitializerError, caused by ArithmeticException: / by zero.
fun same(): Boolean { ensures { r: Boolean -> r }; return E.A.same(E.A) }
fun use(): Int { ensures { r: Int -> r == 1 }; val e = E.A; return 1 }
