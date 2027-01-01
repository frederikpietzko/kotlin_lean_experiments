package kb.f11
import korrekt.*

// TRUE on the JVM: an enum class without an init block. use() is 1, test(1) is true, pick(1) is 1.
enum class E { A, B }

fun use(): Int { ensures { r: Int -> r == 1 }; val e = E.A; return 1 }
fun test(a: Int): Boolean { ensures { r: Boolean -> r }; return (if (a > 0) E.A else E.B) != E.B || a <= 0 }
fun pick(a: Int): Int { ensures { r: Int -> r == 1 }; return when (if (a > 0) E.A else E.B) { E.A -> 1; E.B -> 1 } }
