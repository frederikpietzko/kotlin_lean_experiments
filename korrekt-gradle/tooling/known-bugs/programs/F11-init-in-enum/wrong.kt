package kb.f11
import korrekt.*

enum class E { A, B; init { require(2 < 1) } }

// FALSE on the JVM: the init block runs for every constant when E is used for the first time, and its condition is false.
// use(), test(1) and pick(1) throw ExceptionInInitializerError.
fun use(): Int { ensures { r: Int -> r == 1 }; val e = E.A; return 1 }
fun test(a: Int): Boolean { ensures { r: Boolean -> r }; return (if (a > 0) E.A else E.B) != E.B || a <= 0 }
fun pick(a: Int): Int { ensures { r: Int -> r == 1 }; return when (if (a > 0) E.A else E.B) { E.A -> 1; E.B -> 1 } }
